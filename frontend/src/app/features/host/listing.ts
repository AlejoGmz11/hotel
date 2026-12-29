import { HttpErrorResponse } from '@angular/common/http';

export type PropertyType = 'HOTEL' | 'INN' | 'CABIN' | 'APARTMENT';

export const PROPERTY_TYPES: Record<PropertyType, string> = {
  HOTEL: 'Hotel',
  INN: 'Hostería',
  CABIN: 'Cabaña',
  APARTMENT: 'Departamento',
};

export const AMENITIES = {
  WIFI: 'Wifi',
  BREAKFAST: 'Desayuno',
  PARKING: 'Estacionamiento',
  POOL: 'Pileta',
  FIREPLACE: 'Hogar a leña',
  KITCHEN: 'Cocina',
  AIR_CONDITIONING: 'Aire acondicionado',
  PETS: 'Acepta mascotas',
} as const;

export type Amenity = keyof typeof AMENITIES;

export interface PropertyData {
  name: string;
  type: PropertyType;
  description: string;
  city: string;
  province: string;
  address: string;
  amenities: Amenity[];
  /** Las dos o ninguna: sin ubicación no aparece en el mapa. */
  latitude: number | null;
  longitude: number | null;
}

export interface RoomTypeData {
  name: string;
  capacity: number | null;
  pricePerNight: number | null;
  rooms: number | null;
}

export interface RoomType extends RoomTypeData {
  id: number;
}

export interface Photo {
  id: number;
  url: string;
}

export interface Property extends PropertyData {
  id: number;
  published: boolean;
  roomTypes: RoomType[];
  photos: Photo[];
}

/** La API explica en `detail` por qué rechaza un cambio (409). */
export function errorMessage(error: unknown, fallback: string): string {
  return error instanceof HttpErrorResponse && error.status === 409 && error.error?.detail
    ? error.error.detail
    : fallback;
}
