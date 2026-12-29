import { Routes } from '@angular/router';
import { hostGuard } from './core/auth/host.guard';
import { Home } from './features/home/home';

export const routes: Routes = [
  { path: '', component: Home },
  { path: 'ingresar', loadComponent: () => import('./features/auth/login').then((m) => m.Login) },
  {
    path: 'registro',
    loadComponent: () => import('./features/auth/register').then((m) => m.Register),
  },
  {
    path: 'anfitrion',
    canActivate: [hostGuard],
    children: [
      {
        path: '',
        loadComponent: () => import('./features/host/host-home').then((m) => m.HostHome),
      },
      {
        path: 'nuevo',
        loadComponent: () =>
          import('./features/host/property-editor').then((m) => m.PropertyEditor),
      },
      {
        path: 'alojamientos/:id',
        loadComponent: () =>
          import('./features/host/property-editor').then((m) => m.PropertyEditor),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
