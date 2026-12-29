import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, RouterStateSnapshot, UrlTree, provideRouter } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { authInterceptor } from './auth.interceptor';
import { AuthService, Role } from './auth.service';
import { hostGuard } from './host.guard';

const sesion = (accessToken: string, role: Role = 'GUEST') => ({
  accessToken,
  user: { id: 1, name: 'Ana', email: 'a@prueba.test', role },
});

/** Deja correr las promesas pendientes. */
const esperar = () => new Promise((resolve) => setTimeout(resolve));

describe('Sesión', () => {
  let auth: AuthService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    auth = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  async function ingresar(role: Role = 'GUEST') {
    const ingreso = auth.login({ email: 'a@prueba.test', password: 'x' });
    http.expectOne('/api/auth/login').flush(sesion('viejo', role));
    await ingreso;
  }

  it('renueva una sola vez aunque se pida dos veces', async () => {
    const primera = auth.refresh();
    const segunda = auth.refresh();
    await esperar();

    http.expectOne('/api/auth/refresh').flush(sesion('nuevo'));

    expect(await primera).toBe(true);
    expect(await segunda).toBe(true);
    expect(auth.user()?.name).toBe('Ana');
  });

  it('queda sin sesión si no puede renovar', async () => {
    await ingresar();

    const renovacion = auth.refresh();
    await esperar();
    http.expectOne('/api/auth/refresh').flush(null, { status: 401, statusText: 'Unauthorized' });

    expect(await renovacion).toBe(false);
    expect(auth.user()).toBeNull();
  });

  it('manda el token y, si venció, renueva y reintenta', async () => {
    await ingresar();

    const respuesta = firstValueFrom(TestBed.inject(HttpClient).get('/api/host/bookings'));
    const primera = http.expectOne('/api/host/bookings');
    expect(primera.request.headers.get('Authorization')).toBe('Bearer viejo');
    primera.flush(null, { status: 401, statusText: 'Unauthorized' });
    await esperar();
    http.expectOne('/api/auth/refresh').flush(sesion('nuevo'));
    await esperar();
    const segunda = http.expectOne('/api/host/bookings');
    expect(segunda.request.headers.get('Authorization')).toBe('Bearer nuevo');
    segunda.flush([]);

    expect(await respuesta).toEqual([]);
  });

  const entrarAlPanel = () =>
    TestBed.runInInjectionContext(() =>
      hostGuard({} as ActivatedRouteSnapshot, { url: '/anfitrion' } as RouterStateSnapshot),
    );

  it('manda a ingresar a quien no tiene sesión', () => {
    expect(String(entrarAlPanel() as UrlTree)).toBe('/ingresar?volver=%2Fanfitrion');
  });

  it('devuelve al inicio a un huésped', async () => {
    await ingresar('GUEST');

    expect(String(entrarAlPanel() as UrlTree)).toBe('/');
  });

  it('deja pasar a un anfitrión', async () => {
    await ingresar('HOST');

    expect(entrarAlPanel()).toBe(true);
  });
});
