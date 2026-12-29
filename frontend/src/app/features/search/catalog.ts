import { HttpErrorResponse } from '@angular/common/http';
import { Amenity, PropertyType } from '../host/listing';

export const PROPERTIES = '/api/properties';

export interface Card {
  id: number;
  name: string;
  type: PropertyType;
  city: string;
  province: string;
  amenities: Amenity[];
  coverUrl: string | null;
  fromPrice: number;
}

export interface SearchResults {
  items: Card[];
  page: number;
  totalPages: number;
  totalItems: number;
}

export interface Quote {
  nights: number;
  pricePerNight: number;
  subtotal: number;
  serviceFee: number;
  total: number;
}

export interface RoomOption {
  id: number;
  name: string;
  capacity: number;
  pricePerNight: number;
  /** available y quote solo vienen cuando se consulta con fechas. */
  available: number | null;
  quote: Quote | null;
}

export interface PropertyDetail {
  id: number;
  name: string;
  type: PropertyType;
  description: string;
  city: string;
  province: string;
  amenities: Amenity[];
  photos: string[];
  rooms: RoomOption[];
}

/** Lo que viaja de una pantalla a otra por la URL. */
export interface Trip {
  checkIn?: string;
  checkOut?: string;
  guests?: string;
}

/** La API explica en `detail` por qué rechazó el pedido. */
export function detailOf(error: unknown, fallback: string): string {
  return error instanceof HttpErrorResponse && error.error?.detail ? error.error.detail : fallback;
}
