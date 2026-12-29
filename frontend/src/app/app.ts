import { Component } from '@angular/core';
import { RouterLink, RouterOutlet } from '@angular/router';

@Component({
  imports: [RouterLink, RouterOutlet],
  selector: 'app-root',
  template: `
    <header class="border-b border-line">
      <div class="mx-auto flex min-h-19 max-w-7xl items-center px-4 sm:px-8">
        <a routerLink="/" class="font-display text-2xl font-bold text-primary">posada</a>
      </div>
    </header>
    <router-outlet />
  `,
})
export class App {}
