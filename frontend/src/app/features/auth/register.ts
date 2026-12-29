import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, input, signal } from '@angular/core';
import {
  FormField,
  FormRoot,
  email,
  form,
  maxLength,
  minLength,
  required,
} from '@angular/forms/signals';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { AuthLayout } from './auth-layout';

@Component({
  selector: 'app-register',
  imports: [AuthLayout, FormField, FormRoot, RouterLink],
  template: `
    <app-auth-layout heading="Creá tu cuenta">
      <form [formRoot]="form" class="flex flex-col gap-4">
        <div>
          <label for="name" class="label">Nombre y apellido</label>
          <input id="name" autocomplete="name" class="field" [formField]="form.name" />
          @if (form.name().touched() && form.name().errors()[0]; as problem) {
            <p class="field-error">{{ problem.message }}</p>
          }
        </div>
        <div>
          <label for="email" class="label">Email</label>
          <input id="email" type="email" autocomplete="email" class="field" [formField]="form.email" />
          @if (form.email().touched() && form.email().errors()[0]; as problem) {
            <p class="field-error">{{ problem.message }}</p>
          }
        </div>
        <div>
          <label for="password" class="label">Contraseña</label>
          <input id="password" type="password" autocomplete="new-password" class="field"
            [formField]="form.password" />
          @if (form.password().touched() && form.password().errors()[0]; as problem) {
            <p class="field-error">{{ problem.message }}</p>
          }
        </div>
        <label class="flex min-h-11 items-center gap-3 text-sm">
          <input type="checkbox" class="size-5 accent-primary" [formField]="form.host" />
          Quiero publicar alojamientos
        </label>
        @if (error()) {
          <p class="field-error" role="alert">{{ error() }}</p>
        }
        <button type="submit" class="button" [disabled]="form().submitting()">Registrarme</button>
        <p class="text-center text-sm text-muted">
          ¿Ya tenés cuenta?
          <a routerLink="/ingresar" queryParamsHandling="preserve" class="font-bold text-primary">
            Ingresá
          </a>
        </p>
      </form>
    </app-auth-layout>
  `,
})
export class Register {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  readonly volver = input<string>();

  protected readonly error = signal('');
  private readonly model = signal({ name: '', email: '', password: '', host: false });
  protected readonly form = form(
    this.model,
    (path) => {
      required(path.name, { message: 'Escribí tu nombre' });
      maxLength(path.name, 100, { message: 'Hasta 100 caracteres' });
      required(path.email, { message: 'Escribí tu email' });
      email(path.email, { message: 'Ese email no es válido' });
      required(path.password, { message: 'Elegí una contraseña' });
      minLength(path.password, 8, { message: 'Al menos 8 caracteres' });
      maxLength(path.password, 72, { message: 'Hasta 72 caracteres' });
    },
    { submission: { action: () => this.send() } },
  );

  private async send(): Promise<void> {
    this.error.set('');
    try {
      await this.auth.register(this.model());
      await this.router.navigateByUrl(this.volver() || '/');
    } catch (error) {
      this.error.set(
        error instanceof HttpErrorResponse && error.status === 409
          ? 'Ya existe una cuenta con ese email'
          : 'No pudimos crear la cuenta. Revisá los datos y probá de nuevo.',
      );
    }
  }
}
