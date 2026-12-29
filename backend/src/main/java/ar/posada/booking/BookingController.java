package ar.posada.booking;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Reservas del usuario autenticado. */
@RestController
@RequestMapping("/api/bookings")
class BookingController {

    private final BookingService service;

    BookingController(BookingService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    BookingResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody BookingRequest request) {
        return service.create(guestId(jwt), request);
    }

    @GetMapping("/me")
    List<BookingResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return service.list(guestId(jwt));
    }

    @PostMapping("/{id}/cancel")
    BookingResponse cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return service.cancel(guestId(jwt), id);
    }

    /** Red de seguridad: si la base rechaza una superposición, es un conflicto y no un error. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail taken() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "Esa habitación se acaba de ocupar. Probá de nuevo.");
    }

    private static Long guestId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
