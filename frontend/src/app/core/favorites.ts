import { HttpClient, httpResource } from '@angular/common/http';
import { Injectable, computed, inject } from '@angular/core';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Card } from '../features/search/catalog';
import { AuthService } from './auth/auth.service';

export const FAVORITES = '/api/favorites';

/** Lo que guardó el usuario. Sin sesión no se pide nada. */
@Injectable({ providedIn: 'root' })
export class Favorites {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  readonly list = httpResource<Card[]>(() => (this.auth.user() ? FAVORITES : undefined));
  private readonly ids = computed(
    () => new Set(this.list.hasValue() ? this.list.value().map((card) => card.id) : []),
  );

  has(id: number): boolean {
    return this.ids().has(id);
  }

  async toggle(id: number): Promise<void> {
    if (!this.auth.user()) {
      await this.router.navigate(['/ingresar'], { queryParams: { volver: this.router.url } });
      return;
    }
    const url = `${FAVORITES}/${id}`;
    await firstValueFrom(this.has(id) ? this.http.delete(url) : this.http.put(url, null));
    this.list.reload();
  }
}
