package ar.posada.payment;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

/**
 * Checkout Pro: se crea una preferencia y el huésped paga en el sitio de Mercado Pago. La app
 * nunca ve los datos de la tarjeta. Con las credenciales de prueba no se mueve dinero.
 */
class MercadoPagoGateway implements PaymentGateway {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSXXX");
    private static final ZoneOffset ARGENTINA = ZoneOffset.ofHours(-3);

    private record Preference(@JsonProperty("init_point") String initPoint) {
    }

    private record Payment(Long id, String status, @JsonProperty("external_reference") String reference,
            @JsonProperty("transaction_amount") BigDecimal amount,
            @JsonProperty("currency_id") String currency) {

        ProviderPayment toProviderPayment() {
            return new ProviderPayment(String.valueOf(id), MercadoPagoGateway.status(status), reference, amount, currency);
        }
    }

    private record Search(List<Payment> results) {
    }

    private final RestClient client;
    private final String publicUrl;

    MercadoPagoGateway(String accessToken, String publicUrl, RestClient.Builder builder) {
        this.client = builder.baseUrl("https://api.mercadopago.com")
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .build();
        this.publicUrl = publicUrl.replaceAll("/+$", "");
    }

    @Override
    public String provider() {
        return MERCADO_PAGO;
    }

    @Override
    public String createCheckout(CheckoutRequest request) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("items", List.of(Map.of("id", request.reference(), "title", request.title(), "quantity", 1,
                "currency_id", "ARS", "unit_price", request.amount())));
        body.put("external_reference", request.reference());
        // Sin estados intermedios: se aprueba o se rechaza en el momento, como pide una reserva.
        body.put("binary_mode", true);
        // El link vence junto con la reserva de la habitación.
        body.put("expires", true);
        body.put("expiration_date_to", DATE.format(request.expiresAt().atOffset(ARGENTINA)));
        // Mercado Pago solo acepta direcciones https para volver y para avisar.
        if (publicUrl.startsWith("https://")) {
            String back = publicUrl + "/mis-viajes?reserva=" + request.bookingId();
            body.put("back_urls", Map.of("success", back, "pending", back, "failure", back));
            body.put("auto_return", "approved");
            body.put("notification_url", publicUrl + "/api/payments/webhook");
        }
        return client.post().uri("/checkout/preferences")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(Preference.class)
                .initPoint();
    }

    @Override
    public Optional<ProviderPayment> findPayment(String paymentId) {
        try {
            Payment payment = client.get().uri("/v1/payments/{id}", paymentId).retrieve().body(Payment.class);
            return Optional.ofNullable(payment).map(Payment::toProviderPayment);
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        }
    }

    @Override
    public List<ProviderPayment> findByReference(String reference) {
        Search search = client.get()
                .uri("/v1/payments/search?external_reference={reference}&sort=date_created&criteria=desc", reference)
                .retrieve()
                .body(Search.class);
        return search == null || search.results() == null
                ? List.of()
                : search.results().stream().map(Payment::toProviderPayment).toList();
    }

    private static Status status(String value) {
        return switch (String.valueOf(value)) {
            case "approved" -> Status.APPROVED;
            case "refunded", "charged_back" -> Status.REFUNDED;
            case "rejected", "cancelled" -> Status.REJECTED;
            default -> Status.PENDING;
        };
    }
}
