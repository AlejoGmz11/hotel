import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Property, PropertyData, RoomTypeData } from './listing';

export const HOST_PROPERTIES = '/api/host/properties';

/** Cada cambio devuelve el alojamiento completo, ya actualizado. */
@Injectable({ providedIn: 'root' })
export class HostApi {
  private readonly http = inject(HttpClient);

  create(data: PropertyData): Promise<Property> {
    return firstValueFrom(this.http.post<Property>(HOST_PROPERTIES, data));
  }

  update(id: number, data: PropertyData): Promise<Property> {
    return firstValueFrom(this.http.put<Property>(`${HOST_PROPERTIES}/${id}`, data));
  }

  setPublished(id: number, published: boolean): Promise<Property> {
    const url = `${HOST_PROPERTIES}/${id}/publish`;
    return firstValueFrom(
      published ? this.http.post<Property>(url, null) : this.http.delete<Property>(url),
    );
  }

  saveRoomType(id: number, data: RoomTypeData, roomTypeId?: number): Promise<Property> {
    const url = `${HOST_PROPERTIES}/${id}/room-types`;
    return firstValueFrom(
      roomTypeId
        ? this.http.put<Property>(`${url}/${roomTypeId}`, data)
        : this.http.post<Property>(url, data),
    );
  }

  removeRoomType(id: number, roomTypeId: number): Promise<Property> {
    return firstValueFrom(
      this.http.delete<Property>(`${HOST_PROPERTIES}/${id}/room-types/${roomTypeId}`),
    );
  }

  addPhoto(id: number, file: File): Promise<Property> {
    const body = new FormData();
    body.append('file', file);
    return firstValueFrom(this.http.post<Property>(`${HOST_PROPERTIES}/${id}/photos`, body));
  }

  removePhoto(id: number, photoId: number): Promise<Property> {
    return firstValueFrom(this.http.delete<Property>(`${HOST_PROPERTIES}/${id}/photos/${photoId}`));
  }
}
