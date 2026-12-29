package ar.posada.payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Lo que la app le pide a quien cobra. */
public interface PaymentGateway {

    String MERCADO_PAGO = "MERCADO_PAGO";
    String SIMULATED = "SIMULATED";
    String DISABLED = "DISABLED";

    record CheckoutRequest(Long bookingId, String reference, String title, BigDecimal amount, Instant expiresAt) {
    }

    /** @param reference la que se mandó al crear el cobro */
    record ProviderPayment(String id, Status status, String reference, BigDecimal amount, String currency) {
    }

    enum Status {
        PENDING,
        APPROVED,
        REJECTED,
        REFUNDED
    }

    String provider();

    /** @return la dirección adonde hay que mandar al huésped para que pague */
    String createCheckout(CheckoutRequest request);

    Optional<ProviderPayment> findPayment(String paymentId);

    List<ProviderPayment> findByReference(String reference);
}
