import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { DeferBlockBehavior, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { HostBookings, HostPanel } from './host-bookings';
import { HostHome } from './host-home';
import { Property } from './listing';
import { PropertyEditor } from './property-editor';

const borrador: Property = {
  id: 7,
  name: 'Hostería Arrayanes',
  type: 'INN',
  description: 'A 200 m del lago.',
  city: 'Bariloche',
  province: 'Río Negro',
  address: 'Av. Bustillo 1200',
  amenities: ['WIFI'],
  latitude: null,
  longitude: null,
  published: false,
  roomTypes: [],
  photos: [],
};
const habitacion = { id: 1, name: 'Doble', capacity: 2, pricePerNight: 78, rooms: 3 };
const completo: Property = {
  ...borrador,
  roomTypes: [habitacion],
  photos: [{ id: 1, url: '/api/photos/a.png' }],
};
const URL = '/api/host/properties';

/** Deja correr las promesas pendientes. */
const esperar = () => new Promise((resolve) => setTimeout(resolve));

describe('Anfitrión', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      // El mapa necesita un navegador de verdad.
      deferBlockBehavior: DeferBlockBehavior.Manual,
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  async function abrirEditor(property?: Property) {
    const fixture = TestBed.createComponent(PropertyEditor);
    if (property) {
      fixture.componentRef.setInput('id', String(property.id));
    }
    TestBed.tick();
    if (property) {
      http.expectOne(`${URL}/${property.id}`).flush(property);
    }
    await fixture.whenStable();
    const pagina: HTMLElement = fixture.nativeElement;
    const boton = (texto: string) =>
      [...pagina.querySelectorAll('button')].find((b) => b.textContent!.trim() === texto)!;
    const escribir = (id: string, valor: string) => {
      const campo = pagina.querySelector<HTMLInputElement>(`#${id}`)!;
      campo.value = valor;
      campo.dispatchEvent(new Event('input'));
    };
    const elegir = (size: number) => {
      const campo = pagina.querySelector<HTMLInputElement>('#photo-files')!;
      const archivo = new File(['x'], 'foto.png', { type: 'image/png' });
      Object.defineProperty(archivo, 'size', { value: size });
      Object.defineProperty(campo, 'files', { value: [archivo], configurable: true });
      campo.dispatchEvent(new Event('change'));
    };
    return { fixture, pagina, boton, escribir, elegir };
  }

  it('lista los alojamientos con su estado', async () => {
    const fixture = TestBed.createComponent(HostHome);
    TestBed.tick();
    http.expectOne(URL).flush([borrador]);
    await fixture.whenStable();

    expect(fixture.nativeElement.textContent).toContain('Hostería Arrayanes');
    expect(fixture.nativeElement.textContent).toContain('Borrador');
  });

  it('guarda la ubicación completa y no la deja por la mitad', async () => {
    const { fixture, pagina, boton, escribir } = await abrirEditor(borrador);

    escribir('latitude', '-41.13352');
    boton('Guardar cambios').click();
    await esperar();
    await fixture.whenStable();
    http.expectNone(`${URL}/7`);
    expect(pagina.textContent).toContain('Completá latitud y longitud');

    escribir('longitude', '-71.31024');
    boton('Guardar cambios').click();
    await esperar();
    const peticion = http.expectOne(`${URL}/7`);
    expect(peticion.request.body).toMatchObject({ latitude: -41.13352, longitude: -71.31024 });
    peticion.flush(borrador);
  });

  it('muestra las reservas recibidas y sus números', async () => {
    const recibida = {
      id: 5,
      propertyId: 7,
      propertyName: 'Hostería Arrayanes',
      roomTypeName: 'Doble',
      checkIn: '2099-01-12',
      checkOut: '2099-01-15',
      nights: 3,
      guests: 2,
      guestName: 'Bruno',
      phone: '351 555-0000',
      income: 1234.5,
      status: 'CONFIRMED' as const,
    };
    const panel: HostPanel = {
      summary: { monthIncome: 1234.5, occupancy: 10, newBookings: 1, rating: 4.5, reviewCount: 2 },
      bookings: [recibida, { ...recibida, id: 6, guestName: 'Carla', phone: null, status: 'CANCELLED' }],
    };
    const fixture = TestBed.createComponent(HostBookings);
    TestBed.tick();
    http.expectOne('/api/host/bookings').flush(panel);
    await fixture.whenStable();
    const pagina: HTMLElement = fixture.nativeElement;

    expect(pagina.textContent).toContain('US$ 1.234,5');
    expect(pagina.textContent).toContain('10 %');
    expect(pagina.textContent).toContain('4,5');
    expect(pagina.querySelector('a[href="tel:351555-0000"]')).not.toBeNull();
    expect(pagina.textContent).not.toContain('Carla');

    [...pagina.querySelectorAll('button')].find((b) => b.textContent!.trim() === 'Canceladas')!.click();
    await fixture.whenStable();
    expect(pagina.textContent).toContain('Carla');
    expect(pagina.textContent).not.toContain('Bruno');
  });

  it('en uno nuevo solo pide los datos', async () => {
    const { pagina } = await abrirEditor();

    expect(pagina.textContent).toContain('Crear alojamiento');
    expect(pagina.querySelector('#photo-files')).toBeNull();
  });

  it('no deja publicar un borrador incompleto', async () => {
    const { boton } = await abrirEditor(borrador);

    expect(boton('Publicar').disabled).toBe(true);
  });

  it('publica cuando hay habitación y foto', async () => {
    const { fixture, pagina, boton } = await abrirEditor(completo);

    boton('Publicar').click();
    const peticion = http.expectOne(`${URL}/7/publish`);
    expect(peticion.request.method).toBe('POST');
    peticion.flush({ ...completo, published: true });
    await esperar();
    await fixture.whenStable();

    expect(pagina.textContent).toContain('Tu alojamiento está visible');
  });

  it('agrega una habitación y la muestra', async () => {
    const { fixture, pagina, boton, escribir } = await abrirEditor(borrador);
    escribir('room-name', 'Doble');
    escribir('room-price', '78');
    escribir('room-count', '3');

    boton('Agregar').click();
    const peticion = http.expectOne(`${URL}/7/room-types`);
    expect(peticion.request.body).toEqual({
      name: 'Doble',
      capacity: 2,
      pricePerNight: 78,
      rooms: 3,
    });
    peticion.flush({ ...borrador, roomTypes: [habitacion] });
    await esperar();
    await fixture.whenStable();

    expect(pagina.textContent).toContain('US$ 78 por noche');
  });

  it('sube una foto', async () => {
    const { fixture, pagina, elegir } = await abrirEditor(borrador);

    elegir(1000);
    const peticion = http.expectOne(`${URL}/7/photos`);
    expect(peticion.request.body).toBeInstanceOf(FormData);
    peticion.flush(completo);
    await esperar();
    await fixture.whenStable();

    expect(pagina.textContent).toContain('Portada');
  });

  it('no sube una foto de más de 5 MB', async () => {
    const { fixture, pagina, elegir } = await abrirEditor(borrador);

    elegir(6 * 1024 * 1024);
    await fixture.whenStable();

    expect(pagina.textContent).toContain('foto.png supera los 5 MB');
  });
});
