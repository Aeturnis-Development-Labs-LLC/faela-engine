import {inject, Injectable} from '@angular/core';
import {AdminRestService} from './admin/admin-rest.service';
import {Adverb} from './adverbs/adverb.model';
import {urls} from '../urls';
import {HttpClient} from '@angular/common/http';
import {ErrorsService} from '../errors.service';
import {ToastService} from '../toast.service';
import {catchError, map, Observable, ReplaySubject, share} from 'rxjs';
import {environment} from '../../environments/environment';

@Injectable({
  providedIn: 'root',
})
export class AdverbsRestService extends AdminRestService<Adverb, string> {
  url: string = urls.ADVERBS_URL;

  http = inject(HttpClient);
  errorsService = inject(ErrorsService);
  toastService = inject(ToastService);

  cache$: Observable<Adverb[]> | null = null;

  public get(id: string): Observable<Adverb> {
    return this.http.get<Adverb>(this.url + '/' + id + environment.postfix)
      .pipe(
        map(item => new Adverb(item)),
        catchError(err => {
          this.handleError(err);
          return [];
        })
      );
  }

  public getAll(): Observable<Adverb[]> {
    if (this.cache$) {
      return this.cache$;
    }
    this.toastService.showRetrieving("Retrieving all adverbs.", "Loading...");
    this.cache$ = this.http.get<Adverb[]>(this.url + environment.postfix)
      .pipe(
        map(items => {
          const newItems = new Array<Adverb>();
          items.forEach(item => newItems.push(new Adverb(item)));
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

  public clearCache() {
    this.cache$ = null;
  }

  public delete(adverb: Adverb): Observable<any> {
    return this.http.delete(this.url + '/' + adverb.name)
      .pipe(
        catchError(err => {
          this.handleError(err);
          return [];
        })
      );
  }

  /** Adverbs have no editable fields (name is the key); a "rename" is delete + create. Never called by the
   *  screen (it offers no Save), but required by the base contract. */
  public update(adverb: Adverb): any {
    return this.http.put<Adverb[]>(this.url + '/' + adverb.name, adverb)
      .pipe(
        catchError(err => {
          this.handleError(err);
          return [];
        })
      );
  }

  public create(adverb: Adverb): any {
    return this.http.post(this.url, adverb)
      .pipe(
        catchError(err => {
          this.handleError(err);
          return [];
        })
      );
  }
}
