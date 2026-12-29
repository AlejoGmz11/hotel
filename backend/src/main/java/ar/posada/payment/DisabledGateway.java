package ar.posada.payment;

import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Sin token ni modo simulado no se puede cobrar: se dice claro en vez de fingir. */
class DisabledGateway implements PaymentGateway {

    @Override
    public String provider() {
        return DISABLED;
    }

    @Override
    public String createCheckout(CheckoutRequest request) {
        throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "El pago en línea no está configurado");
    }

    @Override
    public Optional<ProviderPayment> findPayment(String paymentId) {
        return Optional.empty();
    }

    @Override
    public List<ProviderPayment> findByReference(String reference) {
        return List.of();
    }
}
