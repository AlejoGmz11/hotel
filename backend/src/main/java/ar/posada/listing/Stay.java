package ar.posada.listing;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Estadía: se entra el día de llegada y la noche de salida ya no cuenta. */
public record Stay(LocalDate checkIn, LocalDate checkOut) {

    private static final ZoneId ARGENTINA = ZoneId.of("America/Argentina/Buenos_Aires");
    private static final int MAX_NIGHTS = 30;
    private static final int MAX_DAYS_AHEAD = 730;

    /** "Hoy" es el de Argentina, no el del servidor. */
    public static LocalDate today() {
        return LocalDate.now(ARGENTINA);
    }

    public static Stay of(LocalDate checkIn, LocalDate checkOut) {
        if (checkIn == null || checkOut == null) {
            throw invalid("Indicá la llegada y la salida");
        }
        if (checkIn.isBefore(today())) {
            throw invalid("La llegada no puede ser en el pasado");
        }
        if (checkIn.isAfter(today().plusDays(MAX_DAYS_AHEAD))) {
            throw invalid("Todavía no se puede reservar con tanta anticipación");
        }
        if (!checkOut.isAfter(checkIn)) {
            throw invalid("La salida tiene que ser después de la llegada");
        }
        if (ChronoUnit.DAYS.between(checkIn, checkOut) > MAX_NIGHTS) {
            throw invalid("La estadía máxima es de " + MAX_NIGHTS + " noches");
        }
        return new Stay(checkIn, checkOut);
    }

    public int nights() {
        return (int) ChronoUnit.DAYS.between(checkIn, checkOut);
    }

    private static ResponseStatusException invalid(String detail) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, detail);
    }
}
