import { Component, computed, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { nightsBetween } from '../../core/dates';
import { AMENITIES, PROPERTY_TYPES } from '../host/listing';
import { Card, Trip } from './catalog';

@Component({
  selector: 'app-property-card',
  imports: [RouterLink],
  template: `
    <a [routerLink]="['/alojamientos', card().id]" [queryParams]="trip()" class="block">
      <img [src]="card().coverUrl" alt="" loading="lazy" class="aspect-4/3 w-full rounded-2xl bg-soft object-cover" />
      <span class="mt-3 block font-bold">{{ card().name }}</span>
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
})
export class PropertyCard {
  readonly card = input.required<Card>();
  readonly trip = input<Trip>({});

  protected readonly types = PROPERTY_TYPES;
  protected readonly services = computed(() =>
    this.card().amenities.slice(0, 3).map((amenity) => AMENITIES[amenity]).join(' · '),
  );
  protected readonly nights = computed(() => {
    const { checkIn, checkOut } = this.trip();
    return checkIn && checkOut ? nightsBetween(checkIn, checkOut) : 0;
  });
}
