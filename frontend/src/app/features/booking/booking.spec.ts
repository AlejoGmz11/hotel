import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Type } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { PropertyDetail } from '../search/catalog';
import { Booking } from './booking';
import { Checkout } from './checkout';
import { GO_TO_CHECKOUT } from './payment';
import { SimulatedPayment } from './simulated-payment';
import { Trips } from './trips';

const alojamiento: PropertyDetail = {
  id: 9,
  name: 'Hostería Arrayanes',
  type: 'INN',
  description: 'A 200 m del lago.',
  city: 'Bariloche',
  province: 'Río Negro',
  amenities: [],
  photos: [],
  rating: { average: null, count: 0 },
  reviews: [],
  location: null,
  rooms: [
    {
      id: 2,
      name: 'Suite',
      capacity: 2,
      pricePerNight: 112,
      available: 1,
      quote: { nights: 4, pricePerNight: 112, subtotal: 448, serviceFee: 36, total: 484 },
    },
  ],
};

const reserva: Booking = {
  id: 5,
  propertyId: 9,
  propertyName: 'Hostería Arrayanes',
  propertyPublished: true,
  city: 'Bariloche',
  province: 'Río Negro',
  address: 'Av. Bustillo 1200',
  coverUrl: null,
  roomTypeName: 'Suite',
  checkIn: '2099-01-12',
  checkOut: '2099-01-16',
  nights: 4,
  guests: 2,
  guestName: 'Bruno',
  total: 484,
  status: 'CONFIRMED',
  cancellableUntil: '2099-01-05',
  cancellable: true,
  expiresAt: null,
  chargeArs: 726000,
  refundPending: false,
  reviewable: false,
};

const pendiente: Booking = {
  ...reserva,
  status: 'PENDING_PAYMENT',
  expiresAt: new Date(Date.now() + 15 * 60_000).toISOString(),
};

/** Deja correr las promesas pendientes. */
const esperar = () => new Promise((resolve) => setTimeout(resolve));

