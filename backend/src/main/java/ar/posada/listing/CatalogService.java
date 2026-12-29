package ar.posada.listing;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Limit;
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
    private static final int LATEST_REVIEWS = 10;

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

        List<Long> ids = hits.map(PropertyRepository.SearchHit::getId).getContent();
        Map<Long, Property> found = byId(ids);
        Map<Long, Rating> ratings = ratings(ids);
        List<SearchResponse.Card> cards = hits.stream()
                .map(hit -> card(found.get(hit.getId()), hit.getFromPrice(), ratings))
                .toList();
        return new SearchResponse(cards, hits.getNumber(), hits.getTotalPages(), hits.getTotalElements());
    }

    /** Las tarjetas de estos alojamientos, en el mismo orden y con su habitación más barata. */
    List<SearchResponse.Card> cards(List<Long> ids) {
        Map<Long, Property> found = byId(ids);
        Map<Long, Rating> ratings = ratings(ids);
        return ids.stream()
                .map(found::get)
                .map(property -> card(property, property.getRoomTypes().stream()
                        .map(RoomType::getPricePerNight).min(Comparator.naturalOrder()).orElse(null), ratings))
                .toList();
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
                rooms,
                ratings(List.of(id)).getOrDefault(id, Rating.NONE),
                properties.reviews(id, Limit.of(LATEST_REVIEWS)).stream()
                        .map(row -> new PropertyDetail.ReviewItem(row.getAuthor().strip().split("\\s+")[0],
                                row.getRating(), row.getComment(),
                                LocalDate.ofInstant(row.getCreatedAt(), Stay.ARGENTINA)))
                        .toList(),
                Location.approximate(property));
    }

    private Map<Long, Property> byId(List<Long> ids) {
        return properties.findAllById(ids).stream()
                .collect(Collectors.toMap(Property::getId, Function.identity()));
    }

    private Map<Long, Rating> ratings(List<Long> ids) {
        return ids.isEmpty() ? Map.of() : properties.ratings(ids).stream().collect(Collectors.toMap(
                PropertyRepository.RatingRow::getPropertyId, row -> new Rating(row.getAverage(), row.getTotal())));
    }

    private static Stay stay(LocalDate checkIn, LocalDate checkOut) {
        return checkIn == null && checkOut == null ? null : Stay.of(checkIn, checkOut);
    }

    private static SearchResponse.Card card(Property property, BigDecimal fromPrice,
            Map<Long, Rating> ratings) {
        String cover = property.getPhotos().isEmpty() ? null : property.getPhotos().getFirst().getUrl();
        return new SearchResponse.Card(property.getId(), property.getName(), property.getType(), property.getCity(),
                property.getProvince(), Set.copyOf(property.getAmenities()), cover, fromPrice,
                ratings.getOrDefault(property.getId(), Rating.NONE), Location.approximate(property));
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
