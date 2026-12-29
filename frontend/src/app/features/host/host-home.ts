import { httpResource } from '@angular/common/http';
import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { HOST_PROPERTIES } from './host-api';
import { PROPERTY_TYPES, Property } from './listing';

@Component({
  selector: 'app-host-home',
  imports: [RouterLink],
  template: `
    <main class="mx-auto max-w-7xl px-4 py-10 sm:px-8">
      <div class="flex flex-wrap items-center justify-between gap-3">
        <h1 class="font-display text-3xl font-bold">Mis alojamientos</h1>
        <div class="flex flex-wrap gap-3">
          <a routerLink="/anfitrion/reservas" class="button-secondary min-h-12">Reservas recibidas</a>
          <a routerLink="/anfitrion/nuevo" class="button">Nuevo alojamiento</a>
        </div>
      </div>

      @if (properties.isLoading()) {
        <p class="mt-6 text-muted">Cargando…</p>
      } @else if (properties.error()) {
        <p class="field-error mt-6" role="alert">No pudimos cargar tus alojamientos.</p>
      } @else if (properties.hasValue()) {
        <ul class="mt-6 grid gap-6 sm:grid-cols-2 lg:grid-cols-3">
          @for (property of properties.value(); track property.id) {
            <li>
              <a [routerLink]="['/anfitrion/alojamientos', property.id]" class="block">
                @if (property.photos[0]; as cover) {
                  <img [src]="cover.url" alt="" class="aspect-4/3 w-full rounded-2xl object-cover" />
                } @else {
                  <div class="flex aspect-4/3 items-center justify-center rounded-2xl bg-soft text-muted">
                    Sin fotos
                  </div>
                }
                <span
                  class="mt-3 inline-block rounded-full px-3 py-1 text-xs font-bold"
                  [class]="property.published ? 'bg-primary-soft' : 'bg-accent/25'"
                >
                  {{ property.published ? 'Publicado' : 'Borrador' }}
                </span>
                <span class="mt-1 block font-bold">{{ property.name }}</span>
                <span class="block text-sm text-muted">
                  {{ types[property.type] }} · {{ property.city }}, {{ property.province }}
                </span>
              </a>
            </li>
          } @empty {
            <li class="text-muted">Todavía no cargaste ningún alojamiento.</li>
          }
        </ul>
      }
    </main>
  `,
})
export class HostHome {
  protected readonly types = PROPERTY_TYPES;
  protected readonly properties = httpResource<Property[]>(() => HOST_PROPERTIES);
}
