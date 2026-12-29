package ar.posada.listing;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

record PropertyResponse(
        Long id,
        String name,
        PropertyType type,
        String description,
        String city,
        String province,
        String address,
        Set<Amenity> amenities,
        BigDecimal latitude,
        BigDecimal longitude,
        boolean published,
        List<RoomTypeResponse> roomTypes,
        List<PhotoResponse> photos) {

    record RoomTypeResponse(Long id, String name, int capacity, BigDecimal pricePerNight, int rooms) {
    }

    record PhotoResponse(Long id, String url) {
    }

    /** Se llama dentro de una transacción: recorre colecciones que se cargan a demanda. */
    static PropertyResponse from(Property property) {
        return new PropertyResponse(
                property.getId(),
                property.getName(),
                property.getType(),
                property.getDescription(),
                property.getCity(),
                property.getProvince(),
                property.getAddress(),
                Set.copyOf(property.getAmenities()),
                property.getLatitude(),
                property.getLongitude(),
                property.isPublished(),
                property.getRoomTypes().stream()
                        .map(room -> new RoomTypeResponse(room.getId(), room.getName(), room.getCapacity(),
                                room.getPricePerNight(), room.activeRooms()))
                        .toList(),
                property.getPhotos().stream()
                        .map(photo -> new PhotoResponse(photo.getId(), photo.getUrl()))
                        .toList());
    }
}
