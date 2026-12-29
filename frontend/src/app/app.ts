import { Component, inject, signal } from '@angular/core';
import { Router, RouterLink, RouterOutlet } from '@angular/router';
import { AuthService } from './core/auth/auth.service';

@Component({
  imports: [RouterLink, RouterOutlet],
  selector: 'app-root',
  template: `
    <header class="border-b border-line">
      <div class="mx-auto flex min-h-20 max-w-7xl flex-wrap items-center justify-between gap-x-3 px-4 py-2 sm:px-8">
        <a routerLink="/" class="font-display text-2xl font-bold text-primary">posada</a>
        <nav class="flex flex-wrap items-center gap-4 text-sm font-semibold">
          @if (auth.user(); as user) {
            <a routerLink="/favoritos" class="flex min-h-11 items-center">Favoritos</a>
            <a routerLink="/mis-viajes" class="flex min-h-11 items-center">
              <span class="sm:hidden">Viajes</span><span class="hidden sm:inline">Mis viajes</span>
            </a>
            @if (user.role === 'HOST') {
              <a routerLink="/anfitrion" class="flex min-h-11 items-center">
                <span class="sm:hidden">Anfitrión</span><span class="hidden sm:inline">Modo anfitrión</span>
              </a>
            }
            <span class="hidden max-w-40 truncate text-muted sm:inline">{{ user.name }}</span>
            <button type="button" class="button-secondary" (click)="logout()">Salir</button>
          } @else {
            <a routerLink="/ingresar" class="button-secondary">Ingresar</a>
          }
        </nav>
      </div>
      @if (logoutFailed()) {
        <p class="field-error px-4 pb-2 text-right" role="alert">No pudimos cerrar la sesión.</p>
      }
    </header>
    <router-outlet />
  `,
})
export class App {
  protected readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  protected readonly logoutFailed = signal(false);

  protected async logout(): Promise<void> {
    this.logoutFailed.set(false);
    try {
      await this.auth.logout();
      await this.router.navigateByUrl('/');
    } catch {
      this.logoutFailed.set(true);
    }
  }
}
