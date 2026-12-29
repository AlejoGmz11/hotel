import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';

/** Solo ordena la navegación: quien protege los datos es la API. */
export const hostGuard: CanActivateFn = (_route, state) => {
  const user = inject(AuthService).user();
  const router = inject(Router);
  if (!user) {
    return router.createUrlTree(['/ingresar'], { queryParams: { volver: state.url } });
  }
  return user.role === 'HOST' ? true : router.createUrlTree(['/']);
};
