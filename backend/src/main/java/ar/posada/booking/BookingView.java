package ar.posada.booking;

/** Una reserva junto con lo que hace falta mostrar del alojamiento. */
record BookingView(Booking booking, Long propertyId, String propertyName, boolean propertyPublished, String city,
        String province, String address, String roomTypeName, String coverUrl, Long approvedPayments,
        Long reviews, Long hostId) {

    /** Una vez por estadía terminada, y nadie opina de su propio alojamiento. */
    boolean reviewable() {
        return booking.isCompleted() && reviews == 0 && !hostId.equals(booking.getGuestId());
    }
}
