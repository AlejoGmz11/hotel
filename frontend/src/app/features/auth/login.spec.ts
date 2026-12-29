import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Login } from './login';

describe('Login', () => {
  async function crear() {
    TestBed.configureTestingModule({
      imports: [Login],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(Login);
    await fixture.whenStable();
    const pagina: HTMLElement = fixture.nativeElement;
    const escribir = (id: string, valor: string) => {
      const campo = pagina.querySelector<HTMLInputElement>(`#${id}`)!;
      campo.value = valor;
      campo.dispatchEvent(new Event('input'));
    };
    const enviar = async () => {
      pagina.querySelector('form')!.dispatchEvent(new Event('submit'));
      await fixture.whenStable();
    };
    return { fixture, pagina, escribir, enviar, http: TestBed.inject(HttpTestingController) };
  }

  it('no llama a la API con el formulario vacío', async () => {
    const { pagina, enviar, http } = await crear();

    await enviar();

    http.expectNone('/api/auth/login');
    expect(pagina.textContent).toContain('Escribí tu email');
  });

  it('avisa cuando las credenciales no coinciden', async () => {
    const { fixture, pagina, escribir, http } = await crear();
    escribir('email', 'a@prueba.test');
    escribir('password', 'x');

    pagina.querySelector('form')!.dispatchEvent(new Event('submit'));
    http.expectOne('/api/auth/login').flush(null, { status: 401, statusText: 'Unauthorized' });
    await fixture.whenStable();

    expect(pagina.textContent).toContain('Email o contraseña incorrectos');
  });
});
