import { httpResource } from '@angular/common/http';
import { Component, computed, inject, input, linkedSignal, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AMENITIES, Amenity, PROPERTY_TYPES } from '../host/listing';
import { PROPERTIES, SearchResults, detailOf } from './catalog';
import { MapPoint, MapView } from '../map/map';
import { PropertyCard } from './property-card';
import { SearchBar } from './search-bar';

@Component({
  selector: 'app-results',
  imports: [MapView, PropertyCard, RouterLink, SearchBar],
  template: `
    <main class="mx-auto max-w-7xl px-4 py-6 sm:px-8">
      <app-search-bar [criteria]="{ city: city(), checkIn: checkIn(), checkOut: checkOut(), guests: guests() }" />

      <div class="mt-6 gap-8 lg:grid lg:grid-cols-[16rem_1fr]">
        <aside>
          <button type="button" class="button-secondary lg:hidden" [attr.aria-expanded]="showFilters()"
            (click)="showFilters.set(!showFilters())">
            Filtros
          </button>
          <form class="mt-4 flex-col gap-4 lg:mt-0 lg:flex" [class.hidden]="!showFilters()"
            [class.flex]="showFilters()" (submit)="apply($event)">
            <div>
              <label for="filter-type" class="label">Tipo de alojamiento</label>
              <select id="filter-type" class="field" (change)="typeFilter.set(value($event))">
                <option value="" [selected]="!typeFilter()">Todos</option>
                @for (option of types; track option[0]) {
                  <option [value]="option[0]" [selected]="typeFilter() === option[0]">{{ option[1] }}</option>
                }
              </select>
            </div>
            <fieldset>
              <legend class="label">Precio por noche (US$)</legend>
              <div class="flex gap-2">
                <input type="number" min="0" class="field" placeholder="Mínimo" aria-label="Precio mínimo"
                  [value]="minFilter()" (input)="minFilter.set(value($event))" />
                <input type="number" min="0" class="field" placeholder="Máximo" aria-label="Precio máximo"
                  [value]="maxFilter()" (input)="maxFilter.set(value($event))" />
              </div>
            </fieldset>
            <fieldset>
              <legend class="label">Servicios</legend>
              @for (option of amenityOptions; track option[0]) {
                <label class="flex min-h-11 items-center gap-2 text-sm">
                  <input type="checkbox" class="size-5 accent-primary" [checked]="amenityFilter().has(option[0])"
                    (change)="toggle(option[0])" />
                  {{ option[1] }}
                </label>
              }
            </fieldset>
            <button type="submit" class="button">Aplicar filtros</button>
          </form>
        </aside>

        <section class="mt-6 lg:mt-0" aria-live="polite">
          @if (results.isLoading()) {
            <p class="text-muted">Buscando…</p>
          } @else if (results.error()) {
            <p class="field-error" role="alert">{{ problem() }}</p>
          } @else if (results.hasValue()) {
            <div class="flex flex-wrap items-center justify-between gap-3">
              <h1 class="font-display text-2xl font-bold">{{ heading(results.value().totalItems) }}</h1>
              @if (points().length) {
                <button type="button" class="button-secondary" (click)="showMap.set(!showMap())">
                  {{ showMap() ? 'Ver lista' : 'Ver mapa' }}
                </button>
              }
            </div>
            @if (showMap() && points().length) {
              @defer {
                <app-map class="mt-4 h-[60vh] min-h-80" label="Mapa de alojamientos" [points]="points()"
                  (picked)="pickedId.set($event)" />
              } @placeholder {
                <div class="mt-4 h-[60vh] min-h-80 rounded-2xl bg-soft"></div>
              }
              <p class="mt-2 text-sm text-muted">{{ mapNote() }}</p>
              @if (picked(); as card) {
                <app-property-card class="mt-4 max-w-sm" [card]="card" [trip]="trip()" />
              }
            } @else {
            <ul class="mt-4 grid gap-6 sm:grid-cols-2 xl:grid-cols-3">
              @for (card of results.value().items; track card.id) {
                <li><app-property-card [card]="card" [trip]="trip()" /></li>
              } @empty {
                <li class="text-muted">No encontramos nada con esos filtros. Probá con menos.</li>
              }
            </ul>
            }
            @if (results.value().totalPages > 1) {
              <nav class="mt-8 flex items-center justify-center gap-4" aria-label="Páginas">
                @if (results.value().page > 0) {
                  <a class="button-secondary" routerLink="." queryParamsHandling="merge"
                    [queryParams]="{ page: results.value().page - 1 }">Anterior</a>
                }
                <span class="text-sm">Página {{ results.value().page + 1 }} de {{ results.value().totalPages }}</span>
                @if (results.value().page + 1 < results.value().totalPages) {
                  <a class="button-secondary" routerLink="." queryParamsHandling="merge"
                    [queryParams]="{ page: results.value().page + 1 }">Siguiente</a>
                }
              </nav>
            }
          }
        </section>
      </div>
    </main>
  `,
})
export class Results {
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  readonly city = input<string>();
  readonly checkIn = input<string>();
  readonly checkOut = input<string>();
  readonly guests = input<string>();
  readonly type = input<string>();
  readonly minPrice = input<string>();
  readonly maxPrice = input<string>();
  /** Uno solo llega como texto y varios como lista. */
  readonly amenity = input<string | string[]>();
  readonly page = input<string>();

