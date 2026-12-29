export const BOOKINGS = '/api/bookings';

export type BookingStatus = 'PENDING_PAYMENT' | 'CONFIRMED' | 'COMPLETED' | 'CANCELLED' | 'EXPIRED';

export const STATUS_LABELS: Record<BookingStatus, string> = {
  PENDING_PAYMENT: 'Pago pendiente',
  CONFIRMED: 'Confirmada',
  COMPLETED: 'Completada',
  CANCELLED: 'Cancelada',
  EXPIRED: 'Vencida',
};

export interface Booking {
  id: number;
  propertyId: number;
  propertyName: string;
  propertyPublished: boolean;
  city: string;
  province: string;
  address: string;
  coverUrl: string | null;
  roomTypeName: string;
  checkIn: string;
  checkOut: string;
  nights: number;
  guests: number;
  guestName: string;
  total: number;
  status: BookingStatus;
  cancellableUntil: string;
  cancellable: boolean;
  /** Hasta cuándo se aparta la habitación mientras se paga. */
  expiresAt: string | null;
  chargeArs: number | null;
  refundPending: boolean;
  /** La estadía terminó y todavía no tiene reseña. */
  reviewable: boolean;
}
