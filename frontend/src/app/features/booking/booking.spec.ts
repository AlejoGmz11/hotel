import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Type } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { PropertyDetail } from '../search/catalog';
import { Booking } from './booking';
import { Checkout } from './checkout';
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
};

/** Deja correr las promesas pendientes. */
const esperar = () => new Promise((resolve) => setTimeout(resolve));

describe('Reservas', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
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

  it('reserva sin mandar precios y lleva a mis viajes', async () => {
    const { fixture, pagina, boton } = await abrir(Checkout, viaje, '/api/properties/9', alojamiento);
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    expect(pagina.textContent).toContain('US$ 484');

    completarTelefono(pagina);
    boton('Confirmar reserva').click();
    const peticion = http.expectOne('/api/bookings');
    expect(peticion.request.body).toEqual({
      roomTypeId: 2,
      checkIn: '2099-01-12',
      checkOut: '2099-01-16',
      guests: 2,
      guestName: 'Bruno',
      phone: '351 555-0000',
    });
    peticion.flush(reserva);
    await esperar();
    await fixture.whenStable();

    expect(navegar).toHaveBeenCalledWith(['/mis-viajes'], { queryParams: { nueva: 5 } });
  });

  it('muestra por qué no se pudo reservar', async () => {
    const { fixture, pagina, boton } = await abrir(Checkout, viaje, '/api/properties/9', alojamiento);

    completarTelefono(pagina);
    boton('Confirmar reserva').click();
    http
      .expectOne('/api/bookings')
      .flush({ detail: 'No quedan habitaciones para esas fechas' }, { status: 409, statusText: 'Conflict' });
    await esperar();
    await fixture.whenStable();

    expect(pagina.textContent).toContain('No quedan habitaciones para esas fechas');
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
