package ar.posada.listing;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface PropertyRepository extends JpaRepository<Property, Long> {

    /** La habitación r no tiene una reserva vigente que se cruce con las fechas. */
    String NOT_BOOKED = """
            not exists (select 1 from Booking b where b.roomId = r.id
                and b.status in ('PENDING_PAYMENT', 'CONFIRMED')
                and b.checkIn < :checkOut and b.checkOut > :checkIn)
            """;

    /** Como la anterior, pero lo que venció sin pagarse ya no cuenta: se suelta al reservar. */
    String AVAILABLE = """
            not exists (select 1 from Booking b where b.roomId = r.id
                and (b.status = 'CONFIRMED' or b.status = 'PENDING_PAYMENT' and b.expiresAt > instant)
                and b.checkIn < :checkOut and b.checkOut > :checkIn)
            """;

    String MATCHES = """
            from Property p join p.roomTypes t
            where p.published = true
              and (cast(function('unaccent', lower(p.city)) as string) like :place escape '!'
                   or cast(function('unaccent', lower(p.province)) as string) like :place escape '!')
              and p.type in :types
              and t.capacity >= :guests
              and t.pricePerNight between :minPrice and :maxPrice
              and (select count(a) from Property q join q.amenities a where q = p and a in :amenities) >= :required
              and exists (select 1 from Room r where r.roomType = t and r.active = true and
            """ + AVAILABLE + ")";

    interface SearchHit {

        Long getId();

        BigDecimal getFromPrice();
    }

    List<Property> findByHostIdOrderByIdDesc(Long hostId);

    /** Buscar siempre por dueño: lo ajeno se comporta como si no existiera. */
    Optional<Property> findByIdAndHostId(Long id, Long hostId);

    Optional<Property> findByIdAndPublishedTrue(Long id);

    @Query(value = "select p.id as id, min(t.pricePerNight) as fromPrice " + MATCHES
            + " group by p.id order by p.id desc",
            countQuery = "select count(distinct p.id) " + MATCHES)
    Page<SearchHit> search(@Param("place") String place, @Param("types") Collection<PropertyType> types,
            @Param("guests") int guests, @Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice, @Param("amenities") Collection<Amenity> amenities,
            @Param("required") long required, @Param("checkIn") LocalDate checkIn,
            @Param("checkOut") LocalDate checkOut, Pageable pageable);

    @Query("select count(r) from Room r where r.roomType.id = :roomTypeId and r.active = true and " + AVAILABLE)
    int countFreeRooms(@Param("roomTypeId") Long roomTypeId, @Param("checkIn") LocalDate checkIn,
            @Param("checkOut") LocalDate checkOut);
}
