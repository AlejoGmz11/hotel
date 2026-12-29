import { HttpClient, httpResource } from '@angular/common/http';
import { Component, computed, inject, input, linkedSignal, signal } from '@angular/core';
import { FormField, FormRoot, form, maxLength, pattern, required } from '@angular/forms/signals';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { formatDay } from '../../core/dates';
import { PROPERTIES, PropertyDetail, detailOf } from '../search/catalog';
import { BOOKINGS, Booking } from './booking';
import { GO_TO_CHECKOUT, PAYMENT_INFO, PaymentInfo, PaymentLink, formatPesos } from './payment';

@Component({
  selector: 'app-checkout',
  imports: [FormField, FormRoot, RouterLink],
  template: `
    <main class="mx-auto max-w-4xl px-4 py-6 sm:px-8">
      <a [routerLink]="['/alojamientos', id()]" [queryParams]="trip()" class="text-sm font-semibold text-primary">
        ← Volver
      </a>
      <h1 class="mt-2 font-display text-3xl font-bold">Confirmá tu reserva</h1>

      @if (stay.isLoading()) {
        <p class="mt-6 text-muted">Cargando…</p>
      } @else if (room(); as chosen) {
        <div class="mt-6 gap-10 md:grid md:grid-cols-[1fr_20rem]">
          <section class="self-start rounded-2xl border border-line p-5 md:order-2">
            <h2 class="font-bold">{{ stay.value()!.name }}</h2>
            <p class="text-sm text-muted">{{ chosen.name }}</p>
            <p class="mt-2 text-sm">
              {{ day(checkIn()!) }} – {{ day(checkOut()!) }} · {{ people() }}
              {{ people() === 1 ? 'huésped' : 'huéspedes' }}
            </p>
            <dl class="mt-4 flex flex-col gap-2 border-t border-line pt-4">
              <div class="flex justify-between">
                <dt>US$ {{ chosen.quote!.pricePerNight }} × {{ chosen.quote!.nights }}
                  {{ chosen.quote!.nights === 1 ? 'noche' : 'noches' }}</dt>
                <dd>US$ {{ chosen.quote!.subtotal }}</dd>
              </div>
              <div class="flex justify-between">
                <dt>Cargo por servicio</dt>
                <dd>US$ {{ chosen.quote!.serviceFee }}</dd>
              </div>
              <div class="flex justify-between border-t border-line pt-2 text-lg font-bold">
                <dt>Total</dt>
                <dd>US$ {{ chosen.quote!.total }}</dd>
              </div>
            </dl>
          </section>

          <form [formRoot]="form" class="mt-6 flex flex-col gap-4 md:mt-0">
            <h2 class="font-display text-xl font-bold">Datos del huésped principal</h2>
            <div>
              <label for="guestName" class="label">Nombre y apellido</label>
              <input id="guestName" autocomplete="name" class="field" [formField]="form.guestName" />
              @if (form.guestName().touched() && form.guestName().errors()[0]; as problem) {
                <p class="field-error">{{ problem.message }}</p>
              }
            </div>
            <div>
              <label for="phone" class="label">Teléfono</label>
              <input id="phone" type="tel" autocomplete="tel" class="field" [formField]="form.phone" />
              @if (form.phone().touched() && form.phone().errors()[0]; as problem) {
                <p class="field-error">{{ problem.message }}</p>
              }
            </div>
            @if (payment(); as info) {
              <p class="text-sm text-muted">
                Te guardamos la habitación {{ info.holdMinutes }} minutos mientras pagás. Si el pago no se
                completa, se libera. Podés cancelar gratis hasta 7 días antes de llegar.
              </p>
              @if (info.provider === 'MERCADO_PAGO') {
                <p class="text-sm text-muted">
                  Vas a pagar en el sitio de Mercado Pago (modo de prueba). La app nunca ve los datos de tu
                  tarjeta. Se cobra en pesos: {{ pesos(chosen.quote!.total * info.arsPerUsd) }}.
                </p>
              } @else if (info.provider === 'SIMULATED') {
                <p class="text-sm text-muted">Los pagos están simulados: no se cobra nada.</p>
              } @else {
                <p class="field-error">El pago en línea no está configurado.</p>
              }
            }
            @if (error()) {
              <p class="field-error" role="alert">{{ error() }}</p>
            }
            <button type="submit" class="button" [disabled]="form().submitting() || !canPay()">
              {{ 'Pagar US$ ' + chosen.quote!.total + (payment()?.provider === 'MERCADO_PAGO' ? ' con Mercado Pago' : '') }}
            </button>
          </form>
        </div>
      } @else {
        <p class="field-error mt-6" role="alert">{{ unavailable() }}</p>
      }
    </main>
  `,
})
export class Checkout {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly auth = inject(AuthService);
  private readonly goToCheckout = inject(GO_TO_CHECKOUT);

