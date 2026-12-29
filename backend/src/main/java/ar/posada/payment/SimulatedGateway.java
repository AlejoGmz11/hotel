package ar.posada.payment;

import java.util.List;
import java.util.Optional;

/**
 * Para probar el recorrido en local sin cuenta de Mercado Pago: el "pago" es una pantalla de la
 * propia app donde se aprueba o se rechaza. Solo se activa a propósito y sin token.
 */
class SimulatedGateway implements PaymentGateway {

    @Override
    public String provider() {
        return SIMULATED;
    }

    @Override
    public String createCheckout(CheckoutRequest request) {
        return "/pago-simulado/" + request.bookingId();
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
