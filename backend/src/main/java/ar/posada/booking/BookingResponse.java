package ar.posada.booking;

import ar.posada.listing.Stay;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

record BookingResponse(
        Long id,
        Long propertyId,
        String propertyName,
        boolean propertyPublished,
        String city,
        String province,
        String address,
        String coverUrl,
        String roomTypeName,
        LocalDate checkIn,
        LocalDate checkOut,
        long nights,
        int guests,
        String guestName,
        String phone,
        BigDecimal pricePerNight,
        BigDecimal serviceFee,
        BigDecimal total,
        String status,
        LocalDate cancellableUntil,
        boolean cancellable,
        Instant expiresAt,
        BigDecimal chargeArs,
        boolean refundPending) {

    static BookingResponse from(BookingView view) {
        Booking booking = view.booking();
        boolean completed = booking.getStatus() == BookingStatus.CONFIRMED
                && !booking.getCheckOut().isAfter(Stay.today());
        // Un solo pago corresponde a una reserva confirmada: el resto hay que devolverlo.
        boolean refundPending = switch (booking.getStatus()) {
            case CONFIRMED -> view.approvedPayments() > 1;
            case CANCELLED, EXPIRED -> view.approvedPayments() > 0;
            case PENDING_PAYMENT -> false;
        };
        return new BookingResponse(
                booking.getId(),
                view.propertyId(),
                view.propertyName(),
                view.propertyPublished(),
                view.city(),
                view.province(),
                view.address(),
                view.coverUrl(),
                view.roomTypeName(),
                booking.getCheckIn(),
                booking.getCheckOut(),
                ChronoUnit.DAYS.between(booking.getCheckIn(), booking.getCheckOut()),
                booking.getGuests(),
                booking.getGuestName(),
                booking.getPhone(),
                booking.getPricePerNight(),
                booking.getServiceFee(),
                booking.getTotal(),
                completed ? "COMPLETED" : booking.getStatus().name(),
                booking.cancellableUntil(),
                booking.canCancel(),
                booking.getExpiresAt(),
                booking.getChargeArs(),
                refundPending);
    }
}
