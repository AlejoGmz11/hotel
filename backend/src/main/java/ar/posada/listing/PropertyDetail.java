package ar.posada.listing;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** Lo que ve cualquiera. La dirección exacta se muestra recién en la reserva. */
record PropertyDetail(
        Long id,
        String name,
        PropertyType type,
        String description,
        String city,
        String province,
        Set<Amenity> amenities,
        List<String> photos,
        List<RoomOption> rooms,
        Rating rating,
        List<ReviewItem> reviews,
        Location location) {

    /** @param author solo el nombre de pila */
    record ReviewItem(String author, int rating, String comment, LocalDate date) {
    }

    /** available y quote solo vienen cuando se consultó con fechas. */
    record RoomOption(Long id, String name, int capacity, BigDecimal pricePerNight, Integer available, Quote quote) {
    }
}
