import { Component, DestroyRef, ElementRef, afterNextRender, effect, inject, input, output, signal, viewChild } from '@angular/core';
import * as L from 'leaflet';

export interface MapPoint {
  id: number;
  latitude: number;
  longitude: number;
  /** Lo que muestra el pin; sin texto es un punto. */
  label?: string;
  name: string;
}

const ARGENTINA: L.LatLngTuple = [-40, -64];

/** Mapa de OpenStreetMap. Se carga aparte, con @defer: Leaflet solo baja si hace falta. */
@Component({
  selector: 'app-map',
  template: `<div #box class="isolate h-full w-full rounded-2xl" role="region" [attr.aria-label]="label()"></div>`,
  host: { class: 'block' },
})
export class MapView {
  readonly label = input.required<string>();
  readonly points = input.required<MapPoint[]>();
  /** Dibuja una zona en vez de un pin: la dirección exacta no se muestra. */
  readonly approximate = input(false);
  /** Tocar el mapa elige un lugar. */
  readonly editable = input(false);
  readonly picked = output<number>();
  readonly placed = output<{ latitude: number; longitude: number }>();

  private readonly box = viewChild.required<ElementRef<HTMLElement>>('box');
  private readonly map = signal<L.Map | undefined>(undefined);
  private readonly pins = L.layerGroup();

  constructor() {
    afterNextRender(() => {
      const map = L.map(this.box().nativeElement, { scrollWheelZoom: false }).setView(ARGENTINA, 4);
      L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
        maxZoom: 18,
        attribution: '© <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>',
      }).addTo(map);
      this.pins.addTo(map);
      map.on('click', ({ latlng }: L.LeafletMouseEvent) => {
        if (this.editable()) {
          const { lat, lng } = latlng.wrap();
          this.placed.emit({ latitude: Number(lat.toFixed(5)), longitude: Number(lng.toFixed(5)) });
        }
      });
      this.fit(map, this.points());
      this.map.set(map);
    });
    effect(() => {
      const map = this.map();
      const points = this.points();
      if (!map) {
        return;
      }
      this.pins.clearLayers();
      points.forEach((point) => this.draw(point));
      // Al elegir un lugar el mapa no se mueve debajo del dedo.
      if (!this.editable()) {
        this.fit(map, points);
      }
    });
    inject(DestroyRef).onDestroy(() => this.map()?.remove());
  }

  private fit(map: L.Map, points: MapPoint[]): void {
    if (points.length) {
      map.fitBounds(L.latLngBounds(points.map((p) => [p.latitude, p.longitude])), {
        padding: [40, 40],
        maxZoom: 13,
        animate: false,
      });
    }
  }

  private draw(point: MapPoint): void {
    const place: L.LatLngTuple = [point.latitude, point.longitude];
    if (this.approximate()) {
      L.circle(place, { radius: 1000, color: '#0f5e50', weight: 2 }).addTo(this.pins);
      return;
    }
    const pin = document.createElement('span');
    pin.className = point.label ? 'map-price' : 'map-dot';
    pin.textContent = point.label ?? '';
    L.marker(place, {
      icon: L.divIcon({ html: pin, className: '', iconSize: [0, 0] }),
      title: point.name,
      alt: point.name,
    })
      .on('click', () => this.picked.emit(point.id))
      .addTo(this.pins);
  }
}
