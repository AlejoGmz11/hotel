import { httpResource } from '@angular/common/http';
import { Component, computed, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { formatDay } from '../../core/dates';
import { BookingStatus, STATUS_LABELS } from '../booking/booking';
import { formatRating } from '../search/catalog';

export const HOST_BOOKINGS = '/api/host/bookings';

export interface HostPanel {
  summary: {
    monthIncome: number;
    occupancy: number;
    newBookings: number;
    rating: number | null;
    reviewCount: number;
  };
  bookings: HostBooking[];
}

export interface HostBooking {
  id: number;
  propertyId: number;
  propertyName: string;
  roomTypeName: string;
  checkIn: string;
  checkOut: string;
  nights: number;
  guests: number;
  guestName: string;
  /** Solo viene mientras se espera al huésped. */
  phone: string | null;
  income: number;
  status: BookingStatus;
}

const TABS: { label: string; statuses: BookingStatus[] }[] = [
  { label: 'Próximas', statuses: ['CONFIRMED', 'PENDING_PAYMENT'] },
  { label: 'Pasadas', statuses: ['COMPLETED'] },
  { label: 'Canceladas', statuses: ['CANCELLED'] },
];

@Component({
  selector: 'app-host-bookings',
  imports: [RouterLink],
  template: `
    <main class="mx-auto max-w-5xl px-4 py-10 sm:px-8">
      <a routerLink="/anfitrion" class="text-sm font-semibold text-primary">← Mis alojamientos</a>
      <h1 class="mt-2 font-display text-3xl font-bold">Reservas recibidas</h1>

      @if (panel.hasValue()) {
        <dl class="mt-6 grid grid-cols-2 gap-3 lg:grid-cols-4">
          @for (stat of stats(); track stat.label) {
            <div class="flex flex-col rounded-2xl border border-line p-4">
              <dt class="text-sm text-muted">{{ stat.label }}</dt>
              <dd class="mt-1 font-display text-2xl font-bold">{{ stat.value }}</dd>
              <dd class="text-xs text-muted">{{ stat.note }}</dd>
            </div>
          }
        </dl>

        <div class="mt-8 flex flex-wrap gap-2" role="group" aria-label="Filtrar reservas">
          @for (option of tabs; track option.label; let index = $index) {
            <button type="button" class="button-secondary" [attr.aria-pressed]="tab() === index"
              [class.bg-primary-soft]="tab() === index" (click)="tab.set(index)">
              {{ option.label }}
            </button>
          }
        </div>

        <ul class="mt-4 flex flex-col gap-3">
          @for (booking of visible(); track booking.id) {
            <li class="rounded-2xl border border-line p-4 sm:flex sm:items-start sm:justify-between sm:gap-6">
              <div>
                <span class="rounded-full px-3 py-1 text-xs font-bold"
                  [class]="booking.status === 'PENDING_PAYMENT' ? 'bg-accent/25' : 'bg-primary-soft'">
                  {{ labels[booking.status] }}
                </span>
                <h2 class="mt-2 font-bold">{{ booking.guestName }}</h2>
                <p class="text-sm">
                  {{ day(booking.checkIn) }} – {{ day(booking.checkOut) }} · {{ booking.guests }}
                  {{ booking.guests === 1 ? 'huésped' : 'huéspedes' }}
                </p>
                <p class="text-sm text-muted">{{ booking.propertyName }} · {{ booking.roomTypeName }}</p>
                @if (booking.phone; as phone) {
                  <a [href]="'tel:' + phone.replaceAll(' ', '')"
                    class="mt-1 inline-flex min-h-11 items-center text-sm font-semibold text-primary">{{ phone }}</a>
                }
              </div>
              @if (booking.status !== 'CANCELLED') {
                <p class="mt-2 sm:mt-0 sm:text-right">
                  <strong>US$ {{ money(booking.income) }}</strong><br />
                  <span class="text-sm text-muted">
                    {{ booking.nights }} {{ booking.nights === 1 ? 'noche' : 'noches' }}, sin el cargo por servicio
                  </span>
                </p>
              }
            </li>
          } @empty {
            <li class="text-muted">No hay reservas acá.</li>
          }
        </ul>
      } @else if (panel.error()) {
        <p class="field-error mt-6" role="alert">No pudimos cargar tus reservas.</p>
      } @else {
        <p class="mt-6 text-muted">Cargando…</p>
      }
    </main>
  `,
})
export class HostBookings {
  protected readonly panel = httpResource<HostPanel>(() => HOST_BOOKINGS);
  protected readonly tabs = TABS;
  protected readonly labels = STATUS_LABELS;
  protected readonly day = formatDay;
  protected readonly tab = signal(0);

  protected readonly visible = computed(() =>
    (this.panel.hasValue() ? this.panel.value().bookings : []).filter((booking) =>
      TABS[this.tab()].statuses.includes(booking.status),
    ),
  );
  protected readonly stats = computed(() => {
    const summary = this.panel.value()!.summary;
    return [
      { label: 'Ingresos del mes', value: `US$ ${this.money(summary.monthIncome)}`, note: 'estadías pagadas que empiezan este mes' },
      { label: 'Ocupación', value: `${summary.occupancy} %`, note: 'próximos 30 días' },
      { label: 'Reservas nuevas', value: String(summary.newBookings), note: 'últimos 7 días' },
      {
        label: 'Calificación',
        value: summary.rating === null ? '–' : formatRating(summary.rating),
        note: summary.reviewCount === 1 ? '1 reseña' : `${summary.reviewCount} reseñas`,
      },
    ];
  });

  protected money(amount: number): string {
    return new Intl.NumberFormat('es-AR', { maximumFractionDigits: 2 }).format(amount);
  }
}
