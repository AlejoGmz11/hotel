package ar.posada;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;

/** Las reservas recibidas: cada anfitrión ve solo las suyas. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class HostPanelTests {

    private static final String PANEL = "/api/host/bookings";

    private final LocalDate hoy = LocalDate.now(ZoneId.of("America/Argentina/Buenos_Aires"));

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    private TestApi api;
    private String host;
    private String huesped;
    private TestApi.Published lugar;

    /** Una sola habitación a US$ 100 la noche. */
    @BeforeEach
    void preparar() throws Exception {
        api = new TestApi(mockMvc);
        host = api.register(true);
        huesped = api.register(false);
        lugar = api.publish(host, TestApi.city(), "INN", 2, 100, 1);
    }

    @Test
    void cadaAnfitrionVeSoloLasReservasDeSusAlojamientos() throws Exception {
        long id = reservar(huesped, hoy, hoy.plusDays(3));
        pagar(huesped, id);
        String otro = api.register(true);
        api.publish(otro, TestApi.city(), "INN", 2, 100, 1);

        como(host, get(PANEL)).andExpect(status().isOk())
                .andExpect(jsonPath("$.bookings.length()").value(1))
                .andExpect(jsonPath("$.bookings[0].id").value(id))
                .andExpect(jsonPath("$.bookings[0].guestName").value("Bruno Prueba"));
        como(otro, get(PANEL))
                .andExpect(jsonPath("$.bookings.length()").value(0))
                .andExpect(jsonPath("$.summary.monthIncome").value(0))
                .andExpect(jsonPath("$.summary.occupancy").value(0))
                .andExpect(jsonPath("$.summary.newBookings").value(0));
        como(huesped, get(PANEL)).andExpect(status().isForbidden());
        mockMvc.perform(get(PANEL)).andExpect(status().isUnauthorized());
    }

    @Test
    void elTelefonoSeVeSoloMientrasSeEsperaAlHuesped() throws Exception {
        long id = reservar(huesped, hoy, hoy.plusDays(3));
        como(host, get(PANEL))
                .andExpect(jsonPath("$.bookings[0].status").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.bookings[0].phone").isEmpty());

        pagar(huesped, id);
        como(host, get(PANEL))
                .andExpect(jsonPath("$.bookings[0].status").value("CONFIRMED"))
                .andExpect(jsonPath("$.bookings[0].phone").value("+54 351 555-0000"));

        jdbc.update("update booking set check_in = check_in - 10, check_out = check_out - 10 where id = ?", id);
        como(host, get(PANEL))
                .andExpect(jsonPath("$.bookings[0].status").value("COMPLETED"))
                .andExpect(jsonPath("$.bookings[0].phone").isEmpty());
    }

    @Test
    void losIngresosCuentanSoloLoPagadoYVigente() throws Exception {
        long id = reservar(huesped, hoy, hoy.plusDays(3));
        como(host, get(PANEL)).andExpect(jsonPath("$.summary.monthIncome").value(0));

        pagar(huesped, id);
        // 3 noches a US$ 100, sin el cargo por servicio; 3 de las próximas 30 noches.
        como(host, get(PANEL))
                .andExpect(jsonPath("$.summary.monthIncome").value(300.0))
                .andExpect(jsonPath("$.summary.occupancy").value(10))
                .andExpect(jsonPath("$.summary.newBookings").value(1));

        jdbc.update("update payment set status = 'REFUNDED' where booking_id = ?", id);
        como(host, get(PANEL)).andExpect(jsonPath("$.summary.monthIncome").value(0));

        jdbc.update("update payment set status = 'APPROVED' where booking_id = ?", id);
        jdbc.update("update booking set status = 'CANCELLED' where id = ?", id);
        como(host, get(PANEL))
                .andExpect(jsonPath("$.summary.monthIncome").value(0))
                .andExpect(jsonPath("$.summary.occupancy").value(0))
                .andExpect(jsonPath("$.summary.newBookings").value(0))
                .andExpect(jsonPath("$.bookings[0].status").value("CANCELLED"));
    }

    @Test
    void loQueVencioSinPagarseNoAparece() throws Exception {
        long id = reservar(huesped, hoy, hoy.plusDays(3));
        jdbc.update("update booking set expires_at = now() - interval '1 minute' where id = ?", id);

        como(host, get(PANEL)).andExpect(jsonPath("$.bookings.length()").value(0));
    }

    private long reservar(String token, LocalDate desde, LocalDate hasta) throws Exception {
        String body = """
                {"roomTypeId": %d, "checkIn": "%s", "checkOut": "%s", "guests": 2,
                 "guestName": "Bruno Prueba", "phone": "+54 351 555-0000"}
                """.formatted(lugar.roomTypeId(), desde, hasta);
        Number id = JsonPath.read(como(token, post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                .content(body)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(),
                "$.id");
        return id.longValue();
    }

    private void pagar(String token, long id) throws Exception {
        como(token, post("/api/bookings/" + id + "/payment/simulate")
                .contentType(MediaType.APPLICATION_JSON).content("{\"approve\": true}"))
                .andExpect(status().isOk());
    }

    private ResultActions como(String token, AbstractMockHttpServletRequestBuilder<?> request) throws Exception {
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }
}
