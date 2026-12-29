import { HttpClient, httpResource } from '@angular/common/http';
import { Component, computed, inject, input, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { detailOf } from '../search/catalog';
import { BOOKINGS, Booking } from './booking';
import { formatPesos } from './payment';

/** Reemplaza a Mercado Pago cuando no hay credenciales: solo existe si el servidor lo permite. */
@Component({
  selector: 'app-simulated-payment',
  imports: [RouterLink],
  template: `
    <main class="mx-auto max-w-md px-4 py-10 sm:px-8">
      <p class="rounded-full bg-soft px-3 py-1 text-center text-xs font-bold">Pago simulado · no se cobra nada</p>
      @if (bookings.isLoading()) {
        <p class="mt-6 text-muted">Cargando…</p>
      } @else if (booking(); as chosen) {
        <h1 class="mt-4 font-display text-2xl font-bold">{{ chosen.propertyName }}</h1>
        <p class="text-muted">{{ chosen.roomTypeName }}</p>
        <p class="mt-4 text-3xl font-bold">{{ pesos(chosen.chargeArs!) }}</p>
        @if (rejected()) {
          <p class="field-error mt-4" role="alert">
            Pago rechazado. Podés intentarlo de nuevo mientras no se venza el tiempo.
          </p>
        }
        @if (error()) {
          <p class="field-error mt-4" role="alert">{{ error() }}</p>
        }
        <div class="mt-6 flex flex-col gap-3">
          <button type="button" class="button" [disabled]="sending()" (click)="pay(true)">Aprobar pago</button>
          <button type="button" class="button-secondary justify-center" [disabled]="sending()" (click)="pay(false)">
            Rechazar pago
          </button>
        </div>
      } @else {
        <p class="field-error mt-6" role="alert">Esta reserva no está esperando un pago.</p>
      }
      <a routerLink="/mis-viajes" class="mt-6 block text-center text-sm font-semibold text-primary">
        Ir a mis viajes
      </a>
    </main>
  `,
})
export class SimulatedPayment {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  readonly id = input.required<string>();

  protected readonly pesos = formatPesos;
  protected readonly bookings = httpResource<Booking[]>(() => `${BOOKINGS}/me`);
  protected readonly booking = computed(() =>
    (this.bookings.hasValue() ? this.bookings.value() : []).find(
      (booking) => booking.id === Number(this.id()) && booking.status === 'PENDING_PAYMENT',
    ),
  );
  protected readonly sending = signal(false);
  protected readonly rejected = signal(false);
  protected readonly error = signal('');

  protected async pay(approve: boolean): Promise<void> {
    this.sending.set(true);
    this.rejected.set(false);
    this.error.set('');
    try {
      await firstValueFrom(
        this.http.post<Booking>(`${BOOKINGS}/${this.id()}/payment/simulate`, { approve }),
      );
      if (approve) {
        await this.router.navigate(['/mis-viajes'], { queryParams: { reserva: this.id() } });
      } else {
        this.rejected.set(true);
      }
    } catch (error) {
      this.error.set(detailOf(error, 'No pudimos procesar el pago. Probá de nuevo.'));
    } finally {
      this.sending.set(false);
    }
  }
}
