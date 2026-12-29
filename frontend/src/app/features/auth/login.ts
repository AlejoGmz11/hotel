import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, input, signal } from '@angular/core';
import { FormField, FormRoot, email, form, required } from '@angular/forms/signals';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { AuthLayout } from './auth-layout';

@Component({
  selector: 'app-login',
  imports: [AuthLayout, FormField, FormRoot, RouterLink],
  template: `
    <app-auth-layout heading="Bienvenido a posada">
      <form [formRoot]="form" class="flex flex-col gap-4">
        <div>
          <label for="email" class="label">Email</label>
          <input id="email" type="email" autocomplete="email" class="field" [formField]="form.email" />
          @if (form.email().touched() && form.email().errors()[0]; as problem) {
            <p class="field-error">{{ problem.message }}</p>
          }
        </div>
        <div>
          <label for="password" class="label">Contraseña</label>
          <input id="password" type="password" autocomplete="current-password" class="field"
            [formField]="form.password" />
          @if (form.password().touched() && form.password().errors()[0]; as problem) {
            <p class="field-error">{{ problem.message }}</p>
          }
        </div>
        @if (error()) {
          <p class="field-error" role="alert">{{ error() }}</p>
        }
        <button type="submit" class="button" [disabled]="form().submitting()">Ingresar</button>
        <p class="text-center text-sm text-muted">
          ¿No tenés cuenta?
          <a routerLink="/registro" queryParamsHandling="preserve" class="font-bold text-primary">
            Registrate
          </a>
        </p>
      </form>
    </app-auth-layout>
  `,
})
export class Login {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  /** Página a la que se quería entrar; llega como ?volver= */
  readonly volver = input<string>();

  protected readonly error = signal('');
  private readonly model = signal({ email: '', password: '' });
  protected readonly form = form(
    this.model,
    (path) => {
      required(path.email, { message: 'Escribí tu email' });
      email(path.email, { message: 'Ese email no es válido' });
      required(path.password, { message: 'Escribí tu contraseña' });
    },
    { submission: { action: () => this.send() } },
  );

  private async send(): Promise<void> {
    this.error.set('');
    try {
      await this.auth.login(this.model());
      await this.router.navigateByUrl(this.volver() || '/');
    } catch (error) {
      this.error.set(
        error instanceof HttpErrorResponse && error.status === 401
          ? 'Email o contraseña incorrectos'
          : 'No pudimos ingresar. Probá de nuevo en un momento.',
      );
    }
  }
}
