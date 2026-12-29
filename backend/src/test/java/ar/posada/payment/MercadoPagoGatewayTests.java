package ar.posada.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** Qué se le manda a Mercado Pago y cómo se lee lo que responde, sin llamarlo de verdad. */
class MercadoPagoGatewayTests {

    private static final PaymentGateway.CheckoutRequest COBRO = new PaymentGateway.CheckoutRequest(7L, "ref-1",
            "Hostería · Doble", new BigDecimal("726000.00"), Instant.parse("2026-01-05T15:30:00Z"));

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

    @Test
    void creaLaPreferenciaEnPesosYConVencimiento() {
        server.expect(requestTo("https://api.mercadopago.com/checkout/preferences"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer token-de-mentira"))
                .andExpect(jsonPath("$.items[0].currency_id").value("ARS"))
                .andExpect(jsonPath("$.items[0].unit_price").value(726000.0))
                .andExpect(jsonPath("$.external_reference").value("ref-1"))
                .andExpect(jsonPath("$.binary_mode").value(true))
                .andExpect(jsonPath("$.expiration_date_to").value("2026-01-05T12:30:00.000-03:00"))
                .andExpect(jsonPath("$.back_urls.success").value("https://posada.test/mis-viajes?reserva=7"))
                .andExpect(jsonPath("$.notification_url").value("https://posada.test/api/payments/webhook"))
                .andRespond(withSuccess("""
                        {"id": "1-abc", "init_point": "https://mercadopago.test/pagar", "otro": 1}
                        """, MediaType.APPLICATION_JSON));

        assertThat(gateway("https://posada.test/").createCheckout(COBRO)).isEqualTo("https://mercadopago.test/pagar");
        server.verify();
    }

    @Test
    void enLocalNoMandaDireccionesQueMercadoPagoRechazaria() {
        server.expect(requestTo("https://api.mercadopago.com/checkout/preferences"))
                .andExpect(jsonPath("$.back_urls").doesNotExist())
                .andExpect(jsonPath("$.notification_url").doesNotExist())
                .andExpect(jsonPath("$.auto_return").doesNotExist())
                .andRespond(withSuccess("{\"init_point\": \"https://mercadopago.test/pagar\"}",
                        MediaType.APPLICATION_JSON));

        gateway("").createCheckout(COBRO);
        server.verify();
    }

    @Test
    void leeUnPagoAprobado() {
        server.expect(requestTo("https://api.mercadopago.com/v1/payments/55"))
                .andRespond(withSuccess("""
                        {"id": 55, "status": "approved", "external_reference": "ref-1",
                         "transaction_amount": 726000, "currency_id": "ARS", "live_mode": false}
                        """, MediaType.APPLICATION_JSON));

        assertThat(gateway("").findPayment("55")).hasValue(new PaymentGateway.ProviderPayment("55",
                PaymentGateway.Status.APPROVED, "ref-1", new BigDecimal("726000"), "ARS"));
    }

    @Test
    void unPagoQueNoExisteNoEsUnError() {
        server.expect(requestTo("https://api.mercadopago.com/v1/payments/99")).andRespond(withResourceNotFound());

        assertThat(gateway("").findPayment("99")).isEmpty();
    }

    @Test
    void buscaLosPagosDeUnaReserva() {
        server.expect(requestTo("https://api.mercadopago.com/v1/payments/search"
                        + "?external_reference=ref-1&sort=date_created&criteria=desc"))
                .andRespond(withSuccess("""
                        {"results": [{"id": 1, "status": "rejected", "external_reference": "ref-1",
                          "transaction_amount": 10, "currency_id": "ARS"}]}
                        """, MediaType.APPLICATION_JSON));

        assertThat(gateway("").findByReference("ref-1"))
                .extracting(PaymentGateway.ProviderPayment::status)
                .containsExactly(PaymentGateway.Status.REJECTED);
    }

    private MercadoPagoGateway gateway(String publicUrl) {
        return new MercadoPagoGateway("token-de-mentira", publicUrl, builder);
    }
}