  readonly id = input.required<string>();
  readonly roomType = input<string>();
  readonly checkIn = input<string>();
  readonly checkOut = input<string>();
  readonly guests = input<string>();

  protected readonly day = formatDay;
  protected readonly pesos = formatPesos;
  private readonly info = httpResource<PaymentInfo>(() => PAYMENT_INFO);
  protected readonly payment = computed(() => (this.info.hasValue() ? this.info.value() : undefined));
  protected readonly canPay = computed(() => !!this.payment() && this.payment()!.provider !== 'DISABLED');
  protected readonly people = computed(() => Number(this.guests() ?? 2));
  protected readonly trip = computed(() => ({
    checkIn: this.checkIn(),
    checkOut: this.checkOut(),
    guests: this.guests(),
  }));

  /** Sin las dos fechas no hay nada que cotizar. */
  protected readonly stay = httpResource<PropertyDetail>(() =>
    this.checkIn() && this.checkOut()
      ? { url: `${PROPERTIES}/${this.id()}`, params: { checkIn: this.checkIn()!, checkOut: this.checkOut()! } }
      : undefined,
  );
  protected readonly room = computed(() => {
    const rooms = this.stay.hasValue() ? this.stay.value().rooms : [];
    return rooms.find(
      (room) =>
        room.id === Number(this.roomType()) && !!room.available && room.capacity >= this.people(),
    );
  });
  protected readonly unavailable = computed(() =>
    detailOf(this.stay.error(), 'Esa habitación ya no está disponible. Elegí otra o cambiá las fechas.'),
  );

  protected readonly error = signal('');
  private readonly model = linkedSignal(() => ({
    guestName: this.auth.user()?.name ?? '',
    phone: '',
  }));
  protected readonly form = form(
    this.model,
    (path) => {
      required(path.guestName, { message: 'Indicá quién se va a alojar' });
      maxLength(path.guestName, 80, { message: 'Hasta 80 caracteres' });
      required(path.phone, { message: 'Dejá un teléfono de contacto' });
      pattern(path.phone, /^[0-9+()\- ]{6,30}$/, { message: 'Ese teléfono no parece válido' });
    },
    { submission: { action: () => this.book() } },
  );

  private async book(): Promise<void> {
    this.error.set('');
    let booking: Booking;
    try {
      booking = await firstValueFrom(
        this.http.post<Booking>(BOOKINGS, {
          ...this.model(),
          roomTypeId: Number(this.roomType()),
          checkIn: this.checkIn(),
          checkOut: this.checkOut(),
          guests: this.people(),
        }),
      );
    } catch (error) {
      this.error.set(detailOf(error, 'No pudimos reservar. Probá de nuevo.'));
      return;
    }
    try {
      const link = await firstValueFrom(
        this.http.post<PaymentLink>(`${BOOKINGS}/${booking.id}/payment`, null),
      );
      this.goToCheckout(link.url);
    } catch {
      // La habitación ya quedó apartada: desde Mis viajes se puede reintentar el pago.
      await this.router.navigate(['/mis-viajes'], { queryParams: { reserva: booking.id } });
    }
  }
}
