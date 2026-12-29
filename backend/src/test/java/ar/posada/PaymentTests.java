package ar.posada;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ar.posada.payment.PaymentGateway;
import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** El recorrido del pago contra un proveedor de mentira, con la revisión periódica activa. */
@SpringBootTest(properties = "app.payments.check-every=200ms")
@AutoConfigureMockMvc
@Import({TestcontainersConfig.class, PaymentTests.Proveedor.class})
class PaymentTests {

    @TestConfiguration
    static class Proveedor {
        @Bean
        @Primary
        ProveedorDeMentira proveedorDeMentira() {
            return new ProveedorDeMentira();
        }
    }

    static class ProveedorDeMentira implements PaymentGateway {
        final Map<String, ProviderPayment> pagos = new ConcurrentHashMap<>();

        @Override
        public String provider() {
            return MERCADO_PAGO;
        }

        @Override
        public String createCheckout(CheckoutRequest request) {
            return "https://pagos.prueba/" + request.reference() + "/" + UUID.randomUUID();
        }

        @Override
        public Optional<ProviderPayment> findPayment(String paymentId) {
            return Optional.ofNullable(pagos.get(paymentId));
        }

        @Override
        public List<ProviderPayment> findByReference(String reference) {
            return pagos.values().stream().filter(pago -> pago.reference().equals(reference)).toList();
        }
    }

    private static long siguientePago = 1000;

    private final LocalDate llegada = LocalDate.now(ZoneId.of("America/Argentina/Buenos_Aires")).plusDays(30);

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ProveedorDeMentira proveedor;

    private TestApi api;
    private String huesped;
    private TestApi.Published lugar;

    @BeforeEach
    void preparar() throws Exception {
        api = new TestApi(mockMvc);
        huesped = api.register(false);
        lugar = api.publish(api.register(true), TestApi.city(), "INN", 2, 112, 1);
    }

    @Test
    void elAvisoFirmadoConfirmaLaReservaUnaSolaVez() throws Exception {
        long id = reservar(huesped);
        String pago = pagar(id, PaymentGateway.Status.APPROVED, "726000.00");

        avisar(pago).andExpect(status().isOk());
        avisar(pago).andExpect(status().isOk());

        estado(huesped, "CONFIRMED").andExpect(jsonPath("$[0].refundPending").value(false));
        assertThat(jdbc.queryForObject("select count(*) from payment where booking_id = ?", Integer.class, id))
                .isEqualTo(1);
    }

