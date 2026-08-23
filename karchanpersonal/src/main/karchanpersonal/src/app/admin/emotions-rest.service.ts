import {inject, Injectable} from '@angular/core';
import {AdminRestService} from './admin/admin-rest.service';
import {Emotion} from './emotions/emotion.model';
import {urls} from '../urls';
import {HttpClient} from '@angular/common/http';
import {ErrorsService} from '../errors.service';
import {ToastService} from '../toast.service';
import {catchError, map, Observable, ReplaySubject, share} from 'rxjs';
import {environment} from '../../environments/environment';

@Injectable({
  providedIn: 'root',
})
export class EmotionsRestService extends AdminRestService<Emotion, string> {
  url: string = urls.EMOTIONS_URL;

  http = inject(HttpClient);
  errorsService = inject(ErrorsService);
  toastService = inject(ToastService);

  cache$: Observable<Emotion[]> | null = null;

  public get(id: string): Observable<Emotion> {
    return this.http.get<Emotion>(this.url + '/' + id + environment.postfix)
      .pipe(
        map(item => new Emotion(item)),
        catchError(err => {
          this.handleError(err);
          return [];
        })
      );
  }

  public getAll(): Observable<Emotion[]> {
    if (this.cache$) {
      return this.cache$;
    }
    this.toastService.showRetrieving("Retrieving all emotions.", "Loading...");
    this.cache$ = this.http.get<Emotion[]>(this.url + environment.postfix)
      .pipe(
        map(items => {
          const newItems = new Array<Emotion>();
          items.forEach(item => newItems.push(new Emotion(item)));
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

  public delete(emotion: Emotion): Observable<any> {
    return this.http.delete(this.url + '/' + emotion.name)
      .pipe(
        catchError(err => {
          this.handleError(err);
          return [];
        })
      );
  }

  public update(emotion: Emotion): any {
    return this.http.put<Emotion[]>(this.url + '/' + emotion.name, emotion)
      .pipe(
        catchError(err => {
          this.handleError(err);
          return [];
        })
      );
  }

  public create(emotion: Emotion): any {
    return this.http.post(this.url, emotion)
      .pipe(
        catchError(err => {
          this.handleError(err);
          return [];
        })
      );
  }
}
