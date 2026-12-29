package ar.posada.booking;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface BookingRepository extends JpaRepository<Booking, Long> {

    String VIEW = """
            select new ar.posada.booking.BookingView(b, p.id, p.name, p.published, p.city, p.province, p.address,
                t.name,
                (select ph.url from Photo ph where ph.property = p
                    and ph.position = (select min(other.position) from Photo other where other.property = p)),
                (select count(pay) from Payment pay where pay.bookingId = b.id and pay.status = 'APPROVED'),
                (select count(rv) from Review rv where rv.bookingId = b.id), p.host.id)
            from Booking b
            join Room r on r.id = b.roomId
            join r.roomType t
            join t.property p
            """;

    @Query(VIEW + " where b.guestId = :guestId order by b.checkIn, b.id")
    List<BookingView> findViews(@Param("guestId") Long guestId);

    @Query(VIEW + " where b.id = :id and b.guestId = :guestId")
    Optional<BookingView> findView(@Param("guestId") Long guestId, @Param("id") Long id);

    /** Lo que venció sin pagarse no le interesa al anfitrión. */
    @Query(VIEW + """
             where p.host.id = :hostId and b.status <> 'EXPIRED'
              and not (b.status = 'PENDING_PAYMENT' and b.expiresAt <= :now)
            order by b.checkIn, b.id
            """)
    List<BookingView> findReceived(@Param("hostId") Long hostId, @Param("now") Instant now);

    @Query("select count(r) from Room r where r.active = true and r.roomType.property.published = true "
            + "and r.roomType.property.host.id = :hostId")
    long countRooms(@Param("hostId") Long hostId);

    interface HostRating {

        Double getAverage();

        long getTotal();
    }

    @Query("""
            select avg(rv.rating) as average, count(rv) as total
            from Review rv join Booking b on b.id = rv.bookingId join Room r on r.id = b.roomId
            where r.roomType.property.host.id = :hostId
            """)
    HostRating hostRating(@Param("hostId") Long hostId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Booking b where b.id = :id")
    Optional<Booking> lockById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Booking b where b.paymentReference = :reference")
    Optional<Booking> lockByReference(@Param("reference") String reference);

    List<Booking> findByStatus(BookingStatus status);

    @Query("""
            select b from Booking b join Room r on r.id = b.roomId
            where r.roomType.id = :roomTypeId and b.status = 'PENDING_PAYMENT' and b.expiresAt <= :now
            """)
    List<Booking> findOverdue(@Param("roomTypeId") Long roomTypeId, @Param("now") Instant now);
}
