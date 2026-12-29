import { Component, OnInit, computed, inject, input, output, signal } from '@angular/core';
import { FormField, FormRoot, form, maxLength, required } from '@angular/forms/signals';
import { MapPoint, MapView } from '../map/map';
import { HostApi } from './host-api';
import {
  AMENITIES,
  Amenity,
  PROPERTY_TYPES,
  Property,
  PropertyType,
  errorMessage,
} from './listing';

type Place = Pick<Property, 'latitude' | 'longitude'>;

@Component({
  selector: 'app-property-form',
  imports: [FormField, FormRoot, MapView],
  template: `
    <form [formRoot]="form" class="grid gap-4 sm:grid-cols-2">
      <div>
        <label for="name" class="label">Nombre</label>
        <input id="name" class="field" [formField]="form.name" />
        @if (form.name().touched() && form.name().errors()[0]; as problem) {
          <p class="field-error">{{ problem.message }}</p>
        }
      </div>
      <div>
        <label for="type" class="label">Tipo</label>
        <select id="type" class="field" [formField]="form.type">
          @for (type of types; track type[0]) {
            <option [value]="type[0]">{{ type[1] }}</option>
          }
        </select>
      </div>
      <div class="sm:col-span-2">
        <label for="description" class="label">Descripción</label>
        <textarea id="description" rows="4" class="field h-auto py-3" [formField]="form.description"></textarea>
        @if (form.description().touched() && form.description().errors()[0]; as problem) {
          <p class="field-error">{{ problem.message }}</p>
        }
      </div>
      <div>
        <label for="city" class="label">Ciudad</label>
        <input id="city" class="field" [formField]="form.city" />
        @if (form.city().touched() && form.city().errors()[0]; as problem) {
          <p class="field-error">{{ problem.message }}</p>
        }
      </div>
      <div>
        <label for="province" class="label">Provincia</label>
        <input id="province" class="field" [formField]="form.province" />
        @if (form.province().touched() && form.province().errors()[0]; as problem) {
          <p class="field-error">{{ problem.message }}</p>
        }
      </div>
      <div class="sm:col-span-2">
        <label for="address" class="label">Dirección</label>
        <input id="address" class="field" [formField]="form.address" />
        @if (form.address().touched() && form.address().errors()[0]; as problem) {
          <p class="field-error">{{ problem.message }}</p>
        }
      </div>
      <fieldset class="sm:col-span-2">
        <legend class="label">Servicios</legend>
        <div class="flex flex-wrap gap-x-6">
          @for (amenity of amenityList; track amenity[0]) {
            <label class="flex min-h-11 items-center gap-2 text-sm">
              <input
                type="checkbox"
                class="size-5 accent-primary"
                [checked]="amenities().has(amenity[0])"
                (change)="toggle(amenity[0])"
              />
              {{ amenity[1] }}
            </label>
          }
        </div>
      </fieldset>
      <fieldset class="sm:col-span-2">
        <legend class="label">Ubicación en el mapa (opcional)</legend>
        <p class="mb-3 text-sm text-muted">
          Tocá el mapa o escribí las coordenadas. En público se muestra solo la zona aproximada.
        </p>
        @defer (on viewport) {
          <app-map class="h-72" label="Mapa para elegir la ubicación" [points]="point()" [editable]="true"
            (placed)="place.set($event)" />
        } @placeholder {
          <div class="h-72 rounded-2xl bg-soft"></div>
        }
        <div class="mt-3 flex flex-wrap items-end gap-3">
          <div class="w-36">
            <label for="latitude" class="label">Latitud</label>
            <input id="latitude" type="number" step="any" min="-90" max="90" class="field"
              [value]="place().latitude ?? ''" (input)="setPlace('latitude', $event)" />
          </div>
          <div class="w-36">
            <label for="longitude" class="label">Longitud</label>
            <input id="longitude" type="number" step="any" min="-180" max="180" class="field"
              [value]="place().longitude ?? ''" (input)="setPlace('longitude', $event)" />
          </div>
          @if (point().length) {
            <button type="button" class="button-secondary min-h-12" (click)="place.set(nowhere)">Quitar ubicación</button>
          }
        </div>
        @if (placeProblem(); as problem) {
          <p class="field-error">{{ problem }}</p>
        }
      </fieldset>
      <div class="flex flex-wrap items-center gap-3 sm:col-span-2">
        <button type="submit" class="button" [disabled]="form().submitting()">
          {{ property() ? 'Guardar cambios' : 'Crear alojamiento' }}
        </button>
        <p class="text-sm" role="status">{{ message() }}</p>
      </div>
    </form>
  `,
})
export class PropertyForm implements OnInit {
  private readonly api = inject(HostApi);

