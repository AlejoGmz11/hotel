import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Home } from './home';

describe('Home', () => {
  function crear() {
    TestBed.configureTestingModule({
      imports: [Home],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(Home);
    TestBed.tick();
    const peticion = TestBed.inject(HttpTestingController).expectOne('/actuator/health');
    return { fixture, peticion };
  }

  it('avisa que la API está conectada', async () => {
    const { fixture, peticion } = crear();

    peticion.flush({ status: 'UP' });
    await fixture.whenStable();

    expect(fixture.nativeElement.textContent).toContain('API conectada');
  });

  it('avisa cuando la API no responde', async () => {
    const { fixture, peticion } = crear();

    peticion.flush('error', { status: 502, statusText: 'Bad Gateway' });
    await fixture.whenStable();

    expect(fixture.nativeElement.textContent).toContain('API sin conexión');
  });
});
