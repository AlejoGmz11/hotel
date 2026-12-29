package ar.posada.listing;

import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Lo único que el módulo de reservas necesita pedirle al de publicaciones. */
@Service
public class RoomHolder {

    public record Hold(Long roomId, Quote quote) {
    }

    private final RoomTypeRepository roomTypes;

    RoomHolder(RoomTypeRepository roomTypes) {
        this.roomTypes = roomTypes;
    }

    /**
     * Aparta una habitación libre hasta que termine la transacción de quien llama, que es la
     * que tiene que guardar la reserva.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Hold hold(Long roomTypeId, Stay stay, int guests) {
        RoomType roomType = roomTypes.lockById(roomTypeId)
                .filter(type -> type.getProperty().isPublished())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No encontrado"));
        if (guests > roomType.getCapacity()) {
            throw conflict("Esa habitación admite hasta " + roomType.getCapacity() + " huéspedes");
        }
        Long roomId = roomTypes.freeRooms(roomTypeId, stay.checkIn(), stay.checkOut()).stream()
                .findFirst()
                .orElseThrow(() -> conflict("No quedan habitaciones para esas fechas"));
        return new Hold(roomId, Quote.of(roomType.getPricePerNight(), stay));
    }

    /**
     * Vuelve a buscar lugar para una reserva vencida que terminó pagándose: la misma habitación
     * si sigue libre, u otra del mismo tipo.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Long> retake(Long roomId, Stay stay) {
        Long roomTypeId = roomTypes.typeOf(roomId);
        roomTypes.lockById(roomTypeId);
        List<Long> free = roomTypes.freeRooms(roomTypeId, stay.checkIn(), stay.checkOut());
        return free.contains(roomId) ? Optional.of(roomId) : free.stream().findFirst();
    }

    private static ResponseStatusException conflict(String detail) {
        return new ResponseStatusException(HttpStatus.CONFLICT, detail);
    }
}
