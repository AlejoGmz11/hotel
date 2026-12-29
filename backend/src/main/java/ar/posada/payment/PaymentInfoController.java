package ar.posada.payment;

import java.math.BigDecimal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Lo que la pantalla de pago necesita avisar antes de mandar a pagar. */
@RestController
class PaymentInfoController {

    record Info(String provider, BigDecimal arsPerUsd, long holdMinutes) {
    }

    private final Info info;

    PaymentInfoController(PaymentGateway gateway, PaymentProperties properties) {
        this.info = new Info(gateway.provider(), properties.arsPerUsd(), properties.hold().toMinutes());
    }

    @GetMapping("/api/payments/info")
    Info info() {
        return info;
    }
}
