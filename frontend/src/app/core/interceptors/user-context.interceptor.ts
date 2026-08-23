import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { UserContextStore } from '../state/user-context.store';

/** Attaches the selected role as `X-User-Id` on every request — one place, so nothing can forget. */
export const userContextInterceptor: HttpInterceptorFn = (request, next) => {
  const userContext = inject(UserContextStore);

  return next(
    request.clone({
      setHeaders: { 'X-User-Id': userContext.userId() },
    }),
  );
};
