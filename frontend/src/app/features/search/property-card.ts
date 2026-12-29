import { Component, computed, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { nightsBetween } from '../../core/dates';
import { AMENITIES, PROPERTY_TYPES } from '../host/listing';
import { FavoriteButton } from '../favorites/favorite-button';
import { Card, Trip, formatRating } from './catalog';

@Component({
  selector: 'app-property-card',
  imports: [FavoriteButton, RouterLink],
  template: `
    <app-favorite-button class="absolute top-3 right-3 z-10" [id]="card().id" [name]="card().name" />
    <a [routerLink]="['/alojamientos', card().id]" [queryParams]="trip()" class="block">
      <img [src]="card().coverUrl" alt="" loading="lazy" class="aspect-4/3 w-full rounded-2xl bg-soft object-cover" />
      <span class="mt-3 flex justify-between gap-3">
        <span class="font-bold">{{ card().name }}</span>
        @if (card().rating.average; as average) {
          <span class="shrink-0 text-sm"><span aria-hidden="true">★</span><span class="sr-only">Calificación</span> {{ rating(average) }}</span>
        }
      </span>
      <span class="block text-sm text-muted">
        {{ types[card().type] }} · {{ card().city }}, {{ card().province }}
      </span>
      <span class="block truncate text-sm text-muted">{{ services() }}</span>
      <span class="mt-1 block"><strong>US$ {{ card().fromPrice }}</strong> / noche</span>
      @if (nights()) {
        <span class="block text-sm text-muted">
          US$ {{ card().fromPrice * nights() }} por {{ nights() }} {{ nights() === 1 ? 'noche' : 'noches' }}
        </span>
      }
    </a>
  `,
  host: { class: 'relative block' },
})
export class PropertyCard {
  readonly card = input.required<Card>();
  readonly trip = input<Trip>({});

  protected readonly rating = formatRating;
  protected readonly types = PROPERTY_TYPES;
  protected readonly services = computed(() =>
    this.card().amenities.slice(0, 3).map((amenity) => AMENITIES[amenity]).join(' · '),
  );
  protected readonly nights = computed(() => {
    const { checkIn, checkOut } = this.trip();
    return checkIn && checkOut ? nightsBetween(checkIn, checkOut) : 0;
  });
}
