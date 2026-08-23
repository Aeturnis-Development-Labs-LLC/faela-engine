import {inject, Injectable} from '@angular/core';
import {AdminRestService} from './admin/admin-rest.service';
import {Method} from './methods/method.model';
import {urls} from '../urls';
import {HttpClient} from '@angular/common/http';
import {ErrorsService} from '../errors.service';
import {ToastService} from '../toast.service';
import {catchError, map, Observable, ReplaySubject, share} from 'rxjs';
import {Area} from './areas/area.model';
import {environment} from '../../environments/environment';
import {Command} from './commands/command.model';

export interface BehaviorRevision {
  id: number;
  behaviorName: string;
  version: number;
  source: string;
  author: string;
  createdAt: string;
}

/** The server-authoritative validation verdict (A4.4a). `syntaxOk` is the hard gate; a non-empty
 *  `missingEntryPoints` is advisory (reported, but does not block a save). */
export interface BehaviorValidation {
  ok: boolean;
  syntaxOk: boolean;
  availableEntryPoints: string[];
  requiredEntryPoints: string[];
  missingEntryPoints: string[];
  error?: { message: string; line?: number; column?: number };
}

/** One entry in a sandbox test-run's ordered side-effect journal (ADR-0002 §5). */
export interface SandboxSideEffect {
  kind: string;
  target: string;
  detail: { [key: string]: any };
}

/** The result of a sandbox test-run (ADR-0002 §7): the display it returned, the ordered journal of side
 *  effects it *would* have caused, and any guest error — with zero effect on the live world. */
export interface SandboxTestResult {
  ok: boolean;
  display?: { title?: string; image?: string; body?: string };
  sideEffects: SandboxSideEffect[];
  error?: { message: string; line?: number; column?: number };
}

/** The request body: the ephemeral editor buffer plus which production invocation to simulate. */
export interface SandboxTestRequest {
  source: string;
  triggerKind: 'COMMAND' | 'SCHEDULE';
  focusType: 'PERSON' | 'ROOM' | 'NONE';
  focusId?: string | null;
  command?: string | null;
  now?: string | null;
}

@Injectable({
  providedIn: 'root',
})
export class MethodsRestService extends AdminRestService<Method, string> {
  url: string = urls.METHODS_URL;

  http = inject(HttpClient);
  errorsService = inject(ErrorsService);
  toastService = inject(ToastService);

  cache$: Observable<Method[]> | null = null;


  public get(name: string): Observable<Method> {
    return this.http.get<Method>(this.url + '/' + name + environment.postfix)
      .pipe(
        map(item => new Method(item)),
        catchError(err => {
          this.handleError(err);
          return [];
        })
      );
  }

  public getCommands(name: string): Observable<Command[]> {
    return this.http.get<Command[]>(this.url + '/' + name + '/commands' + environment.postfix)
      .pipe(
        catchError(err => {
          this.handleError(err);
          return [];
        })
      );
  }

  /** Server-authoritative source validation (A4.4a). Works for a new/unsaved Behavior too — the server
   *  derives required entry points from live bindings for an existing name, none for a new one. */
  public validate(name: string | null, src: string): Observable<BehaviorValidation> {
    return this.http.post<BehaviorValidation>(this.url + '/validate', {name, src});
  }

  /** Sandbox test-run (ADR-0002): execute the ephemeral editor buffer against the sandbox and return the
   *  display + ordered side-effect journal, with zero effect on the live world. Errors (a 400 for an
   *  invalid trigger/focus context, etc.) propagate to the caller's error handler so the Test tab can show
   *  them inline — this deliberately does NOT route through the toast-based handleError. */
  public test(name: string, request: SandboxTestRequest): Observable<SandboxTestResult> {
    return this.http.post<SandboxTestResult>(this.url + '/' + name + '/test', request);
  }

  /** Release a Behavior from quarantine; resolves to the refreshed Behavior. */
  public release(name: string): Observable<Method> {
    return this.http.post<Method>(this.url + '/' + name + '/release', {})
      .pipe(
        map(item => new Method(item)),
        catchError(err => {
          this.handleError(err);
          return [];
        })
      );
  }

  /** Immutable revision history for a Behavior (newest first). */
  public getHistory(name: string): Observable<BehaviorRevision[]> {
    return this.http.get<BehaviorRevision[]>(this.url + '/' + name + '/history' + environment.postfix)
      .pipe(
        catchError(err => {
          this.handleError(err);
          return [];
        })
      );
  }

  public clearCache() {
    this.cache$ = null;
  }

  public getAll(): Observable<Method[]> {
    if (this.cache$) {
      return this.cache$;
    }
    this.toastService.showRetrieving("Retrieving all methods.", "Loading...");
    this.cache$ = this.http.get<Method[]>(this.url+ environment.postfix)
      .pipe(
        map(items => {
          const newItems = new Array<Method>();
          items.forEach(item => newItems.push(new Method(item)));
          return newItems;
        }),
        share({
          connector: () => new ReplaySubject(1),
          resetOnError: false,
          resetOnComplete: false,
          resetOnRefCountZero: false
        }),
        catchError(err => {
          this.handleError(err);
          return [];
        })
      );
    return this.cache$;
  }

  public delete(method: Method): Observable<any> {
    return this.http.delete(this.url + '/' + method.name)
      .pipe(
        catchError(err => {
          this.handleError(err);
          return [];
        })
      );
  }

  public update(method: Method): any {
    if (method.name !== undefined) {
      // update
      return this.http.put<Method[]>(this.url + '/' + method.name, method)
        .pipe(
          catchError(err => {
            this.handleError(err);
            return [];
          })
        );
    }
  }

  public create(method: Method): any {
    // new
    return this.http.post(this.url, method)
      .pipe(
        catchError(err => {
          this.handleError(err);
          return [];
        })
      );
  }

}
