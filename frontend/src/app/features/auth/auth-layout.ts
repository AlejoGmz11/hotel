import { Component, input } from '@angular/core';

/** Imagen a un lado y formulario al otro; en el celular, solo el formulario. */
@Component({
  selector: 'app-auth-layout',
  template: `
    <div class="grid min-h-[calc(100dvh-5rem-1px)] lg:grid-cols-2">
      <img src="sierras.svg" alt="" class="hidden h-full w-full object-cover lg:block" />
      <main class="flex items-center justify-center px-4 py-10 sm:px-8">
        <div class="w-full max-w-sm">
          <h1 class="mb-6 font-display text-3xl font-bold">{{ heading() }}</h1>
          <ng-content />
        </div>
      </main>
    </div>
  `,
})
export class AuthLayout {
  readonly heading = input.required<string>();
}
