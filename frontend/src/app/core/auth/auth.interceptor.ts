import { HttpErrorResponse, HttpInterceptorFn, HttpRequest } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, from, switchMap, throwError } from 'rxjs';
import { AuthService } from './auth.service';

/** Agrega el token a la API y, si venció, renueva la sesión y reintenta una vez. */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  if (!req.url.startsWith('/api/') || req.url.startsWith('/api/auth/')) {
    return next(req);
  }

  const withToken = (request: HttpRequest<unknown>) =>
    auth.token
      ? request.clone({ setHeaders: { Authorization: `Bearer ${auth.token}` } })
      : request;

  return next(withToken(req)).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status !== 401 || !auth.token) {
        return throwError(() => error);
      }
      return from(auth.refresh()).pipe(
        switchMap((renewed) => (renewed ? next(withToken(req)) : throwError(() => error))),
      );
    }),
  );
};
