import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Type } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { Home } from '../home/home';
import { Card, PropertyDetail } from './catalog';
import { Detail } from './detail';
import { Results } from './results';

const card: Card = {
  id: 9,
  name: 'Hostería Arrayanes',
  type: 'INN',
  city: 'Bariloche',
  province: 'Río Negro',
  amenities: ['WIFI'],
  coverUrl: '/seed/bariloche.svg',
  fromPrice: 78,
};

const detalle: PropertyDetail = {
  id: 9,
  name: 'Hostería Arrayanes',
  type: 'INN',
  description: 'A 200 m del lago.',
  city: 'Bariloche',
  province: 'Río Negro',
  amenities: ['WIFI'],
  photos: ['/seed/bariloche.svg'],
  rooms: [
    { id: 1, name: 'Doble', capacity: 2, pricePerNight: 78, available: 0, quote: null },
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

describe('Búsqueda', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
  });

  afterEach(() => TestBed.inject(HttpTestingController).verify());

  async function abrir<T>(component: Type<T>, inputs: Record<string, unknown>, respuesta: object) {
    const fixture = TestBed.createComponent(component);
    for (const [nombre, valor] of Object.entries(inputs)) {
      fixture.componentRef.setInput(nombre, valor);
    }
    TestBed.tick();
    const peticion = TestBed.inject(HttpTestingController).expectOne((r) =>
      r.url.startsWith('/api/properties'),
    );
    peticion.flush(respuesta);
    await fixture.whenStable();
    const pagina: HTMLElement = fixture.nativeElement;
    return { fixture, pagina, peticion: peticion.request };
  }

  const resultados = { items: [card], page: 0, totalPages: 1, totalItems: 1 };

  it('el inicio muestra lo publicado', async () => {
    const { pagina } = await abrir(Home, {}, resultados);

    expect(pagina.textContent).toContain('Hostería Arrayanes');
    expect(pagina.textContent).toContain('US$ 78');
  });

  it('manda los filtros de la URL y calcula el total de la estadía', async () => {
    const { pagina, peticion } = await abrir(
      Results,
      { city: 'Bariloche', checkIn: '2099-01-12', checkOut: '2099-01-16', amenity: 'WIFI' },
      resultados,
    );

    expect(peticion.params.get('city')).toBe('Bariloche');
    expect(peticion.params.getAll('amenity')).toEqual(['WIFI']);
    expect(peticion.params.has('type')).toBe(false);
    expect(pagina.textContent).toContain('1 alojamiento en Bariloche');
    expect(pagina.textContent).toContain('US$ 312 por 4 noches');
  });

  it('el buscador no acepta una salida anterior a la llegada', async () => {
    const { fixture, pagina } = await abrir(Home, {}, resultados);
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate');
    const escribir = (id: string, valor: string) => {
      const campo = pagina.querySelector<HTMLInputElement>(`#${id}`)!;
      campo.value = valor;
      campo.dispatchEvent(new Event('input'));
    };

    escribir('checkIn', '2099-01-16');
    escribir('checkOut', '2099-01-12');
    pagina.querySelector<HTMLButtonElement>('button[type=submit]')!.click();
    await fixture.whenStable();

    expect(navegar).not.toHaveBeenCalled();
    expect(pagina.textContent).toContain('La salida tiene que ser después de la llegada');
  });

  it('el detalle elige una habitación libre y muestra el total', async () => {
    const { pagina } = await abrir(
      Detail,
      { id: '9', checkIn: '2099-01-12', checkOut: '2099-01-16' },
      detalle,
    );

    expect(pagina.textContent).toContain('sin lugar en esas fechas');
    expect(pagina.querySelector<HTMLInputElement>('input[value="2"]')!.checked).toBe(true);
    expect(pagina.textContent).toContain('US$ 484');
    const reservar = pagina.querySelector('a.button')!.getAttribute('href');
    expect(reservar).toContain('/alojamientos/9/reservar?roomType=2&checkIn=2099-01-12');
  });
});
