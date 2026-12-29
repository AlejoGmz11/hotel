package ar.posada;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class BookingTests {

    private final LocalDate llegada = LocalDate.now(ZoneId.of("America/Argentina/Buenos_Aires")).plusDays(30);
    private final LocalDate salida = llegada.plusDays(4);

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    private TestApi api;
    private String host;
    private String huesped;
    private String ciudad;
    private TestApi.Published lugar;

    /** Un alojamiento con una sola habitación a US$ 112 la noche. */
    @BeforeEach
    void preparar() throws Exception {
        api = new TestApi(mockMvc);
        host = api.register(true);
        huesped = api.register(false);
        ciudad = TestApi.city();
        lugar = api.publish(host, ciudad, "INN", 2, 112, 1);
    }

    @Test
    void reservaCongelandoElPrecioYLaMuestraEnMisViajes() throws Exception {
        reservar(huesped, llegada, salida)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.nights").value(4))
                .andExpect(jsonPath("$.total").value(484.0));

        // El anfitrión sube la tarifa: lo ya reservado no cambia.
        como(host, put("/api/host/properties/" + lugar.id() + "/room-types/" + lugar.roomTypeId())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "Doble", "capacity": 2, "pricePerNight": 200, "rooms": 1}
                        """))
                .andExpect(status().isOk());

        como(huesped, get("/api/bookings/me"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].pricePerNight").value(112.0))
                .andExpect(jsonPath("$[0].total").value(484.0))
                .andExpect(jsonPath("$[0].address").value("Calle Secreta 123"))
                .andExpect(jsonPath("$[0].coverUrl").isNotEmpty())
                .andExpect(jsonPath("$[0].cancellableUntil").value(llegada.minusDays(7).toString()));
    }

    @Test
    void siMuchosReservanALaVezSoloEntraUno() throws Exception {
        int intentos = 8;
        List<String> huespedes = new ArrayList<>();
        for (int i = 0; i < intentos; i++) {
            huespedes.add(api.register(false));
        }
        CountDownLatch largada = new CountDownLatch(1);
        List<Integer> respuestas = new ArrayList<>();

        try (var hilos = Executors.newFixedThreadPool(intentos)) {
            List<Future<Integer>> pendientes = new ArrayList<>();
            for (String cada : huespedes) {
                Callable<Integer> intento = () -> {
                    largada.await();
                    return reservar(cada, llegada, salida).andReturn().getResponse().getStatus();
                };
                pendientes.add(hilos.submit(intento));
            }
            largada.countDown();
            for (Future<Integer> pendiente : pendientes) {
                respuestas.add(pendiente.get());
            }
        }

        assertThat(Collections.frequency(respuestas, 201)).isEqualTo(1);
        assertThat(Collections.frequency(respuestas, 409)).isEqualTo(intentos - 1);
    }

    @Test
    void laBaseRechazaLaSuperposicionAunqueNoPaseLaAplicacion() throws Exception {
        reservar(huesped, llegada, salida).andExpect(status().isCreated());
        String copiar = """
                INSERT INTO booking (room_id, guest_id, check_in, check_out, guests, guest_name, phone,
                    price_per_night, service_fee, total, status, created_at)
                SELECT room_id, guest_id, check_in + ?, check_out + ?, guests, guest_name, phone,
                    price_per_night, service_fee, total, status, created_at
                FROM booking WHERE room_id IN (SELECT id FROM room WHERE room_type_id = ?)
                """;

        assertThatThrownBy(() -> jdbc.update(copiar, 2, 2, lugar.roomTypeId()))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("booking_no_overlap");
        // Entrar el día en que sale el anterior no es superponerse.
        assertThat(jdbc.update(copiar, 4, 4, lugar.roomTypeId())).isEqualTo(1);
    }

    @Test
    void loReservadoDejaDeEstarDisponibleSalvoElDiaDeSalida() throws Exception {
        reservar(huesped, llegada, salida).andExpect(status().isCreated());

        buscar(llegada.plusDays(1), llegada.plusDays(2)).andExpect(jsonPath("$.totalItems").value(0));
        buscar(salida, salida.plusDays(2)).andExpect(jsonPath("$.totalItems").value(1));
        mockMvc.perform(get("/api/properties/" + lugar.id())
                        .param("checkIn", llegada.toString())
                        .param("checkOut", salida.toString()))
                .andExpect(jsonPath("$.rooms[0].available").value(0));
        reservar(api.register(false), llegada.minusDays(2), llegada).andExpect(status().isCreated());
        reservar(api.register(false), llegada.minusDays(1), llegada.plusDays(1))
                .andExpect(status().isConflict());
    }

    @Test
    void cancelarLiberaLaHabitacionYSoloLoHaceSuDueno() throws Exception {
        long id = idDe(reservar(huesped, llegada, salida));
        String cancelar = "/api/bookings/" + id + "/cancel";
        String otro = api.register(false);

        como(otro, post(cancelar)).andExpect(status().isNotFound());
        como(otro, get("/api/bookings/me")).andExpect(jsonPath("$.length()").value(0));
        como(huesped, post(cancelar))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        como(huesped, post(cancelar)).andExpect(status().isConflict());
        reservar(otro, llegada, salida).andExpect(status().isCreated());
    }

    @Test
    void conMenosDeSieteDiasYaNoSePuedeCancelar() throws Exception {
        LocalDate pronto = llegada.minusDays(27);
        long id = idDe(reservar(huesped, pronto, pronto.plusDays(2)));

        como(huesped, post("/api/bookings/" + id + "/cancel")).andExpect(status().isConflict());
    }

    @Test
    void rechazaLoQueNoSePuedeReservar() throws Exception {
        mockMvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                        .content(pedido(llegada, salida, 2)))
                .andExpect(status().isUnauthorized());
        reservar(huesped, llegada.minusDays(60), llegada).andExpect(status().isBadRequest());
        reservar(huesped, salida, llegada).andExpect(status().isBadRequest());
        como(huesped, post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                .content(pedido(llegada, salida, 3)))
                .andExpect(status().isConflict());

        como(host, delete("/api/host/properties/" + lugar.id() + "/publish")).andExpect(status().isOk());
        reservar(huesped, llegada, salida).andExpect(status().isNotFound());
    }

    @Test
    void unaHabitacionConReservasNoSePuedeQuitar() throws Exception {
        reservar(huesped, llegada, salida).andExpect(status().isCreated());
        como(host, delete("/api/host/properties/" + lugar.id() + "/publish")).andExpect(status().isOk());

        como(host, delete("/api/host/properties/" + lugar.id() + "/room-types/" + lugar.roomTypeId()))
                .andExpect(status().isConflict());
    }

    private ResultActions reservar(String token, LocalDate desde, LocalDate hasta) throws Exception {
        return como(token, post("/api/bookings").contentType(MediaType.APPLICATION_JSON)
                .content(pedido(desde, hasta, 2)));
    }

    private String pedido(LocalDate desde, LocalDate hasta, int personas) {
        return """
                {"roomTypeId": %d, "checkIn": "%s", "checkOut": "%s", "guests": %d,
                 "guestName": "Bruno Prueba", "phone": "+54 351 555-0000"}
                """.formatted(lugar.roomTypeId(), desde, hasta, personas);
    }

    private ResultActions como(String token,
            org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder<?> request)
            throws Exception {
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private ResultActions buscar(LocalDate desde, LocalDate hasta) throws Exception {
        return mockMvc.perform(get("/api/properties").param("city", ciudad)
                .param("checkIn", desde.toString()).param("checkOut", hasta.toString()));
    }

    private static long idDe(ResultActions actions) throws Exception {
        Number id = JsonPath.read(actions.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }
}
