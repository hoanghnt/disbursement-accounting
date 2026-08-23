import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
import { catchError, throwError } from 'rxjs';
import { ApiError } from '../models/api-error.model';

/**
 * Shows backend errors in a snackbar.
 *
 * The backend already returns a `message` written for a reader, so it is displayed as is; only a
 * missing or malformed error body needs a sentence composed here. Keeping a second translation
 * table on the client would guarantee the two drift apart.
 */
export const errorInterceptor: HttpInterceptorFn = (request, next) => {
  const snackBar = inject(MatSnackBar);

  return next(request).pipe(
    catchError((error: HttpErrorResponse) => {
      snackBar.open(messageOf(error), 'Đóng', {
        duration: 6000,
        panelClass: 'app-error-snackbar',
      });
      // Rethrow so the calling screen can still unlock its buttons and stop its spinner.
      return throwError(() => error);
    }),
  );
};

function messageOf(error: HttpErrorResponse): string {
  const body = error.error as ApiError | null;

  if (body?.message) {
    return body.message;
  }
  if (error.status === 0) {
    return 'Không kết nối được tới máy chủ';
  }
  return `Lỗi ${error.status} khi gọi ${error.url ?? 'máy chủ'}`;
}
