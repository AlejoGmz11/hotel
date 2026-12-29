package ar.posada.listing;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** La parte pública: buscar y ver alojamientos publicados. */
@Service
@Transactional(readOnly = true)
class CatalogService {

    static final int PAGE_SIZE = 12;

    /** Sin fechas, un rango que no se cruza con ninguna reserva. */
    private static final LocalDate NO_DATE = LocalDate.of(1900, 1, 1);

    private final PropertyRepository properties;

    CatalogService(PropertyRepository properties) {
        this.properties = properties;
    }

    SearchResponse search(SearchCriteria criteria) {
        Stay stay = stay(criteria.checkIn(), criteria.checkOut());
        Set<Amenity> amenities = criteria.amenity() == null ? Set.of() : criteria.amenity();
        Page<PropertyRepository.SearchHit> hits = properties.search(
                pattern(criteria.city()),
                criteria.type() == null ? EnumSet.allOf(PropertyType.class) : EnumSet.of(criteria.type()),
                criteria.guests() == null ? 1 : criteria.guests(),
                criteria.minPrice() == null ? BigDecimal.ZERO : criteria.minPrice(),
                criteria.maxPrice() == null ? BigDecimal.valueOf(1_000_000) : criteria.maxPrice(),
                // Una lista vacía no es válida en SQL: se pasan todos y se exigen cero.
                amenities.isEmpty() ? EnumSet.allOf(Amenity.class) : amenities,
                amenities.size(),
                stay == null ? NO_DATE : stay.checkIn(),
                stay == null ? NO_DATE : stay.checkOut(),
                PageRequest.of(criteria.page() == null ? 0 : criteria.page(), PAGE_SIZE));

        Map<Long, Property> found = properties
                .findAllById(hits.map(PropertyRepository.SearchHit::getId).getContent()).stream()
                .collect(Collectors.toMap(Property::getId, Function.identity()));
        List<SearchResponse.Card> cards = hits.stream()
                .map(hit -> card(found.get(hit.getId()), hit.getFromPrice()))
                .toList();
        return new SearchResponse(cards, hits.getNumber(), hits.getTotalPages(), hits.getTotalElements());
    }

    PropertyDetail detail(Long id, LocalDate checkIn, LocalDate checkOut) {
        Stay stay = stay(checkIn, checkOut);
        Property property = properties.findByIdAndPublishedTrue(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No encontrado"));
        List<PropertyDetail.RoomOption> rooms = property.getRoomTypes().stream()
                .map(type -> new PropertyDetail.RoomOption(type.getId(), type.getName(), type.getCapacity(),
                        type.getPricePerNight(),
                        stay == null ? null : properties.countFreeRooms(type.getId(), stay.checkIn(), stay.checkOut()),
                        stay == null ? null : Quote.of(type.getPricePerNight(), stay)))
                .toList();
        return new PropertyDetail(property.getId(), property.getName(), property.getType(),
                property.getDescription(), property.getCity(), property.getProvince(),
                Set.copyOf(property.getAmenities()),
                property.getPhotos().stream().map(Photo::getUrl).toList(),
                rooms);
    }

    private static Stay stay(LocalDate checkIn, LocalDate checkOut) {
        return checkIn == null && checkOut == null ? null : Stay.of(checkIn, checkOut);
    }

    private static SearchResponse.Card card(Property property, BigDecimal fromPrice) {
        String cover = property.getPhotos().isEmpty() ? null : property.getPhotos().getFirst().getUrl();
        return new SearchResponse.Card(property.getId(), property.getName(), property.getType(), property.getCity(),
                property.getProvince(), Set.copyOf(property.getAmenities()), cover, fromPrice);
    }

    /** Sin tildes ni mayúsculas, y con los comodines de LIKE tomados como texto. */
    private static String pattern(String text) {
        if (text == null || text.isBlank()) {
            return "%";
        }
        String plain = Normalizer.normalize(text.strip(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase()
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
        return "%" + plain + "%";
    }
}
