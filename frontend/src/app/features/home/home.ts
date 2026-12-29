import { httpResource } from '@angular/common/http';
import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { PROPERTIES, SearchResults } from '../search/catalog';
import { PropertyCard } from '../search/property-card';
import { SearchBar } from '../search/search-bar';

@Component({
  selector: 'app-home',
  imports: [PropertyCard, RouterLink, SearchBar],
  template: `
    <main class="mx-auto max-w-7xl px-4 py-6 sm:px-8 sm:py-10">
      <section class="rounded-3xl bg-primary-soft p-5 sm:p-12">
        <h1 class="font-display text-4xl font-bold sm:text-5xl">Tu próxima escapada empieza acá</h1>
        <p class="mt-3 mb-6 text-lg text-muted">Hoteles, cabañas y departamentos en toda la Argentina.</p>
        <app-search-bar />
      </section>

      <nav class="mt-6 flex gap-2 overflow-x-auto" aria-label="Categorías">
        @for (category of categories; track category.label) {
          <a routerLink="/buscar" [queryParams]="category.params" class="button-secondary shrink-0">
            {{ category.label }}
          </a>
        }
      </nav>

      <h2 class="mt-10 mb-4 font-display text-2xl font-bold">Recién publicados</h2>
      @if (latest.isLoading()) {
        <p class="text-muted">Cargando…</p>
      } @else if (latest.error()) {
        <p class="field-error" role="alert">No pudimos cargar los alojamientos.</p>
      } @else if (latest.hasValue()) {
        <ul class="grid gap-6 sm:grid-cols-2 lg:grid-cols-3">
          @for (card of latest.value().items; track card.id) {
            <li><app-property-card [card]="card" /></li>
          } @empty {
            <li class="text-muted">Todavía no hay alojamientos publicados.</li>
          }
        </ul>
      }
    </main>
  `,
})
export class Home {
  protected readonly categories = [
    { label: 'Todos', params: {} },
    { label: 'Cabañas', params: { type: 'CABIN' } },
    { label: 'Hoteles', params: { type: 'HOTEL' } },
    { label: 'Hosterías', params: { type: 'INN' } },
    { label: 'Departamentos', params: { type: 'APARTMENT' } },
    { label: 'Con pileta', params: { amenity: 'POOL' } },
  ];
  protected readonly latest = httpResource<SearchResults>(() => PROPERTIES);
}
