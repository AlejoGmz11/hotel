package ar.posada.booking;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface BookingRepository extends JpaRepository<Booking, Long> {

    String VIEW = """
            select new ar.posada.booking.BookingView(b, p.id, p.name, p.published, p.city, p.province, p.address,
                t.name,
                (select ph.url from Photo ph where ph.property = p
                    and ph.position = (select min(other.position) from Photo other where other.property = p)))
            from Booking b
            join Room r on r.id = b.roomId
            join r.roomType t
            join t.property p
            """;

    @Query(VIEW + " where b.guestId = :guestId order by b.checkIn, b.id")
    List<BookingView> findViews(@Param("guestId") Long guestId);

    @Query(VIEW + " where b.id = :id and b.guestId = :guestId")
    Optional<BookingView> findView(@Param("guestId") Long guestId, @Param("id") Long id);
}
