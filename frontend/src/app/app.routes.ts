import { Routes } from '@angular/router';
import { authGuard } from './core/auth/auth.guard';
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
    path: 'buscar',
    loadComponent: () => import('./features/search/results').then((m) => m.Results),
  },
  {
    path: 'alojamientos/:id',
    loadComponent: () => import('./features/search/detail').then((m) => m.Detail),
  },
  {
    path: 'alojamientos/:id/reservar',
    canActivate: [authGuard],
    loadComponent: () => import('./features/booking/checkout').then((m) => m.Checkout),
  },
  {
    path: 'mis-viajes',
    canActivate: [authGuard],
    loadComponent: () => import('./features/booking/trips').then((m) => m.Trips),
  },
  {
    path: 'favoritos',
    canActivate: [authGuard],
    loadComponent: () => import('./features/favorites/favorites-page').then((m) => m.FavoritesPage),
  },
  {
    path: 'pago-simulado/:id',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/booking/simulated-payment').then((m) => m.SimulatedPayment),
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
        path: 'reservas',
        loadComponent: () => import('./features/host/host-bookings').then((m) => m.HostBookings),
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
