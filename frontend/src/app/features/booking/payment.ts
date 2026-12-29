import { InjectionToken, inject } from '@angular/core';
import { Router } from '@angular/router';

export const PAYMENT_INFO = '/api/payments/info';

export interface PaymentInfo {
  provider: 'MERCADO_PAGO' | 'SIMULATED' | 'DISABLED';
  arsPerUsd: number;
  holdMinutes: number;
}

export interface PaymentLink {
  url: string;
}

/** Mercado Pago es otro sitio; el pago simulado es una pantalla de esta app. */
export const GO_TO_CHECKOUT = new InjectionToken<(url: string) => void>('ir a pagar', {
  providedIn: 'root',
  factory: () => {
    const router = inject(Router);
    return (url) => {
      if (url.startsWith('https://')) {
        window.location.assign(url);
      } else {
        void router.navigateByUrl(url);
      }
    };
  },
});

export function formatPesos(amount: number): string {
  return `$ ${new Intl.NumberFormat('es-AR', { maximumFractionDigits: 2 }).format(amount)}`;
}
