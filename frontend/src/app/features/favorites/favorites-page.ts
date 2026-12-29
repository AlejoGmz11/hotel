import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Favorites } from '../../core/favorites';
import { PropertyCard } from '../search/property-card';

@Component({
  selector: 'app-favorites-page',
  imports: [PropertyCard, RouterLink],
  template: `
    <main class="mx-auto max-w-7xl px-4 py-6 sm:px-8">
      <h1 class="font-display text-3xl font-bold">Favoritos</h1>
      @if (list.hasValue()) {
        <ul class="mt-6 grid gap-6 sm:grid-cols-2 lg:grid-cols-3">
          @for (card of list.value(); track card.id) {
            <li><app-property-card [card]="card" /></li>
          } @empty {
            <li class="text-muted">
              Todavía no guardaste nada. <a routerLink="/buscar" class="font-semibold text-primary">Buscá alojamiento</a>
            </li>
          }
        </ul>
      } @else if (list.error()) {
        <p class="field-error mt-6" role="alert">No pudimos cargar tus favoritos.</p>
      } @else {
        <p class="mt-6 text-muted">Cargando…</p>
      }
    </main>
  `,
})
export class FavoritesPage {
  protected readonly list = inject(Favorites).list;
}