  readonly property = input<Property>();
  readonly saved = output<Property>();

  protected readonly types = Object.entries(PROPERTY_TYPES) as [PropertyType, string][];
  protected readonly amenityList = Object.entries(AMENITIES) as [Amenity, string][];
  protected readonly amenities = signal(new Set<Amenity>());
  protected readonly message = signal('');
  protected readonly nowhere: Place = { latitude: null, longitude: null };
  protected readonly place = signal<Place>(this.nowhere);
  protected readonly placeProblem = computed(() => {
    const { latitude, longitude } = this.place();
    if ((latitude === null) !== (longitude === null)) {
      return 'Completá latitud y longitud, o dejá las dos vacías';
    }
    return Math.abs(latitude ?? 0) > 90 || Math.abs(longitude ?? 0) > 180 ? 'Esas coordenadas no existen' : '';
  });
  protected readonly point = computed<MapPoint[]>(() => {
    const { latitude, longitude } = this.place();
    return latitude === null || longitude === null || this.placeProblem()
      ? []
      : [{ id: 0, name: 'Ubicación elegida', latitude, longitude }];
  });

  private readonly model = signal({
    name: '',
    type: 'HOTEL' as PropertyType,
    description: '',
    city: '',
    province: '',
    address: '',
  });
  protected readonly form = form(
    this.model,
    (path) => {
      required(path.name, { message: 'Poné un nombre' });
      maxLength(path.name, 120, { message: 'Hasta 120 caracteres' });
      required(path.description, { message: 'Contá cómo es el lugar' });
      maxLength(path.description, 2000, { message: 'Hasta 2000 caracteres' });
      required(path.city, { message: 'Indicá la ciudad' });
      maxLength(path.city, 80, { message: 'Hasta 80 caracteres' });
      required(path.province, { message: 'Indicá la provincia' });
      maxLength(path.province, 80, { message: 'Hasta 80 caracteres' });
      required(path.address, { message: 'Indicá la dirección' });
      maxLength(path.address, 160, { message: 'Hasta 160 caracteres' });
    },
    { submission: { action: () => this.save() } },
  );

  /** Se copia una sola vez: subir una foto no debe pisar lo que se está escribiendo. */
  ngOnInit(): void {
    const property = this.property();
    if (property) {
      const { name, type, description, city, province, address } = property;
      this.model.set({ name, type, description, city, province, address });
      this.amenities.set(new Set(property.amenities));
      this.place.set({ latitude: property.latitude, longitude: property.longitude });
    }
  }

  protected setPlace(field: keyof Place, event: Event): void {
    const { value } = event.target as HTMLInputElement;
    this.place.update((place) => ({ ...place, [field]: value === '' ? null : Number(value) }));
  }

  protected toggle(amenity: Amenity): void {
    this.amenities.update((current) => {
      const next = new Set(current);
      if (!next.delete(amenity)) {
        next.add(amenity);
      }
      return next;
    });
  }

  private async save(): Promise<void> {
    if (this.placeProblem()) {
      this.message.set('Revisá la ubicación');
      return;
    }
    this.message.set('');
    const data = { ...this.model(), amenities: [...this.amenities()], ...this.place() };
    const id = this.property()?.id;
    try {
      this.saved.emit(id ? await this.api.update(id, data) : await this.api.create(data));
      this.message.set('Guardado');
    } catch (error) {
      this.message.set(errorMessage(error, 'No pudimos guardar. Probá de nuevo.'));
    }
  }
}
