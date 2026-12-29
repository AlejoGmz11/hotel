import { HttpErrorResponse } from '@angular/common/http';
import { Amenity, PropertyType } from '../host/listing';

export const PROPERTIES = '/api/properties';

export interface Rating {
  /** null si todavía no hay reseñas. */
  average: number | null;
  count: number;
}

/** A un kilómetro más o menos: el lugar exacto se muestra recién en la reserva. */
export interface Location {
  latitude: number;
  longitude: number;
}

export interface Review {
  author: string;
  rating: number;
  comment: string;
  date: string;
}

export interface Card {
  id: number;
  name: string;
  type: PropertyType;
  city: string;
  province: string;
  amenities: Amenity[];
  coverUrl: string | null;
  fromPrice: number;
  rating: Rating;
  location: Location | null;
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
  rating: Rating;
  /** Las más recientes. */
  reviews: Review[];
  location: Location | null;
}

/** Lo que viaja de una pantalla a otra por la URL. */
export interface Trip {
  checkIn?: string;
  checkOut?: string;
  guests?: string;
}

const ONE_DECIMAL = new Intl.NumberFormat('es-AR', { minimumFractionDigits: 1, maximumFractionDigits: 1 });

export function formatRating(average: number): string {
  return ONE_DECIMAL.format(average);
}

/** La API explica en `detail` por qué rechazó el pedido. */
export function detailOf(error: unknown, fallback: string): string {
  return error instanceof HttpErrorResponse && error.error?.detail ? error.error.detail : fallback;
}
