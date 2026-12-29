package ar.posada.listing;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

record SearchResponse(List<Card> items, int page, int totalPages, long totalItems) {

    /** fromPrice es la habitación más barata que cumple los filtros. */
    record Card(Long id, String name, PropertyType type, String city, String province, Set<Amenity> amenities,
            String coverUrl, BigDecimal fromPrice, Rating rating, Location location) {
    }
}
