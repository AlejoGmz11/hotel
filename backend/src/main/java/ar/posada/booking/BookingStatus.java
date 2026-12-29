package ar.posada.booking;

/** Completada no se guarda: es una reserva confirmada cuya salida ya pasó. */
enum BookingStatus {
    PENDING_PAYMENT,
    CONFIRMED,
    CANCELLED,
    EXPIRED
}
