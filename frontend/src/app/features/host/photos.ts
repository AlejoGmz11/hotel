import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, input, output, signal } from '@angular/core';
import { HostApi } from './host-api';
import { Property, errorMessage } from './listing';

const MAX_BYTES = 5 * 1024 * 1024;

@Component({
  selector: 'app-photos',
  template: `
    <ul class="grid gap-4 sm:grid-cols-3 lg:grid-cols-4">
      @for (photo of property().photos; track photo.id; let first = $first; let index = $index) {
        <li>
          <img [src]="photo.url" [alt]="'Foto ' + (index + 1)" class="aspect-4/3 w-full rounded-xl object-cover" />
          <div class="mt-2 flex items-center justify-between gap-2">
            <span class="text-sm font-semibold">{{ first ? 'Portada' : '' }}</span>
            <button type="button" class="button-secondary" (click)="remove(photo.id)">Quitar</button>
          </div>
        </li>
      }
    </ul>

    <label for="photo-files" class="label mt-4">Agregar fotos (JPG, PNG o WebP, hasta 5 MB)</label>
    <input
      id="photo-files"
      type="file"
      multiple
      accept="image/jpeg,image/png,image/webp"
      class="block min-h-11 w-full text-sm"
      [disabled]="uploading()"
      (change)="upload($event)"
    />
    @if (uploading()) {
      <p class="mt-2 text-sm text-muted" role="status">Subiendo…</p>
    }
    @if (error()) {
      <p class="field-error" role="alert">{{ error() }}</p>
    }
  `,
})
export class Photos {
  private readonly api = inject(HostApi);

  readonly property = input.required<Property>();
  readonly changed = output<Property>();

  protected readonly uploading = signal(false);
  protected readonly error = signal('');

  protected async upload(event: Event): Promise<void> {
    const picker = event.target as HTMLInputElement;
    const files = Array.from(picker.files ?? []);
    this.error.set('');
    this.uploading.set(true);
    const id = this.property().id;
    // De a una, para respetar el orden elegido y frenar en el primer rechazo.
    for (const file of files) {
      if (file.size > MAX_BYTES) {
        this.error.set(`${file.name} supera los 5 MB`);
        break;
      }
      try {
        this.changed.emit(await this.api.addPhoto(id, file));
      } catch (error) {
        const notAnImage = error instanceof HttpErrorResponse && error.status === 400;
        this.error.set(
          notAnImage
            ? `${file.name} no es una imagen JPG, PNG o WebP`
            : errorMessage(error, `No pudimos subir ${file.name}`),
        );
        break;
      }
    }
    this.uploading.set(false);
    picker.value = '';
  }

  protected async remove(photoId: number): Promise<void> {
    this.error.set('');
    try {
      this.changed.emit(await this.api.removePhoto(this.property().id, photoId));
    } catch (error) {
      this.error.set(errorMessage(error, 'No pudimos quitar la foto.'));
    }
  }
}
