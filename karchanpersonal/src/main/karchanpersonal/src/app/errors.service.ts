import {inject, Injectable} from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';

import { ErrorMessage } from './errors/errormessage.model';
import { ToastService } from './toast.service';
import { Logger } from './consolelog.service';

@Injectable({
  providedIn: 'root',
})
export class ErrorsService {
  private toastService = inject(ToastService);

  private listener: (error: ErrorMessage) => void = x => {};

  public setListener(listener: (error: ErrorMessage) => void): void {
    this.listener = listener;
  }

  public addError(error: ErrorMessage): void {
    this.toastService.showError(error.message, error.type);
  }

  /**
   * Addds a http (network) error.
   * @param error the error message received from the HTTP call
   * @param ignore which states can we choose to ignore?
   */
  public addHttpError(error: HttpErrorResponse, ignore?: string[]) {
    if (error.error instanceof ErrorEvent) {
      // A client-side or network error occurred. Handle it accordingly.
      Logger.logError('An error occurred:', error.error.message);
      const errormessage = new ErrorMessage();
      errormessage.message = error.error.message;
      errormessage.type = 'Network Error';
      this.addError(errormessage);
    } else {
      // The backend returned an unsuccessful response code.
      // The response body may contain clues as to what went wrong,
      Logger.logError('An unknown error occurred:', error);
      if (ignore !== undefined && ignore.includes(error.status.toString())) {
        return;
      }
      const errormessage = new ErrorMessage();
      // error.error is null/undefined on a transport-level failure (connection
      // refused, timeout, CORS) that is not an ErrorEvent; guard it, or reading
      // .errormessage throws inside the error handler and masks the real error.
      errormessage.message = error.error?.errormessage ?? error.status.toString();
      errormessage.type = error.status.toString();
      this.addError(errormessage);
    }
  }

}
