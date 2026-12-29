import { HttpClient, httpResource } from '@angular/common/http';
import { Component, computed, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { formatDay } from '../../core/dates';
import { detailOf } from '../search/catalog';
import { BOOKINGS, Booking, BookingStatus, STATUS_LABELS } from './booking';

const TABS: { label: string; statuses: BookingStatus[] }[] = [
  { label: 'Próximos', statuses: ['CONFIRMED', 'PENDING_PAYMENT'] },
  { label: 'Pasados', statuses: ['COMPLETED'] },
  { label: 'Cancelados', statuses: ['CANCELLED', 'EXPIRED'] },
];

@Component({
  selector: 'app-trips',
  imports: [RouterLink],
  template: `
    <main class="mx-auto max-w-4xl px-4 py-6 sm:px-8">
      <h1 class="font-display text-3xl font-bold">Mis viajes</h1>
      @if (nueva()) {
        <p class="mt-4 rounded-xl bg-primary-soft p-4 font-semibold" role="status">¡Listo! Tu reserva quedó confirmada.</p>
      }

      <div class="mt-4 flex flex-wrap gap-2" role="group" aria-label="Filtrar viajes">
        @for (option of tabs; track option.label; let index = $index) {
          <button type="button" class="button-secondary" [attr.aria-pressed]="tab() === index"
            [class.bg-primary-soft]="tab() === index" (click)="tab.set(index)">
            {{ option.label }}
          </button>
        }
      </div>

      @if (error()) {
        <p class="field-error mt-4" role="alert">{{ error() }}</p>
      }

      @if (bookings.isLoading() && !bookings.hasValue()) {
        <p class="mt-6 text-muted">Cargando…</p>
      } @else if (bookings.error()) {
        <p class="field-error mt-6" role="alert">No pudimos cargar tus viajes.</p>
      } @else {
        <ul class="mt-6 flex flex-col gap-4">
          @for (booking of visible(); track booking.id) {
            <li class="overflow-hidden rounded-2xl border border-line sm:flex">
              <img [src]="booking.coverUrl" alt="" class="aspect-4/3 w-full bg-soft object-cover sm:w-52" />
              <div class="flex-1 p-4">
                <span class="rounded-full bg-soft px-3 py-1 text-xs font-bold">{{ labels[booking.status] }}</span>
                <h2 class="mt-2 font-bold">{{ booking.propertyName }}</h2>
                <p class="text-sm">
                  {{ day(booking.checkIn) }} – {{ day(booking.checkOut) }} · {{ booking.roomTypeName }} ·
                  US$ {{ booking.total }}
                </p>
                <p class="text-sm text-muted">{{ booking.address }}, {{ booking.city }}, {{ booking.province }}</p>
                @if (booking.cancellable) {
                  <p class="mt-1 text-sm text-muted">Cancelación gratis hasta el {{ day(booking.cancellableUntil) }}.</p>
                }
                <div class="mt-3 flex flex-wrap gap-2">
                  @if (booking.propertyPublished) {
                    <a class="button-secondary" [routerLink]="['/alojamientos', booking.propertyId]">Ver alojamiento</a>
                  }
                  @if (booking.cancellable) {
                    <button type="button" class="button-secondary" (click)="cancel(booking.id)">
                      {{ confirming() === booking.id ? '¿Seguro? Tocá de nuevo' : 'Cancelar' }}
                    </button>
                  }
                </div>
              </div>
            </li>
          } @empty {
            <li class="text-muted">
              No hay viajes acá. <a routerLink="/buscar" class="font-semibold text-primary">Buscá alojamiento</a>
            </li>
          }
        </ul>
      }
    </main>
  `,
})
export class Trips {
  private readonly http = inject(HttpClient);

  /** Llega como ?nueva= después de reservar. */
  readonly nueva = input<string>();

  protected readonly tabs = TABS;
  protected readonly labels = STATUS_LABELS;
  protected readonly day = formatDay;
  protected readonly tab = signal(0);
  protected readonly confirming = signal<number | undefined>(undefined);
  protected readonly error = signal('');

  protected readonly bookings = httpResource<Booking[]>(() => `${BOOKINGS}/me`);
  protected readonly visible = computed(() => {
    const all = this.bookings.hasValue() ? this.bookings.value() : [];
    return all.filter((booking) => TABS[this.tab()].statuses.includes(booking.status));
  });

  /** El primer toque pide confirmación; el segundo cancela. */
  protected async cancel(id: number): Promise<void> {
    if (this.confirming() !== id) {
      this.confirming.set(id);
      return;
    }
    this.confirming.set(undefined);
    this.error.set('');
    try {
      const cancelled = await firstValueFrom(this.http.post<Booking>(`${BOOKINGS}/${id}/cancel`, null));
      this.bookings.update((all) => all?.map((booking) => (booking.id === id ? cancelled : booking)));
    } catch (error) {
      this.error.set(detailOf(error, 'No pudimos cancelar. Probá de nuevo.'));
    }
  }
}
