import { httpResource } from '@angular/common/http';
import { Component, inject, input, linkedSignal, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { HOST_PROPERTIES, HostApi } from './host-api';
import { Property, errorMessage } from './listing';
import { Photos } from './photos';
import { PropertyForm } from './property-form';
import { RoomTypes } from './room-types';

@Component({
  selector: 'app-property-editor',
  imports: [Photos, PropertyForm, RoomTypes, RouterLink],
  template: `
    <main class="mx-auto max-w-4xl px-4 py-10 sm:px-8">
      <a routerLink="/anfitrion" class="text-sm font-semibold text-primary">← Mis alojamientos</a>
      <h1 class="mt-2 font-display text-3xl font-bold">
        {{ id() ? (property()?.name ?? 'Alojamiento') : 'Nuevo alojamiento' }}
      </h1>

      @if (id() && loaded.isLoading()) {
        <p class="mt-6 text-muted">Cargando…</p>
      } @else if (id() && loaded.error()) {
        <p class="field-error mt-6" role="alert">No encontramos ese alojamiento.</p>
      } @else {
        <h2 class="mt-8 mb-4 font-display text-xl font-bold">Datos</h2>
        <app-property-form [property]="property()" (saved)="saved($event)" />

        @if (property(); as current) {
          <h2 class="mt-10 mb-4 font-display text-xl font-bold">Habitaciones</h2>
          <app-room-types [property]="current" (changed)="property.set($event)" />

          <h2 class="mt-10 mb-4 font-display text-xl font-bold">Fotos</h2>
          <app-photos [property]="current" (changed)="property.set($event)" />

          <section class="mt-10 rounded-2xl border border-line p-5">
            @if (current.published) {
              <p class="font-bold text-primary">Publicado</p>
              <p class="mt-1 text-sm text-muted">Tu alojamiento está visible.</p>
              <button type="button" class="button-secondary mt-4" (click)="publish(false)">
                Despublicar
              </button>
            } @else {
              <p class="font-bold">Borrador</p>
              <p class="mt-1 text-sm text-muted">
                {{ ready(current) ? 'Ya podés publicarlo.' : 'Para publicar hace falta al menos una habitación y una foto.' }}
              </p>
              <button type="button" class="button mt-4" [disabled]="!ready(current)" (click)="publish(true)">
                Publicar
              </button>
            }
            @if (error()) {
              <p class="field-error" role="alert">{{ error() }}</p>
            }
          </section>
        } @else {
          <p class="mt-8 text-sm text-muted">
            Después de crearlo vas a poder sumar habitaciones y fotos.
          </p>
        }
      }
    </main>
  `,
})
export class PropertyEditor {
  private readonly api = inject(HostApi);
  private readonly router = inject(Router);

  /** Viene de la ruta; en un alojamiento nuevo no está. */
  readonly id = input<string>();

  protected readonly loaded = httpResource<Property>(() =>
    this.id() ? `${HOST_PROPERTIES}/${this.id()}` : undefined,
  );
  /** Arranca con lo cargado y se reemplaza con la respuesta de cada cambio. */
  protected readonly property = linkedSignal(() =>
    this.loaded.hasValue() ? this.loaded.value() : undefined,
  );
  protected readonly error = signal('');

  protected ready(property: Property): boolean {
    return property.roomTypes.length > 0 && property.photos.length > 0;
  }

  protected saved(property: Property): void {
    this.property.set(property);
    if (!this.id()) {
      void this.router.navigate(['/anfitrion/alojamientos', property.id]);
    }
  }

  protected async publish(published: boolean): Promise<void> {
    this.error.set('');
    try {
      this.property.set(await this.api.setPublished(this.property()!.id, published));
    } catch (error) {
      this.error.set(errorMessage(error, 'No pudimos cambiar la publicación.'));
    }
  }
}
