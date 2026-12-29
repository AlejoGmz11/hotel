import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { App } from './app';
import { AuthService } from './core/auth/auth.service';

describe('App', () => {
  function crear() {
    TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    return TestBed.createComponent(App);
  }

  const encabezado = (fixture: ReturnType<typeof crear>): string =>
    fixture.nativeElement.querySelector('header').textContent;

  it('ofrece ingresar a quien no tiene sesión', async () => {
    const fixture = crear();
    await fixture.whenStable();

    expect(encabezado(fixture)).toContain('posada');
    expect(encabezado(fixture)).toContain('Ingresar');
    expect(encabezado(fixture)).not.toContain('Modo anfitrión');
  });

  it('muestra el modo anfitrión solo a un anfitrión', async () => {
    const fixture = crear();
    const ingreso = TestBed.inject(AuthService).login({ email: 'a@prueba.test', password: 'x' });
    TestBed.inject(HttpTestingController)
      .expectOne('/api/auth/login')
      .flush({ accessToken: 't', user: { id: 1, name: 'Ana', email: 'a@prueba.test', role: 'HOST' } });
    await ingreso;
    await fixture.whenStable();

    expect(encabezado(fixture)).toContain('Ana');
    expect(encabezado(fixture)).toContain('Modo anfitrión');
  });
});
