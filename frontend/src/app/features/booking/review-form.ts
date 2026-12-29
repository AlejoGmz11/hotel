import { HttpClient } from '@angular/common/http';
import { Component, inject, input, output, signal } from '@angular/core';
import { FormField, FormRoot, form, maxLength, required } from '@angular/forms/signals';
import { firstValueFrom } from 'rxjs';
import { detailOf } from '../search/catalog';
import { BOOKINGS, Booking } from './booking';

@Component({
  selector: 'app-review-form',
  imports: [FormField, FormRoot],
  template: `
    <form [formRoot]="form" class="mt-4 flex flex-col gap-4 border-t border-line pt-4">
      <fieldset>
        <legend class="label">¿Qué puntaje le ponés?</legend>
        <div class="flex gap-2">
          @for (score of scores; track score) {
            <label class="flex size-11 cursor-pointer items-center justify-center rounded-xl border border-line font-semibold has-checked:border-primary has-checked:bg-primary-soft has-focus-visible:outline-2">
              <input type="radio" class="sr-only" [name]="'rating-' + booking().id" [value]="score"
                [checked]="rating() === score" (change)="rating.set(score)" />
              {{ score }}
            </label>
          }
        </div>
        <p class="mt-1 text-sm text-muted">1 es muy malo y 5 es excelente.</p>
      </fieldset>
      <div>
        <label [for]="'comment-' + booking().id" class="label">Contá cómo te fue</label>
        <textarea [id]="'comment-' + booking().id" rows="3" class="field h-auto py-3" [formField]="form.comment"></textarea>
        @if (form.comment().touched() && form.comment().errors()[0]; as problem) {
          <p class="field-error">{{ problem.message }}</p>
        }
        <p class="mt-1 text-sm text-muted">Se publica con tu nombre de pila.</p>
      </div>
      @if (error()) {
        <p class="field-error" role="alert">{{ error() }}</p>
      }
      <button type="submit" class="button self-start" [disabled]="form().submitting()">Publicar reseña</button>
    </form>
  `,
})
export class ReviewForm {
  private readonly http = inject(HttpClient);

  readonly booking = input.required<Booking>();
  readonly saved = output<Booking>();

  protected readonly scores = [1, 2, 3, 4, 5];
  protected readonly rating = signal(0);
  protected readonly error = signal('');
  private readonly model = signal({ comment: '' });
  protected readonly form = form(
    this.model,
    (path) => {
      required(path.comment, { message: 'Escribí un comentario' });
      maxLength(path.comment, 1000, { message: 'Hasta 1000 caracteres' });
    },
    { submission: { action: () => this.save() } },
  );

  private async save(): Promise<void> {
    if (!this.rating()) {
      this.error.set('Elegí un puntaje del 1 al 5');
      return;
    }
    this.error.set('');
    try {
      this.saved.emit(
        await firstValueFrom(
          this.http.post<Booking>(`${BOOKINGS}/${this.booking().id}/review`, {
            rating: this.rating(),
            comment: this.model().comment,
          }),
        ),
      );
    } catch (error) {
      this.error.set(detailOf(error, 'No pudimos publicar la reseña. Probá de nuevo.'));
    }
  }
}
