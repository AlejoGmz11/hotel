package ar.posada.booking;

/** Una reserva junto con lo que hace falta mostrar del alojamiento. */
record BookingView(Booking booking, Long propertyId, String propertyName, boolean propertyPublished, String city,
        String province, String address, String roomTypeName, String coverUrl, Long approvedPayments) {
}