describe('Reservas', () => {
  let http: HttpTestingController;
  const irAPagar = vi.fn();

  beforeEach(() => {
    irAPagar.mockReset();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: GO_TO_CHECKOUT, useValue: irAPagar },
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  async function abrir<T>(component: Type<T>, inputs: Record<string, string>, url: string, datos: object) {
    const fixture = TestBed.createComponent(component);
    for (const [nombre, valor] of Object.entries(inputs)) {
      fixture.componentRef.setInput(nombre, valor);
    }
    TestBed.tick();
    http.expectOne((r) => r.url === url).flush(datos);
    for (const info of http.match('/api/payments/info')) {
      info.flush({ provider: 'MERCADO_PAGO', arsPerUsd: 1500, holdMinutes: 15 });
    }
    await fixture.whenStable();
    const pagina: HTMLElement = fixture.nativeElement;
    const boton = (texto: string) =>
      [...pagina.querySelectorAll('button')].find((b) => b.textContent!.trim() === texto)!;
    return { fixture, pagina, boton };
  }

  const viaje = { id: '9', roomType: '2', checkIn: '2099-01-12', checkOut: '2099-01-16' };

  function completarTelefono(pagina: HTMLElement) {
    const campo = pagina.querySelector<HTMLInputElement>('#guestName')!;
    campo.value = 'Bruno';
    campo.dispatchEvent(new Event('input'));
    const telefono = pagina.querySelector<HTMLInputElement>('#phone')!;
    telefono.value = '351 555-0000';
    telefono.dispatchEvent(new Event('input'));
  }

  it('reserva sin mandar precios y manda a pagar', async () => {
    const { fixture, pagina, boton } = await abrir(Checkout, viaje, '/api/properties/9', alojamiento);
    expect(pagina.textContent).toContain('US$ 484');
    expect(pagina.textContent).toContain('$ 726.000');

    completarTelefono(pagina);
    boton('Pagar US$ 484 con Mercado Pago').click();
    const peticion = http.expectOne('/api/bookings');
    expect(peticion.request.body).toEqual({
      roomTypeId: 2,
      checkIn: '2099-01-12',
      checkOut: '2099-01-16',
      guests: 2,
      guestName: 'Bruno',
      phone: '351 555-0000',
    });
    peticion.flush(pendiente);
    await esperar();
    http.expectOne('/api/bookings/5/payment').flush({ url: 'https://mercadopago.test/pagar' });
    await esperar();
    await fixture.whenStable();

    expect(irAPagar).toHaveBeenCalledWith('https://mercadopago.test/pagar');
  });

  it('si no se puede abrir el pago, la reserva queda en mis viajes', async () => {
    const { fixture, pagina, boton } = await abrir(Checkout, viaje, '/api/properties/9', alojamiento);
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    completarTelefono(pagina);
    boton('Pagar US$ 484 con Mercado Pago').click();
    http.expectOne('/api/bookings').flush(pendiente);
    await esperar();
    http.expectOne('/api/bookings/5/payment').flush(null, { status: 502, statusText: 'Bad Gateway' });
    await esperar();
    await fixture.whenStable();

    expect(navegar).toHaveBeenCalledWith(['/mis-viajes'], { queryParams: { reserva: 5 } });
  });

  it('muestra por qué no se pudo reservar', async () => {
    const { fixture, pagina, boton } = await abrir(Checkout, viaje, '/api/properties/9', alojamiento);

    completarTelefono(pagina);
    boton('Pagar US$ 484 con Mercado Pago').click();
    http
      .expectOne('/api/bookings')
      .flush({ detail: 'No quedan habitaciones para esas fechas' }, { status: 409, statusText: 'Conflict' });
    await esperar();
    await fixture.whenStable();

    expect(pagina.textContent).toContain('No quedan habitaciones para esas fechas');
  });

  it('al volver de pagar pregunta cómo quedó y lo avisa', async () => {
    const { fixture, pagina } = await abrir(Trips, { reserva: '5' }, '/api/bookings/me', [pendiente]);
    expect(pagina.textContent).toContain('Te guardamos la habitación por');

    http.expectOne('/api/bookings/5/payment/check').flush(reserva);
    await esperar();
    await fixture.whenStable();

    expect(pagina.textContent).toContain('Tu reserva quedó confirmada');
    expect(pagina.textContent).not.toContain('Completar pago');
  });

  it('completa un pago pendiente desde mis viajes', async () => {
    const { boton } = await abrir(Trips, {}, '/api/bookings/me', [pendiente]);

    boton('Completar pago').click();
    http.expectOne('/api/bookings/5/payment').flush({ url: '/pago-simulado/5' });
    await esperar();

    expect(irAPagar).toHaveBeenCalledWith('/pago-simulado/5');
  });

  it('en el pago simulado un rechazo deja la reserva esperando', async () => {
    const { fixture, pagina, boton } = await abrir(
      SimulatedPayment,
      { id: '5' },
      '/api/bookings/me',
      [pendiente],
    );

    boton('Rechazar pago').click();
    const peticion = http.expectOne('/api/bookings/5/payment/simulate');
    expect(peticion.request.body).toEqual({ approve: false });
    peticion.flush(pendiente);
    await esperar();
    await fixture.whenStable();

    expect(pagina.textContent).toContain('Pago rechazado');
  });

  it('publica la reseña de una estadía terminada', async () => {
    const terminada: Booking = { ...reserva, status: 'COMPLETED', cancellable: false, reviewable: true };
    const { fixture, pagina, boton } = await abrir(Trips, {}, '/api/bookings/me', [terminada]);
    boton('Pasados').click();
    await fixture.whenStable();
    boton('Dejar reseña').click();
    await fixture.whenStable();

    const comentario = pagina.querySelector('textarea')!;
    comentario.value = 'Muy lindo';
    comentario.dispatchEvent(new Event('input'));
    boton('Publicar reseña').click();
    await esperar();
    await fixture.whenStable();
    http.expectNone('/api/bookings/5/review');
    expect(pagina.textContent).toContain('Elegí un puntaje');

    pagina.querySelector<HTMLInputElement>('input[type=radio][value="4"]')!.click();
    boton('Publicar reseña').click();
    await esperar();
    const peticion = http.expectOne('/api/bookings/5/review');
    expect(peticion.request.body).toEqual({ rating: 4, comment: 'Muy lindo' });
    peticion.flush({ ...terminada, reviewable: false });
    await esperar();
    await fixture.whenStable();

    expect(pagina.textContent).toContain('Tu reseña ya está publicada');
    expect(boton('Dejar reseña')).toBeUndefined();
  });

  it('cancela recién al segundo toque y la pasa a cancelados', async () => {
    const { fixture, pagina, boton } = await abrir(Trips, {}, '/api/bookings/me', [reserva]);
    http.expectNone('/api/bookings/5/cancel');

    boton('Cancelar').click();
    await fixture.whenStable();
    boton('¿Seguro? Tocá de nuevo').click();
    http.expectOne('/api/bookings/5/cancel').flush({ ...reserva, status: 'CANCELLED', cancellable: false });
    await esperar();
    await fixture.whenStable();
    expect(pagina.textContent).not.toContain('Hostería Arrayanes');

    boton('Cancelados').click();
    await fixture.whenStable();
    expect(pagina.textContent).toContain('Hostería Arrayanes');
  });
});