  protected readonly types = Object.entries(PROPERTY_TYPES);
  protected readonly amenityOptions = Object.entries(AMENITIES) as [Amenity, string][];
  protected readonly showFilters = signal(false);

  protected readonly typeFilter = linkedSignal(() => this.type() ?? '');
  protected readonly minFilter = linkedSignal(() => this.minPrice() ?? '');
  protected readonly maxFilter = linkedSignal(() => this.maxPrice() ?? '');
  protected readonly amenityFilter = linkedSignal(() => new Set(this.selectedAmenities() as Amenity[]));

  private readonly selectedAmenities = computed(() => [this.amenity() ?? []].flat());

  protected readonly trip = computed(() => clean({
    checkIn: this.checkIn(),
    checkOut: this.checkOut(),
    guests: this.guests(),
  }));

  protected readonly results = httpResource<SearchResults>(() => ({
    url: PROPERTIES,
    params: clean({
      ...this.trip(),
      city: this.city(),
      type: this.type(),
      minPrice: this.minPrice(),
      maxPrice: this.maxPrice(),
      amenity: this.selectedAmenities().length ? this.selectedAmenities() : undefined,
      page: this.page(),
    }),
  }));

  protected readonly showMap = signal(false);
  protected readonly points = computed<MapPoint[]>(() =>
    (this.results.hasValue() ? this.results.value().items : []).flatMap(({ id, name, location, fromPrice }) =>
      location ? [{ id, name, ...location, label: `US$ ${fromPrice}` }] : [],
    ),
  );
  protected readonly pickedId = signal<number | undefined>(undefined);
  /** Al cambiar de página o de filtros, lo elegido puede ya no estar. */
  protected readonly picked = computed(() =>
    this.results.hasValue() ? this.results.value().items.find((card) => card.id === this.pickedId()) : undefined,
  );
  protected readonly mapNote = computed(() => {
    const missing = this.results.value()!.items.length - this.points().length;
    const note = 'Tocá un precio para ver el alojamiento. Las ubicaciones son aproximadas.';
    return missing ? `${note} Sin ubicación en esta página: ${missing}.` : note;
  });

  protected readonly problem = computed(() =>
    detailOf(this.results.error(), 'No pudimos buscar. Probá de nuevo.'),
  );

  protected heading(total: number): string {
    const count = `${total} ${total === 1 ? 'alojamiento' : 'alojamientos'}`;
    return this.city() ? `${count} en ${this.city()}` : count;
  }

  protected value(event: Event): string {
    return (event.target as HTMLInputElement | HTMLSelectElement).value;
  }

  protected toggle(amenity: Amenity): void {
    this.amenityFilter.update((current) => {
      const next = new Set(current);
      if (!next.delete(amenity)) {
        next.add(amenity);
      }
      return next;
    });
  }

  protected apply(event: Event): void {
    event.preventDefault();
    this.showFilters.set(false);
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: {
        type: this.typeFilter() || null,
        minPrice: this.minFilter() || null,
        maxPrice: this.maxFilter() || null,
        amenity: this.amenityFilter().size ? [...this.amenityFilter()] : null,
        page: null,
      },
      queryParamsHandling: 'merge',
    });
  }
}

/** Quita lo que no se eligió, para no mandar parámetros vacíos. */
function clean<T extends object>(values: T): { [K in keyof T]?: Exclude<T[K], undefined> } {
  return Object.fromEntries(Object.entries(values).filter(([, value]) => value)) as never;
}