    @Test
    void sinUnaFirmaValidaNoPasaNada() throws Exception {
        long id = reservar(huesped);
        String pago = pagar(id, PaymentGateway.Status.APPROVED, "726000.00");

        mockMvc.perform(post("/api/payments/webhook").param("data.id", pago).param("type", "payment"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/payments/webhook").param("data.id", pago).param("type", "payment")
                        .header("x-request-id", "r1")
                        .header("x-signature", "ts=1,v1=" + firmar("otra-clave", "id:" + pago + ";request-id:r1;ts:1;")))
                .andExpect(status().isUnauthorized());

        estado(huesped, "PENDING_PAYMENT");
    }

    @Test
    void unPagoRechazadoOIncompletoNoConfirma() throws Exception {
        long id = reservar(huesped);

        avisar(pagar(id, PaymentGateway.Status.REJECTED, "726000.00")).andExpect(status().isOk());
        avisar(pagar(id, PaymentGateway.Status.APPROVED, "1.00")).andExpect(status().isOk());

        estado(huesped, "PENDING_PAYMENT");
    }

    @Test
    void confirmaAunqueElAvisoNoLlegue() throws Exception {
        long id = reservar(huesped);
        String link = link(huesped, id);
        // Pedirlo de nuevo devuelve el mismo link, no crea otro cobro.
        assertThat(link(huesped, id)).isEqualTo(link);

        pagar(id, PaymentGateway.Status.APPROVED, "726000.00");

        esperar(id, "CONFIRMED");
    }

    @Test
    void aLosQuinceMinutosSinPagarVenceYLiberaLaHabitacion() throws Exception {
        long id = reservar(huesped);
        vencer(id);

        esperar(id, "EXPIRED");

        como(huesped, post("/api/bookings/" + id + "/payment")).andExpect(status().isConflict());
        reservar(api.register(false));
    }

    @Test
    void unPagoIlegibleNoFrenaLaRevisionDeLasDemas() throws Exception {
        long rota = reservar(huesped);
        link(huesped, rota);
        String referencia = jdbc.queryForObject("select payment_reference from booking where id = ?", String.class,
                rota);
        proveedor.pagos.put("roto", new PaymentGateway.ProviderPayment("roto", PaymentGateway.Status.APPROVED,
                referencia, null, null));
        lugar = api.publish(api.register(true), TestApi.city(), "INN", 2, 112, 1);
        long sana = reservar(huesped);
        vencer(sana);

        esperar(sana, "EXPIRED");
    }

    @Test
    void unPagoTardioConfirmaSiTodaviaHayLugar() throws Exception {
        long id = reservar(huesped);
        vencer(id);
        esperar(id, "EXPIRED");

        avisar(pagar(id, PaymentGateway.Status.APPROVED, "726000.00")).andExpect(status().isOk());

        estado(huesped, "CONFIRMED");
    }

    @Test
    void unPagoTardioSinLugarQuedaParaReintegrar() throws Exception {
        long id = reservar(huesped);
        vencer(id);
        esperar(id, "EXPIRED");
        reservar(api.register(false));

        avisar(pagar(id, PaymentGateway.Status.APPROVED, "726000.00")).andExpect(status().isOk());

        estado(huesped, "EXPIRED").andExpect(jsonPath("$[0].refundPending").value(true));
    }

    @Test
    void nadiePuedePagarNiSimularLaReservaDeOtro() throws Exception {
        long id = reservar(huesped);
        String otro = api.register(false);

        como(otro, post("/api/bookings/" + id + "/payment")).andExpect(status().isNotFound());
        como(otro, post("/api/bookings/" + id + "/payment/check")).andExpect(status().isNotFound());
        // Con un proveedor real, simular no existe.
        como(huesped, post("/api/bookings/" + id + "/payment/simulate")
                .contentType(MediaType.APPLICATION_JSON).content("{\"approve\": true}"))
                .andExpect(status().isNotFound());
    }

    private long reservar(String token) throws Exception {
        String body = """
                {"roomTypeId": %d, "checkIn": "%s", "checkOut": "%s", "guests": 2,
                 "guestName": "Bruno Prueba", "phone": "+54 351 555-0000"}
                """.formatted(lugar.roomTypeId(), llegada, llegada.plusDays(4));
        String response = como(token, post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(response, "$.id");
        return id.longValue();
    }

    private String link(String token, long id) throws Exception {
        return JsonPath.read(como(token, post("/api/bookings/" + id + "/payment"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.url");
    }

    /** Lo que el proveedor sabría después de que alguien pague. */
    private String pagar(long bookingId, PaymentGateway.Status estado, String importe) {
        String referencia = jdbc.queryForObject("select payment_reference from booking where id = ?", String.class,
                bookingId);
        String id = String.valueOf(siguientePago++);
        proveedor.pagos.put(id,
                new PaymentGateway.ProviderPayment(id, estado, referencia, new BigDecimal(importe), "ARS"));
        return id;
    }

    private ResultActions avisar(String paymentId) throws Exception {
        String manifest = "id:" + paymentId + ";request-id:pedido-1;ts:1700000000;";
        return mockMvc.perform(post("/api/payments/webhook")
                .param("data.id", paymentId).param("type", "payment")
                .header("x-request-id", "pedido-1")
                .header("x-signature", "ts=1700000000,v1=" + firmar("clave-de-prueba-del-webhook", manifest)));
    }

    private static String firmar(String clave, String texto) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(clave.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(texto.getBytes(StandardCharsets.UTF_8)));
    }

    private void vencer(long id) {
        jdbc.update("update booking set expires_at = now() - interval '1 minute' where id = ?", id);
    }

    private void esperar(long id, String estado) throws InterruptedException {
        String actual = null;
        for (int i = 0; i < 100; i++) {
            actual = jdbc.queryForObject("select status from booking where id = ?", String.class, id);
            if (estado.equals(actual)) {
                return;
            }
            Thread.sleep(100);
        }
        assertThat(actual).isEqualTo(estado);
    }

    private ResultActions estado(String token, String estado) throws Exception {
        return como(token, get("/api/bookings/me")).andExpect(jsonPath("$[0].status").value(estado));
    }

    private ResultActions como(String token,
            org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder<?> request)
            throws Exception {
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }
}
