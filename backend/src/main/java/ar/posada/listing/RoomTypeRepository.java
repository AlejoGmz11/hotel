package ar.posada.listing;

import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface RoomTypeRepository extends JpaRepository<RoomType, Long> {

    /** SELECT ... FOR UPDATE: las reservas de un mismo tipo se atienden de a una. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from RoomType t where t.id = :id")
    Optional<RoomType> lockById(@Param("id") Long id);

    @Query("select r.roomType.id from Room r where r.id = :roomId")
    Long typeOf(@Param("roomId") Long roomId);

    @Query("select r.id from Room r where r.roomType.id = :id and r.active = true and "
            + PropertyRepository.NOT_BOOKED + " order by r.code")
    List<Long> freeRooms(@Param("id") Long id, @Param("checkIn") LocalDate checkIn,
            @Param("checkOut") LocalDate checkOut);
}
