package ar.posada;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class SearchTests {

    @Autowired
    MockMvc mockMvc;

    private TestApi api;
    private String host;

    @BeforeEach
    void anfitrion() throws Exception {
        api = new TestApi(mockMvc);
        host = api.register(true);
    }

    @Test
    void encuentraSinSesionIgnorandoTildesYMayusculas() throws Exception {
        String sufijo = TestApi.city().substring(7);
        api.publish(host, "Ñandú Córdoba " + sufijo, "INN", 2, 80, 1);

        buscar("city", "nandu CORDOBA " + sufijo)
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].fromPrice").value(80))
                .andExpect(jsonPath("$.items[0].coverUrl").isNotEmpty());
        // Los comodines se buscan como texto.
        buscar("city", "%" + sufijo).andExpect(jsonPath("$.totalItems").value(0));
    }

    @Test
    void filtraPorPersonasPrecioTipoYServicios() throws Exception {
        String ciudad = TestApi.city();
        api.publish(host, ciudad, "CABIN", 4, 120, 1, "POOL", "WIFI");
        api.publish(host, ciudad, "HOTEL", 2, 60, 3, "WIFI");

        buscar("city", ciudad).andExpect(jsonPath("$.totalItems").value(2));
        buscar("city", ciudad, "guests", "3").andExpect(jsonPath("$.items[0].type").value("CABIN"));
        buscar("city", ciudad, "maxPrice", "100").andExpect(jsonPath("$.items[0].type").value("HOTEL"));
        buscar("city", ciudad, "minPrice", "100").andExpect(jsonPath("$.totalItems").value(1));
        buscar("city", ciudad, "type", "HOTEL").andExpect(jsonPath("$.totalItems").value(1));
        buscar("city", ciudad, "amenity", "WIFI").andExpect(jsonPath("$.totalItems").value(2));
        buscar("city", ciudad, "amenity", "WIFI", "amenity", "POOL")
                .andExpect(jsonPath("$.totalItems").value(1));
    }

    @Test
    void paginaDeADoce() throws Exception {
        String ciudad = TestApi.city();
        for (int i = 0; i < 13; i++) {
            api.publish(host, ciudad, "INN", 2, 50, 1);
        }

        buscar("city", ciudad)
                .andExpect(jsonPath("$.items.length()").value(12))
                .andExpect(jsonPath("$.totalPages").value(2));
        buscar("city", ciudad, "page", "1").andExpect(jsonPath("$.items.length()").value(1));
    }

    @Test
    void elDetalleCotizaLaEstadiaSinMostrarLaDireccion() throws Exception {
        long id = api.publish(host, TestApi.city(), "INN", 2, 112, 3).id();
        LocalDate llegada = LocalDate.now().plusDays(30);

        mockMvc.perform(get("/api/properties/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.address").doesNotExist())
                .andExpect(jsonPath("$.rooms[0].quote").doesNotExist());
        mockMvc.perform(get("/api/properties/" + id)
                        .param("checkIn", llegada.toString())
                        .param("checkOut", llegada.plusDays(4).toString()))
                .andExpect(jsonPath("$.rooms[0].available").value(3))
                .andExpect(jsonPath("$.rooms[0].quote.subtotal").value(448.0))
                .andExpect(jsonPath("$.rooms[0].quote.serviceFee").value(36))
                .andExpect(jsonPath("$.rooms[0].quote.total").value(484.0));
    }

    @Test
    void losBorradoresNoSeVen() throws Exception {
        String ciudad = TestApi.city();
        long id = api.publish(host, ciudad, "INN", 2, 50, 1).id();
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .delete("/api/host/properties/" + id + "/publish")
                .header("Authorization", "Bearer " + host));

        buscar("city", ciudad).andExpect(jsonPath("$.totalItems").value(0));
        mockMvc.perform(get("/api/properties/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void rechazaFechasYFiltrosInvalidos() throws Exception {
        String manana = LocalDate.now().plusDays(1).toString();

        mockMvc.perform(get("/api/properties").param("checkIn", manana)).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/properties").param("checkIn", manana).param("checkOut", manana))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/properties").param("checkIn", "2020-01-01").param("checkOut", "2020-01-03"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/properties").param("guests", "0")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/properties").param("type", "CASTILLO")).andExpect(status().isBadRequest());
    }

    /** Recibe los filtros de a pares: nombre, valor. */
    private ResultActions buscar(String... filtros) throws Exception {
        var request = get("/api/properties");
        for (int i = 0; i < filtros.length; i += 2) {
            request.param(filtros[i], filtros[i + 1]);
        }
        return mockMvc.perform(request).andExpect(status().isOk());
    }
}
