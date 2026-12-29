import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

export type Role = 'GUEST' | 'HOST' | 'ADMIN';

export interface User {
  id: number;
  name: string;
  email: string;
  role: Role;
}

export interface Session {
  accessToken: string;
  user: User;
}

export interface Credentials {
  email: string;
  password: string;
}

export interface Registration extends Credentials {
  name: string;
  host: boolean;
}

/**
 * El access token vive solo en memoria. Lo que mantiene la sesión entre recargas es el
 * refresh token, una cookie que el navegador manda sola y que JavaScript no puede leer.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly session = signal<Session | null>(null);
  private refreshing?: Promise<boolean>;

  readonly user = computed(() => this.session()?.user ?? null);

  get token(): string | undefined {
    return this.session()?.accessToken;
  }

  async register(data: Registration): Promise<void> {
    this.session.set(await firstValueFrom(this.http.post<Session>('/api/auth/register', data)));
  }

  async login(data: Credentials): Promise<void> {
    this.session.set(await firstValueFrom(this.http.post<Session>('/api/auth/login', data)));
  }

  async logout(): Promise<void> {
    await firstValueFrom(this.http.post('/api/auth/logout', null));
    this.session.set(null);
  }

  /** Renueva la sesión. Si ya hay una renovación en curso, espera esa. */
  refresh(): Promise<boolean> {
    this.refreshing ??= this.oneTabAtATime(async () => {
      try {
        this.session.set(await firstValueFrom(this.http.post<Session>('/api/auth/refresh', null)));
        return true;
      } catch {
        this.session.set(null);
        return false;
      }
    }).finally(() => (this.refreshing = undefined));
    return this.refreshing;
  }

  /** Cada refresh token sirve una vez, así que dos pestañas no pueden renovar a la par. */
  private oneTabAtATime(task: () => Promise<boolean>): Promise<boolean> {
    return navigator.locks ? navigator.locks.request('posada-refresh', task) : task();
  }
}
