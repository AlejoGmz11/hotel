import { Component, inject, input, output, signal } from '@angular/core';
import { FormField, FormRoot, form, max, maxLength, min, required } from '@angular/forms/signals';
import { HostApi } from './host-api';
import { Property, RoomType, RoomTypeData, errorMessage } from './listing';

const empty = (): RoomTypeData => ({ name: '', capacity: 2, pricePerNight: null, rooms: 1 });

@Component({
  selector: 'app-room-types',
  imports: [FormField, FormRoot],
  template: `
    <ul class="flex flex-col gap-3">
      @for (room of property().roomTypes; track room.id) {
        <li class="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-line p-4">
          <div>
            <p class="font-bold">{{ room.name }}</p>
            <p class="text-sm text-muted">
              US$ {{ room.pricePerNight }} por noche · hasta {{ room.capacity }} personas · {{ room.rooms }}
              {{ room.rooms === 1 ? 'habitación' : 'habitaciones' }}
            </p>
          </div>
          <div class="flex gap-2">
            <button type="button" class="button-secondary" (click)="edit(room)">Editar</button>
            <button type="button" class="button-secondary" (click)="remove(room.id)">
              {{ confirming() === room.id ? '¿Seguro?' : 'Quitar' }}
            </button>
          </div>
        </li>
      } @empty {
        <li class="text-muted">Todavía no hay habitaciones. Una cabaña entera cuenta como una.</li>
      }
    </ul>

    <form [formRoot]="form" class="mt-4 grid gap-4 rounded-xl bg-soft p-4 sm:grid-cols-4">
      <div class="sm:col-span-4">
        <label for="room-name" class="label">
          {{ editing() ? 'Editando' : 'Nueva habitación' }}: nombre
        </label>
        <input id="room-name" class="field bg-white" [formField]="form.name" />
        @if (form.name().touched() && form.name().errors()[0]; as problem) {
          <p class="field-error">{{ problem.message }}</p>
        }
      </div>
      <div>
        <label for="room-capacity" class="label">Personas</label>
        <input id="room-capacity" type="number" class="field bg-white" [formField]="form.capacity" />
        @if (form.capacity().touched() && form.capacity().errors()[0]; as problem) {
          <p class="field-error">{{ problem.message }}</p>
        }
      </div>
      <div>
        <label for="room-price" class="label">US$ por noche</label>
        <input id="room-price" type="number" class="field bg-white" [formField]="form.pricePerNight" />
        @if (form.pricePerNight().touched() && form.pricePerNight().errors()[0]; as problem) {
          <p class="field-error">{{ problem.message }}</p>
        }
      </div>
      <div>
        <label for="room-count" class="label">Cuántas iguales</label>
        <input id="room-count" type="number" class="field bg-white" [formField]="form.rooms" />
        @if (form.rooms().touched() && form.rooms().errors()[0]; as problem) {
          <p class="field-error">{{ problem.message }}</p>
        }
      </div>
      <div class="flex flex-wrap items-end gap-2">
        <button type="submit" class="button" [disabled]="form().submitting()">
          {{ editing() ? 'Guardar' : 'Agregar' }}
        </button>
        @if (editing()) {
          <button type="button" class="button-secondary bg-white" (click)="clear()">Cancelar</button>
        }
      </div>
    </form>
    @if (error()) {
      <p class="field-error" role="alert">{{ error() }}</p>
    }
  `,
})
export class RoomTypes {
  private readonly api = inject(HostApi);

  readonly property = input.required<Property>();
  readonly changed = output<Property>();

  protected readonly editing = signal<number | undefined>(undefined);
  protected readonly confirming = signal<number | undefined>(undefined);
  protected readonly error = signal('');

  private readonly model = signal(empty());
  protected readonly form = form(
    this.model,
    (path) => {
      required(path.name, { message: 'Poné un nombre' });
      maxLength(path.name, 80, { message: 'Hasta 80 caracteres' });
      required(path.capacity, { message: 'Indicá cuántas' });
      min(path.capacity, 1, { message: 'Al menos 1' });
      max(path.capacity, 20, { message: 'Hasta 20' });
      required(path.pricePerNight, { message: 'Indicá el precio' });
      min(path.pricePerNight, 1, { message: 'Al menos 1' });
      max(path.pricePerNight, 999999, { message: 'Precio demasiado alto' });
      required(path.rooms, { message: 'Indicá cuántas' });
      min(path.rooms, 1, { message: 'Al menos 1' });
      max(path.rooms, 100, { message: 'Hasta 100' });
    },
    { submission: { action: () => this.save() } },
  );

  protected edit({ id, name, capacity, pricePerNight, rooms }: RoomType): void {
    this.editing.set(id);
    this.model.set({ name, capacity, pricePerNight, rooms });
  }

  protected clear(): void {
    this.editing.set(undefined);
    this.model.set(empty());
    this.form().reset();
  }

  /** El primer toque pide confirmación; el segundo quita. */
  protected async remove(roomTypeId: number): Promise<void> {
    if (this.confirming() !== roomTypeId) {
      this.confirming.set(roomTypeId);
      return;
    }
    this.confirming.set(undefined);
    this.error.set('');
    try {
      this.changed.emit(await this.api.removeRoomType(this.property().id, roomTypeId));
      if (this.editing() === roomTypeId) {
        this.clear();
      }
    } catch (error) {
      this.error.set(errorMessage(error, 'No pudimos quitarla. Probá de nuevo.'));
    }
  }

  private async save(): Promise<void> {
    this.error.set('');
    try {
      this.changed.emit(
        await this.api.saveRoomType(this.property().id, this.model(), this.editing()),
      );
      this.clear();
    } catch (error) {
      this.error.set(errorMessage(error, 'No pudimos guardar la habitación.'));
    }
  }
}
