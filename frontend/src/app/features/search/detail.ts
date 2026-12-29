import { httpResource } from '@angular/common/http';
import { Component, computed, inject, input, linkedSignal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { datesProblem, formatDay, today } from '../../core/dates';
import { AMENITIES, PROPERTY_TYPES } from '../host/listing';
import { FavoriteButton } from '../favorites/favorite-button';
import { MapPoint, MapView } from '../map/map';
import { PROPERTIES, PropertyDetail, RoomOption, detailOf, formatRating } from './catalog';

@Component({
  selector: 'app-detail',
  imports: [FavoriteButton, MapView, RouterLink],
  template: `
    <main class="mx-auto max-w-6xl px-4 py-6 sm:px-8">
      @if (property(); as place) {
        <a routerLink="/buscar" [queryParams]="{ city: place.city }" class="text-sm font-semibold text-primary">
          ← Más en {{ place.city }}
        </a>
        <div class="mt-2 flex items-start justify-between gap-3">
          <h1 class="font-display text-3xl font-bold">{{ place.name }}</h1>
          <app-favorite-button [id]="place.id" [name]="place.name" />
        </div>
        <p class="text-muted">
          {{ types[place.type] }} · {{ place.city }}, {{ place.province }}
          @if (place.rating.average; as average) {
            · <span aria-hidden="true">★</span><span class="sr-only">Calificación</span> {{ rating(average) }}
            ({{ reviewCount(place.rating.count) }})
          }
        </p>

        <ul class="mt-4 flex snap-x gap-3 overflow-x-auto">
          @for (photo of place.photos; track photo; let index = $index) {
            <li class="w-[85%] shrink-0 snap-start sm:w-[48%]">
              <img [src]="photo" [alt]="'Foto ' + (index + 1) + ' de ' + place.name"
                class="aspect-4/3 w-full rounded-2xl bg-soft object-cover" />
            </li>
          }
        </ul>

        <div class="mt-8 gap-10 lg:grid lg:grid-cols-[1fr_22rem]">
          <div>
            <p class="whitespace-pre-line">{{ place.description }}</p>

            <h2 class="mt-8 mb-3 font-display text-xl font-bold">Elegí tu habitación</h2>
            <ul class="flex flex-col gap-3">
              @for (room of place.rooms; track room.id) {
                <li>
                  <label class="flex cursor-pointer items-center gap-3 rounded-xl border border-line p-4 has-checked:border-primary has-checked:bg-primary-soft">
                    <input type="radio" name="room" class="size-5 accent-primary" [value]="room.id"
                      [checked]="selected()?.id === room.id" [disabled]="!!unavailable(room)"
                      (change)="chosen.set(room.id)" />
                    <span class="flex-1">
                      <span class="block font-bold">{{ room.name }}</span>
                      <span class="block text-sm text-muted">
                        Hasta {{ room.capacity }} huéspedes
                        @if (unavailable(room); as reason) {
                          · {{ reason }}
                        } @else if (room.available !== null) {
                          · {{ room.available === 1 ? 'queda 1' : 'quedan ' + room.available }}
                        }
                      </span>
                    </span>
                    <span class="text-right"><strong>US$ {{ room.pricePerNight }}</strong><br /><span class="text-sm text-muted">por noche</span></span>
                  </label>
                </li>
              }
            </ul>

            @if (place.amenities.length) {
              <h2 class="mt-8 mb-3 font-display text-xl font-bold">Servicios</h2>
              <ul class="grid grid-cols-2 gap-2">
                @for (amenity of place.amenities; track amenity) {
                  <li>{{ amenities[amenity] }}</li>
                }
              </ul>
            }

            @if (point().length) {
              <h2 class="mt-8 mb-3 font-display text-xl font-bold">Dónde queda</h2>
              @defer (on viewport) {
                <app-map class="h-72" [label]="'Zona de ' + place.name" [points]="point()" [approximate]="true" />
              } @placeholder {
                <div class="h-72 rounded-2xl bg-soft"></div>
              }
              <p class="mt-2 text-sm text-muted">La zona es aproximada. La dirección exacta la ves al reservar.</p>
            }

            <h2 class="mt-8 mb-3 font-display text-xl font-bold">Reseñas</h2>
            <ul class="flex flex-col gap-4">
              @for (review of place.reviews; track $index) {
                <li class="rounded-xl border border-line p-4">
                  <p class="font-bold">
                    {{ review.author }} · <span aria-hidden="true">★</span><span class="sr-only">Puntaje</span> {{ review.rating }}
                  </p>
                  <p class="text-sm text-muted">{{ day(review.date) }}</p>
                  <p class="mt-2 whitespace-pre-line break-words">{{ review.comment }}</p>
                </li>
              } @empty {
                <li class="text-muted">Todavía no tiene reseñas.</li>
              }
            </ul>
            @if (place.rating.count > place.reviews.length) {
              <p class="mt-3 text-sm text-muted">Se muestran las {{ place.reviews.length }} más recientes.</p>
            }
          </div>

          <aside class="mt-8 self-start rounded-2xl border border-line p-5 lg:sticky lg:top-6 lg:mt-0">
            <div class="grid grid-cols-2 gap-3">
              <div>
                <label for="checkIn" class="label">Llegada</label>
                <input id="checkIn" type="date" class="field" [min]="min" [value]="from()"
                  (change)="setDates(value($event), to())" />
              </div>
              <div>
                <label for="checkOut" class="label">Salida</label>
                <input id="checkOut" type="date" class="field" [min]="min" [value]="to()"
                  (change)="setDates(from(), value($event))" />
              </div>
              <div class="col-span-2">
                <label for="guests" class="label">Huéspedes</label>
                <select id="guests" class="field" (change)="setGuests(value($event))">
                  @for (n of guestOptions; track n) {
                    <option [value]="n" [selected]="n === people()">{{ n }}</option>
                  }
                </select>
              </div>
            </div>
            @if (dateProblem(); as message) {
              <p class="field-error" role="alert">{{ message }}</p>
            }

            @if (selected()?.quote; as quote) {
              <dl class="mt-4 flex flex-col gap-2">
                <div class="flex justify-between">
                  <dt>US$ {{ quote.pricePerNight }} × {{ quote.nights }} {{ quote.nights === 1 ? 'noche' : 'noches' }}</dt>
                  <dd>US$ {{ quote.subtotal }}</dd>
                </div>
                <div class="flex justify-between">
                  <dt>Cargo por servicio</dt>
                  <dd>US$ {{ quote.serviceFee }}</dd>
                </div>
                <div class="flex justify-between border-t border-line pt-2 text-lg font-bold">
                  <dt>Total</dt>
                  <dd>US$ {{ quote.total }}</dd>
                </div>
              </dl>
              @if (reservation(); as params) {
                <a class="button mt-4" [routerLink]="['/alojamientos', place.id, 'reservar']" [queryParams]="params">
                  Reservar
                </a>
                <p class="mt-2 text-center text-sm text-muted">Todavía no se te cobra nada</p>
              }
            } @else {
              <p class="mt-4 text-sm text-muted">
                {{ datesChosen() ? 'No hay habitaciones para esas fechas y personas.' : 'Elegí las fechas para ver el total.' }}
              </p>
            }
          </aside>
        </div>
      } @else if (loaded.error()) {
        <p class="field-error" role="alert">{{ problem() }}</p>
        <a routerLink="/buscar" class="mt-3 inline-block font-semibold text-primary">Volver a buscar</a>
      } @else {
        <p class="text-muted">Cargando…</p>
      }
    </main>
  `,
})
export class Detail {
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  readonly id = input.required<string>();
  readonly checkIn = input<string>();
  readonly checkOut = input<string>();
  readonly guests = input<string>();

  protected readonly rating = formatRating;
  protected readonly day = formatDay;
  protected readonly types = PROPERTY_TYPES;
  protected readonly amenities = AMENITIES;
  protected readonly min = today();
  protected readonly guestOptions = ['1', '2', '3', '4', '5', '6', '7', '8', '9', '10'];

  protected readonly from = linkedSignal(() => this.checkIn() ?? '');
  protected readonly to = linkedSignal(() => this.checkOut() ?? '');
  protected readonly people = computed(() => this.guests() ?? '2');
  protected readonly datesChosen = computed(() => !!this.checkIn() && !!this.checkOut());
  protected readonly dateProblem = computed(() =>
    // Con una sola fecha elegida todavía no hay nada que reprochar.
    this.from() && this.to() ? datesProblem(this.from(), this.to()) : null,
  );

  protected readonly loaded = httpResource<PropertyDetail>(() => ({
    url: `${PROPERTIES}/${this.id()}`,
    params: (this.datesChosen()
      ? { checkIn: this.checkIn()!, checkOut: this.checkOut()! }
      : {}) as Record<string, string>,
  }));
  /** Al cambiar las fechas se sigue viendo lo anterior hasta que llega lo nuevo. */
  protected readonly property = linkedSignal<PropertyDetail | undefined, PropertyDetail | undefined>({
    source: () => (this.loaded.hasValue() ? this.loaded.value() : undefined),
    computation: (value, previous) => value ?? (this.loaded.error() ? undefined : previous?.value),
  });
  protected readonly point = computed<MapPoint[]>(() => {
    const place = this.property();
    return place?.location ? [{ id: place.id, name: place.name, ...place.location }] : [];
  });
  protected readonly problem = computed(() =>
    detailOf(this.loaded.error(), 'No encontramos ese alojamiento.'),
  );

  protected readonly chosen = linkedSignal<string, number | undefined>({
    source: this.id,
    computation: () => undefined,
  });
  /** La elegida si sirve; si no, la primera que sirva. */
  protected readonly selected = computed(() => {
    const usable = this.property()?.rooms.filter((room) => !this.unavailable(room)) ?? [];
    return usable.find((room) => room.id === this.chosen()) ?? usable[0];
  });

  /** Solo se ofrece reservar si lo que se ve en los campos es lo que se cotizó. */
  protected readonly reservation = computed(() => {
    const room = this.selected();
    const inSync = this.from() === this.checkIn() && this.to() === this.checkOut();
    return room?.quote && inSync
      ? { roomType: room.id, checkIn: this.checkIn(), checkOut: this.checkOut(), guests: this.people() }
      : null;
  });

  protected reviewCount(count: number): string {
    return count === 1 ? '1 reseña' : `${count} reseñas`;
  }

  protected unavailable(room: RoomOption): string | null {
    if (room.capacity < Number(this.people())) {
      return 'no alcanza para ' + this.people();
    }
    return room.available === 0 ? 'sin lugar en esas fechas' : null;
  }

  protected value(event: Event): string {
    return (event.target as HTMLInputElement | HTMLSelectElement).value;
  }

  protected setDates(checkIn: string, checkOut: string): void {
    this.from.set(checkIn);
    this.to.set(checkOut);
    if (!datesProblem(checkIn, checkOut)) {
      this.update({ checkIn: checkIn || null, checkOut: checkOut || null });
    }
  }

  protected setGuests(guests: string): void {
    this.update({ guests });
  }

  private update(queryParams: Record<string, string | null>): void {
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams,
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  }
}
