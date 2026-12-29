import { httpResource } from '@angular/common/http';
import { Component } from '@angular/core';

@Component({
  selector: 'app-home',
  template: `
    <main class="mx-auto max-w-7xl px-4 py-10 sm:px-8">
      <section class="rounded-3xl bg-primary-soft p-8 sm:p-12">
        <h1 class="font-display text-4xl font-bold sm:text-5xl">Tu próxima escapada empieza acá</h1>
        <p class="mt-3 text-lg text-muted">
          Hoteles, cabañas y departamentos en toda la Argentina.
        </p>
      </section>

      <p class="mt-6 text-sm text-muted" role="status">
        @if (health.isLoading()) {
          Comprobando la API…
        } @else if (health.hasValue() && health.value().status === 'UP') {
          API conectada
        } @else {
          API sin conexión
        }
      </p>
    </main>
  `,
})
export class Home {
  protected readonly health = httpResource<{ status: string }>(() => '/actuator/health');
}
