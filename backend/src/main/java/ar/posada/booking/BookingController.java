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
import org.springframework.web.client.RestClientException;

/** Reservas del usuario autenticado. */
@RestController
@RequestMapping("/api/bookings")
class BookingController {

    record PaymentLink(String url) {
    }

    record Simulation(boolean approve) {
    }

    private final BookingService service;
    private final BookingPayments payments;

    BookingController(BookingService service, BookingPayments payments) {
        this.service = service;
        this.payments = payments;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    BookingResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody BookingRequest request) {
        payments.settleOverdue(request.roomTypeId());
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

    @PostMapping("/{id}/review")
    @ResponseStatus(HttpStatus.CREATED)
    BookingResponse review(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
            @Valid @RequestBody ReviewRequest request) {
        return service.review(guestId(jwt), id, request);
    }

    @PostMapping("/{id}/payment")
    PaymentLink pay(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return new PaymentLink(payments.checkoutUrl(guestId(jwt), id));
    }

    @PostMapping("/{id}/payment/check")
    BookingResponse check(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        payments.check(guestId(jwt), id);
        return service.get(guestId(jwt), id);
    }

    /** Solo existe con los pagos simulados; con Mercado Pago responde 404. */
    @PostMapping("/{id}/payment/simulate")
    BookingResponse simulate(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
            @RequestBody Simulation simulation) {
        payments.simulate(guestId(jwt), id, simulation.approve());
        return service.get(guestId(jwt), id);
    }

    @ExceptionHandler(RestClientException.class)
    ProblemDetail providerUnavailable() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY,
                "No pudimos comunicarnos con Mercado Pago. Probá de nuevo en un momento.");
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
