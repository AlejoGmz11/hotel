import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';

/** Sin sesión se va a ingresar, y después se vuelve adonde se quería ir. */
export const authGuard: CanActivateFn = (_route, state) =>
  inject(AuthService).user()
    ? true
    : inject(Router).createUrlTree(['/ingresar'], { queryParams: { volver: state.url } });
