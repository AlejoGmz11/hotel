import { Component, inject, input, linkedSignal } from '@angular/core';
import { FormField, FormRoot, form, validate } from '@angular/forms/signals';
import { Router } from '@angular/router';
import { datesProblem, today } from '../../core/dates';
import { Trip } from './catalog';

@Component({
  selector: 'app-search-bar',
  imports: [FormField, FormRoot],
  template: `
    <form
      [formRoot]="form"
      class="grid gap-3 rounded-2xl border border-line bg-white p-4 text-ink sm:grid-cols-2 lg:grid-cols-[2fr_1fr_1fr_1fr_auto] lg:items-end"
    >
      <div>
        <label for="city" class="label">Destino</label>
        <input id="city" class="field" placeholder="¿A dónde vas?" [formField]="form.city" />
      </div>
      <div>
        <label for="checkIn" class="label">Llegada</label>
        <input id="checkIn" type="date" class="field" [min]="min" [formField]="form.checkIn" />
      </div>
      <div>
        <label for="checkOut" class="label">Salida</label>
        <input id="checkOut" type="date" class="field" [min]="min" [formField]="form.checkOut" />
      </div>
      <div>
        <label for="guests" class="label">Huéspedes</label>
        <select id="guests" class="field" [formField]="form.guests">
          @for (n of options; track n) {
            <option [value]="n">{{ n }}</option>
          }
        </select>
      </div>
      <button type="submit" class="button">Buscar</button>
      @if (form.checkOut().touched() && form.checkOut().errors()[0]; as problem) {
        <p class="field-error sm:col-span-2 lg:col-span-5" role="alert">{{ problem.message }}</p>
      }
    </form>
  `,
})
export class SearchBar {
  private readonly router = inject(Router);

  readonly criteria = input<Trip & { city?: string }>({});

  protected readonly min = today();
  protected readonly options = ['1', '2', '3', '4', '5', '6', '7', '8', '9', '10'];

  private readonly model = linkedSignal(() => ({
    city: this.criteria().city ?? '',
    checkIn: this.criteria().checkIn ?? '',
    checkOut: this.criteria().checkOut ?? '',
    guests: this.criteria().guests ?? '2',
  }));
  protected readonly form = form(
    this.model,
    (path) => {
      validate(path.checkOut, ({ value, valueOf }) => {
        const message = datesProblem(valueOf(path.checkIn), value());
        return message ? { kind: 'dates', message } : null;
      });
    },
    { submission: { action: () => this.search() } },
  );

  private async search(): Promise<void> {
    const { city, checkIn, checkOut, guests } = this.model();
    // Se suma a los filtros que ya estén puestos; null quita el parámetro.
    await this.router.navigate(['/buscar'], {
      queryParams: {
        city: city.trim() || null,
        checkIn: checkIn || null,
        checkOut: checkOut || null,
        guests,
        page: null,
      },
      queryParamsHandling: 'merge',
    });
  }
}
