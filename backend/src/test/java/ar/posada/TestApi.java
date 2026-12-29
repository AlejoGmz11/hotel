package ar.posada;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

/** Atajos para preparar datos a través de la API. */
class TestApi {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3};

    private final MockMvc mockMvc;

    TestApi(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    /** Registra una cuenta y devuelve su access token. */
    String register(boolean host) throws Exception {
        String body = """
                {"name": "Ana", "email": "%s@prueba.test", "password": "%s", "host": %s}
                """.formatted(UUID.randomUUID(), UUID.randomUUID(), host);
        String response = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.accessToken");
    }

    /** Publica un alojamiento con un tipo de habitación y una foto. */
    Published publish(String host, String city, String type, int capacity, int price, int rooms,
            String... amenities) throws Exception {
        String quoted = amenities.length == 0 ? "" : "\"" + String.join("\", \"", amenities) + "\"";
        String property = """
                {"name": "Hostería", "type": "%s", "description": "Linda.", "city": "%s",
                 "province": "Provincia", "address": "Calle Secreta 123", "amenities": [%s]}
                """.formatted(type, city, quoted);
        long id = id(send(host, "/api/host/properties", property), "$.id");
        long roomTypeId = id(send(host, "/api/host/properties/" + id + "/room-types", """
                {"name": "Doble", "capacity": %d, "pricePerNight": %d, "rooms": %d}
                """.formatted(capacity, price, rooms)), "$.roomTypes[0].id");
        mockMvc.perform(multipart("/api/host/properties/" + id + "/photos")
                .file(new MockMultipartFile("file", "foto.png", "image/png", PNG))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + host));
        send(host, "/api/host/properties/" + id + "/publish", "");
        return new Published(id, roomTypeId);
    }

    record Published(long id, long roomTypeId) {
    }

    /** Una ciudad que ningún otro test usa, para no mezclar resultados. */
    static String city() {
        return "Ciudad " + UUID.randomUUID().toString().substring(0, 8);
    }

    private String send(String token, String path, String body) throws Exception {
        return mockMvc.perform(post(path)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse().getContentAsString();
    }

    private static long id(String json, String path) {
        Number id = JsonPath.read(json, path);
        return id.longValue();
    }
}
