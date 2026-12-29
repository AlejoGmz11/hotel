package ar.posada.booking;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Reservas recibidas en los alojamientos del anfitrión autenticado. */
@RestController
class HostBookingController {

    private final HostBookingService service;

    HostBookingController(HostBookingService service) {
        this.service = service;
    }

    @GetMapping("/api/host/bookings")
    HostPanel panel(@AuthenticationPrincipal Jwt jwt) {
        return service.panel(Long.valueOf(jwt.getSubject()));
    }
}
