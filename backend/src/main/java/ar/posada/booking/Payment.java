package ar.posada.booking;

import ar.posada.payment.PaymentGateway;
import ar.posada.payment.PaymentGateway.ProviderPayment;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

/** Un intento de pago informado por el proveedor. */
@Entity
@Table(name = "payment")
class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long bookingId;
    private String provider;
    private String externalId;

    @Enumerated(EnumType.STRING)
    private PaymentGateway.Status status;

    private BigDecimal amount;
    private String currency;
    private Instant createdAt;
    private Instant updatedAt;

    protected Payment() {
    }

    Payment(Long bookingId, String provider, String externalId) {
        this.bookingId = bookingId;
        this.provider = provider;
        this.externalId = externalId;
        this.createdAt = Instant.now();
    }

    void update(ProviderPayment reported) {
        status = reported.status();
        amount = reported.amount();
        currency = reported.currency();
        updatedAt = Instant.now();
    }
}
