import { Component, inject, input, signal } from '@angular/core';
import { Favorites } from '../../core/favorites';

@Component({
  selector: 'app-favorite-button',
  template: `
    <button type="button"
      class="flex size-11 cursor-pointer items-center justify-center rounded-full border border-line bg-white hover:bg-soft disabled:opacity-60"
      [attr.aria-label]="(favorites.has(id()) ? 'Quitar de favoritos: ' : 'Guardar en favoritos: ') + name()"
      [attr.aria-pressed]="favorites.has(id())" [disabled]="saving()" (click)="toggle()">
      <svg viewBox="0 0 24 24" class="size-5 stroke-primary stroke-2" aria-hidden="true"
        [class]="favorites.has(id()) ? 'fill-primary' : 'fill-none'">
        <path stroke-linejoin="round"
          d="M12 20s-7.5-4.6-7.5-10.2A4.3 4.3 0 0 1 12 7.1a4.3 4.3 0 0 1 7.5 2.7C19.5 15.4 12 20 12 20Z" />
      </svg>
    </button>
    @if (failed()) {
      <span class="sr-only" role="alert">No pudimos guardar el cambio.</span>
    }
  `,
})
export class FavoriteButton {
  protected readonly favorites = inject(Favorites);

  readonly id = input.required<number>();
  readonly name = input.required<string>();

  protected readonly saving = signal(false);
  protected readonly failed = signal(false);

  protected async toggle(): Promise<void> {
    this.saving.set(true);
    this.failed.set(false);
    try {
      await this.favorites.toggle(this.id());
    } catch {
      this.failed.set(true);
    } finally {
      this.saving.set(false);
    }
  }
}
