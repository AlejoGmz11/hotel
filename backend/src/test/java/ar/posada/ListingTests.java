package ar.posada;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class ListingTests {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3};

    private static final String PROPERTY = """
            {"name": "Hostería Arrayanes", "type": "INN", "description": "A 200 m del lago.",
             "city": "Bariloche", "province": "Río Negro", "address": "Av. Bustillo 1200",
             "amenities": ["WIFI", "BREAKFAST"]}
            """;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    private String host;

    @BeforeEach
    void anfitrion() throws Exception {
        host = nuevoAnfitrion();
    }

    @Test
    void elAnfitrionCargaUnBorradorYLoEdita() throws Exception {
        long id = crear();

        como(host, get("/api/host/properties"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].published").value(false))
                .andExpect(jsonPath("$[0].amenities.length()").value(2));

        json(host, put("/api/host/properties/" + id), PROPERTY.replace("Arrayanes", "del Lago"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Hostería del Lago"));
    }

    @Test
    void rechazaDatosInvalidos() throws Exception {
        json(host, post("/api/host/properties"), PROPERTY.replace("\"INN\"", "\"CASTILLO\""))
                .andExpect(status().isBadRequest());
        json(host, post("/api/host/properties"), PROPERTY.replace("Bariloche", " "))
                .andExpect(status().isBadRequest());
        long id = crear();
        json(host, post("/api/host/properties/" + id + "/room-types"), habitacion(0, 1))
                .andExpect(status().isBadRequest());
    }

    @Test
    void otroAnfitrionNoVeNiTocaLoAjeno() throws Exception {
        long id = crear();
        String otro = nuevoAnfitrion();

        como(otro, get("/api/host/properties")).andExpect(jsonPath("$.length()").value(0));
        como(otro, get("/api/host/properties/" + id)).andExpect(status().isNotFound());
        json(otro, put("/api/host/properties/" + id), PROPERTY).andExpect(status().isNotFound());
        json(otro, post("/api/host/properties/" + id + "/room-types"), habitacion(50, 1))
                .andExpect(status().isNotFound());
        subir(otro, id, PNG).andExpect(status().isNotFound());
        como(otro, post("/api/host/properties/" + id + "/publish")).andExpect(status().isNotFound());
    }

    @Test
    void publicarExigeHabitacionYFotoYNoSePuedenQuitarLasUltimas() throws Exception {
        long id = crear();
        String publicar = "/api/host/properties/" + id + "/publish";
        como(host, post(publicar)).andExpect(status().isConflict());

        long roomTypeId = agregarHabitacion(id, 2);
        como(host, post(publicar)).andExpect(status().isConflict());

        long photoId = idDe(subir(host, id, PNG).andExpect(status().isCreated()), "$.photos[0].id");
        como(host, post(publicar)).andExpect(status().isOk()).andExpect(jsonPath("$.published").value(true));

        String unicaHabitacion = "/api/host/properties/" + id + "/room-types/" + roomTypeId;
        String unicaFoto = "/api/host/properties/" + id + "/photos/" + photoId;
        como(host, delete(unicaHabitacion)).andExpect(status().isConflict());
        como(host, delete(unicaFoto)).andExpect(status().isConflict());

        como(host, delete(publicar)).andExpect(jsonPath("$.published").value(false));
        como(host, delete(unicaHabitacion)).andExpect(jsonPath("$.roomTypes.length()").value(0));
        como(host, delete(unicaFoto)).andExpect(jsonPath("$.photos.length()").value(0));
    }

    @Test
    void cambiarLaCantidadDesactivaHabitacionesSinBorrarlas() throws Exception {
        long id = crear();
        long roomTypeId = agregarHabitacion(id, 3);
        String path = "/api/host/properties/" + id + "/room-types/" + roomTypeId;

        json(host, put(path), habitacion(90, 1)).andExpect(jsonPath("$.roomTypes[0].rooms").value(1));
        assertThat(contarHabitaciones(roomTypeId)).isEqualTo(3);

        json(host, put(path), habitacion(90, 4)).andExpect(jsonPath("$.roomTypes[0].rooms").value(4));
        assertThat(contarHabitaciones(roomTypeId)).isEqualTo(4);
    }

    @Test
    void laFotoSubidaSeVeSinSesionYDesapareceAlBorrarla() throws Exception {
        long id = crear();
        String respuesta = subir(host, id, PNG).andReturn().getResponse().getContentAsString();
        String url = JsonPath.read(respuesta, "$.photos[0].url");
        int photoId = JsonPath.read(respuesta, "$.photos[0].id");

        mockMvc.perform(get(url))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(content().bytes(PNG));

        como(host, delete("/api/host/properties/" + id + "/photos/" + photoId)).andExpect(status().isOk());

        mockMvc.perform(get(url)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/photos/application.yml")).andExpect(status().isNotFound());
    }

    @Test
    void soloAdmiteImagenesYHastaDiez() throws Exception {
        long id = crear();

        subir(host, id, "<svg onload=alert(1)>".getBytes()).andExpect(status().isBadRequest());
        for (int i = 0; i < 10; i++) {
            subir(host, id, PNG).andExpect(status().isCreated());
        }
        subir(host, id, PNG).andExpect(status().isConflict());
    }

    private String nuevoAnfitrion() throws Exception {
        String body = """
                {"name": "Ana", "email": "%s@prueba.test", "password": "%s", "host": true}
                """.formatted(UUID.randomUUID(), UUID.randomUUID());
        String response = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.accessToken");
    }

    private ResultActions como(String token, AbstractMockHttpServletRequestBuilder<?> request) throws Exception {
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private ResultActions json(String token, AbstractMockHttpServletRequestBuilder<?> request, String body)
            throws Exception {
        return como(token, request.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions subir(String token, long id, byte[] bytes) throws Exception {
        // El nombre y el tipo declarados mienten a propósito: manda el contenido.
        return como(token, multipart("/api/host/properties/" + id + "/photos")
                .file(new MockMultipartFile("file", "foto.png", "image/png", bytes)));
    }

    private long crear() throws Exception {
        return idDe(json(host, post("/api/host/properties"), PROPERTY).andExpect(status().isCreated()), "$.id");
    }

    private long agregarHabitacion(long id, int cantidad) throws Exception {
        return idDe(json(host, post("/api/host/properties/" + id + "/room-types"), habitacion(78, cantidad))
                .andExpect(status().isCreated()), "$.roomTypes[0].id");
    }

    private static String habitacion(int precio, int cantidad) {
        return """
                {"name": "Doble", "capacity": 2, "pricePerNight": %d, "rooms": %d}
                """.formatted(precio, cantidad);
    }

    private static long idDe(ResultActions actions, String path) throws Exception {
        Number id = JsonPath.read(actions.andReturn().getResponse().getContentAsString(), path);
        return id.longValue();
    }

    private int contarHabitaciones(long roomTypeId) {
        return jdbc.queryForObject("SELECT count(*) FROM room WHERE room_type_id = ?", Integer.class, roomTypeId);
    }
}
