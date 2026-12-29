import { HttpClient, httpResource } from '@angular/common/http';
import { Component, DestroyRef, computed, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { formatDay } from '../../core/dates';
import { detailOf } from '../search/catalog';
import { BOOKINGS, Booking, BookingStatus, STATUS_LABELS } from './booking';
import { ReviewForm } from './review-form';
import { GO_TO_CHECKOUT, PaymentLink, formatPesos } from './payment';

const TABS: { label: string; statuses: BookingStatus[] }[] = [
  { label: 'Próximos', statuses: ['CONFIRMED', 'PENDING_PAYMENT'] },
  { label: 'Pasados', statuses: ['COMPLETED'] },
  { label: 'Cancelados', statuses: ['CANCELLED', 'EXPIRED'] },
];

@Component({
  selector: 'app-trips',
  imports: [ReviewForm, RouterLink],
  template: `
    <main class="mx-auto max-w-4xl px-4 py-6 sm:px-8">
      <h1 class="font-display text-3xl font-bold">Mis viajes</h1>
      @if (notice()) {
        <p class="mt-4 rounded-xl bg-primary-soft p-4 font-semibold" role="status">{{ notice() }}</p>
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
                @if (booking.status === 'PENDING_PAYMENT') {
                  <p class="mt-1 text-sm font-semibold">
                    @if (remaining(booking); as left) {
                      Te guardamos la habitación por {{ left }}. A pagar: {{ pesos(booking.chargeArs!) }}.
                    } @else {
                      Se terminó el tiempo para pagar.
                    }
                  </p>
                } @else if (booking.cancellable) {
                  <p class="mt-1 text-sm text-muted">Cancelación gratis hasta el {{ day(booking.cancellableUntil) }}.</p>
                }
                @if (booking.refundPending) {
                  <p class="field-error mt-1">
                    Hay un pago tuyo para devolver. El reintegro todavía no es automático.
                  </p>
                }
                <div class="mt-3 flex flex-wrap gap-2">
                  @if (booking.status === 'PENDING_PAYMENT' && remaining(booking)) {
                    <button type="button" class="button" (click)="pay(booking.id)">Completar pago</button>
                  }
                  @if (booking.propertyPublished) {
                    <a class="button-secondary" [routerLink]="['/alojamientos', booking.propertyId]">Ver alojamiento</a>
                  }
                  @if (booking.reviewable && reviewing() !== booking.id) {
                    <button type="button" class="button-secondary" (click)="reviewing.set(booking.id)">Dejar reseña</button>
                  }
                  @if (booking.cancellable) {
                    <button type="button" class="button-secondary" (click)="cancel(booking.id)">
                      {{ confirming() === booking.id ? '¿Seguro? Tocá de nuevo' : 'Cancelar' }}
                    </button>
                  }
                </div>
                @if (booking.reviewable && reviewing() === booking.id) {
                  <app-review-form [booking]="booking" (saved)="reviewed($event)" />
                } @else if (thanked() === booking.id) {
                  <p class="mt-3 text-sm font-semibold" role="status">¡Gracias! Tu reseña ya está publicada.</p>
                }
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
  private readonly goToCheckout = inject(GO_TO_CHECKOUT);

  /** Llega como ?reserva= al volver de pagar. */
  readonly reserva = input<string>();

  protected readonly tabs = TABS;
  protected readonly labels = STATUS_LABELS;
  protected readonly day = formatDay;
  protected readonly pesos = formatPesos;
  private readonly now = signal(Date.now());
  protected readonly tab = signal(0);
  protected readonly confirming = signal<number | undefined>(undefined);
  protected readonly reviewing = signal<number | undefined>(undefined);
  protected readonly thanked = signal<number | undefined>(undefined);
  protected readonly error = signal('');

  protected readonly bookings = httpResource<Booking[]>(() => `${BOOKINGS}/me`);
  protected readonly visible = computed(() => {
    const all = this.bookings.hasValue() ? this.bookings.value() : [];
    return all.filter((booking) => TABS[this.tab()].statuses.includes(booking.status));
  });

  private readonly returned = computed(() => {
    const all = this.bookings.hasValue() ? this.bookings.value() : [];
    return all.find((booking) => booking.id === Number(this.reserva()));
  });
  protected readonly notice = computed(() => {
    switch (this.returned()?.status) {
      case 'CONFIRMED':
        return '¡Listo! Tu reserva quedó confirmada.';
      case 'PENDING_PAYMENT':
        return 'Estamos esperando el pago. Si ya pagaste, se confirma sola en unos segundos.';
      case 'EXPIRED':
        return 'Se venció el tiempo para pagar y la habitación se liberó.';
      default:
        return '';
    }
  });
  private checked = false;

  constructor() {
    // Al volver de pagar se pregunta una vez, sin esperar a la revisión del servidor.
    effect(() => {
      const booking = this.returned();
      if (booking?.status === 'PENDING_PAYMENT' && !this.checked) {
        this.checked = true;
        void this.check(booking.id);
      }
    });

    let seconds = 0;
    const timer = setInterval(() => {
      this.now.set(Date.now());
      const waiting = this.bookings.hasValue()
        && this.bookings.value().some((booking) => booking.status === 'PENDING_PAYMENT');
      // El pago se confirma en el servidor: mientras haya uno pendiente se vuelve a mirar.
      if (++seconds % 5 === 0 && waiting) {
        this.bookings.reload();
      }
    }, 1000);
    inject(DestroyRef).onDestroy(() => clearInterval(timer));
  }

  /** Minutos y segundos que quedan para pagar; vacío si ya se terminaron. */
  protected remaining(booking: Booking): string {
    const left = Math.floor((Date.parse(booking.expiresAt!) - this.now()) / 1000);
    return left > 0 ? `${Math.floor(left / 60)}:${String(left % 60).padStart(2, '0')}` : '';
  }

  protected async pay(id: number): Promise<void> {
    this.error.set('');
    try {
      const link = await firstValueFrom(
        this.http.post<PaymentLink>(`${BOOKINGS}/${id}/payment`, null),
      );
      this.goToCheckout(link.url);
    } catch (error) {
      this.error.set(detailOf(error, 'No pudimos abrir el pago. Probá de nuevo.'));
      this.bookings.reload();
    }
  }

  private async check(id: number): Promise<void> {
    try {
      this.replace(await firstValueFrom(
        this.http.post<Booking>(`${BOOKINGS}/${id}/payment/check`, null),
      ));
    } catch {
      // Si el proveedor no responde, la revisión del servidor lo confirma después.
    }
  }

  private replace(updated: Booking): void {
    this.bookings.update((all) => all?.map((booking) => (booking.id === updated.id ? updated : booking)));
  }

  protected reviewed(booking: Booking): void {
    this.replace(booking);
    this.reviewing.set(undefined);
    this.thanked.set(booking.id);
  }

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
      this.replace(cancelled);
    } catch (error) {
      this.error.set(detailOf(error, 'No pudimos cancelar. Probá de nuevo.'));
    }
  }
}
