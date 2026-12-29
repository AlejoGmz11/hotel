package ar.posada;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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

/** Reseñas, favoritos y ubicación en el mapa. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class ExtrasTests {

    private final LocalDate hoy = LocalDate.now(ZoneId.of("America/Argentina/Buenos_Aires"));

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    private TestApi api;
    private String host;
    private String huesped;
    private String ciudad;
    private TestApi.Published lugar;

    @BeforeEach
    void preparar() throws Exception {
        api = new TestApi(mockMvc);
        host = api.register(true);
        huesped = api.register(false);
        ciudad = TestApi.city();
        lugar = api.publish(host, ciudad, "INN", 2, 100, 1);
    }

    @Test
    void laResenaDeUnaEstadiaTerminadaSeVeEnElAlojamiento() throws Exception {
        long id = estadiaTerminada(huesped);
        como(huesped, get("/api/bookings/me")).andExpect(jsonPath("$[0].reviewable").value(true));

        resenar(huesped, id, 4, "Muy lindo lugar").andExpect(status().isCreated())
                .andExpect(jsonPath("$.reviewable").value(false));
        resenar(huesped, id, 1, "Otra vez").andExpect(status().isConflict());

        mockMvc.perform(get("/api/properties/" + lugar.id()))
                .andExpect(jsonPath("$.rating.average").value(4.0))
                .andExpect(jsonPath("$.rating.count").value(1))
                .andExpect(jsonPath("$.reviews[0].author").value("Ana"))
                .andExpect(jsonPath("$.reviews[0].comment").value("Muy lindo lugar"));
        mockMvc.perform(get("/api/properties").param("city", ciudad))
                .andExpect(jsonPath("$.items[0].rating.average").value(4.0));
        como(host, get("/api/host/bookings")).andExpect(jsonPath("$.summary.rating").value(4.0));
    }

    @Test
    void soloResenaQuienSeAlojoYDespuesDeSalir() throws Exception {
        long pendiente = reservar(huesped, hoy.plusDays(20), hoy.plusDays(22));
        resenar(huesped, pendiente, 5, "Todavía no fui").andExpect(status().isConflict());

        long terminada = estadiaTerminada(huesped);
        resenar(api.register(false), terminada, 1, "No es mía").andExpect(status().isNotFound());
        resenar(huesped, terminada, 6, "Fuera de rango").andExpect(status().isBadRequest());
        resenar(huesped, terminada, 5, "  ").andExpect(status().isBadRequest());
    }

    @Test
    void elAnfitrionNoPuedeResenarseASiMismo() throws Exception {
        long id = estadiaTerminada(host);

        resenar(host, id, 5, "Soy lo más").andExpect(status().isConflict());
    }

    @Test
    void losFavoritosSonDeCadaUnoYNoSeRepiten() throws Exception {
        String favorito = "/api/favorites/" + lugar.id();
        como(huesped, put(favorito)).andExpect(status().isNoContent());
        como(huesped, put(favorito)).andExpect(status().isNoContent());

        como(huesped, get("/api/favorites"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].fromPrice").value(100.0));
        como(api.register(false), get("/api/favorites")).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/favorites")).andExpect(status().isUnauthorized());
        como(huesped, put("/api/favorites/999999999")).andExpect(status().isNotFound());

        // Lo que se despublica deja de verse.
        como(host, delete("/api/host/properties/" + lugar.id() + "/publish")).andExpect(status().isOk());
        como(huesped, get("/api/favorites")).andExpect(jsonPath("$.length()").value(0));
        como(host, post("/api/host/properties/" + lugar.id() + "/publish")).andExpect(status().isOk());

        como(huesped, delete(favorito)).andExpect(status().isNoContent());
        como(huesped, get("/api/favorites")).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void laUbicacionPublicaEsAproximada() throws Exception {
        ubicar("-41.13352", "-71.31024").andExpect(status().isOk())
                .andExpect(jsonPath("$.latitude").value(-41.13352));

        mockMvc.perform(get("/api/properties/" + lugar.id()))
                .andExpect(jsonPath("$.location.latitude").value(-41.13))
                .andExpect(jsonPath("$.location.longitude").value(-71.31))
                .andExpect(jsonPath("$.address").doesNotExist());
        ubicar("-41.1", "null").andExpect(status().isBadRequest());
        ubicar("-95", "10").andExpect(status().isBadRequest());
        ubicar("null", "null").andExpect(status().isOk());
        mockMvc.perform(get("/api/properties").param("city", ciudad))
                .andExpect(jsonPath("$.items[0].location").isEmpty());
    }

    private ResultActions ubicar(String latitud, String longitud) throws Exception {
        return como(host, put("/api/host/properties/" + lugar.id()).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "Hostería", "type": "INN", "description": "Linda.", "city": "%s",
                         "province": "Provincia", "address": "Calle Secreta 123", "amenities": [],
                         "latitude": %s, "longitude": %s}
                        """.formatted(ciudad, latitud, longitud)));
    }

    private long estadiaTerminada(String token) throws Exception {
        long id = reservar(token, hoy, hoy.plusDays(2));
        pagar(token, id);
        jdbc.update("update booking set check_in = check_in - 10, check_out = check_out - 10 where id = ?", id);
        return id;
    }

    private ResultActions resenar(String token, long id, int puntaje, String comentario) throws Exception {
        return como(token, post("/api/bookings/" + id + "/review").contentType(MediaType.APPLICATION_JSON)
                .content("{\"rating\": %d, \"comment\": \"%s\"}".formatted(puntaje, comentario)));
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
