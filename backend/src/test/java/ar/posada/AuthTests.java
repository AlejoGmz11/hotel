package ar.posada;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
class AuthTests {

    private static final String COOKIE = "posada_refresh";
    private static final String PASSWORD = UUID.randomUUID().toString();

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void registrarCreaUnHuespedConSuSesion() throws Exception {
        String email = nuevoEmail();

        MvcResult result = registrar(email, PASSWORD, false)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(jsonPath("$.user.role").value("GUEST"))
                .andReturn();

        assertThat(result.getResponse().getHeader(HttpHeaders.SET_COOKIE))
                .contains("HttpOnly", "Secure", "SameSite=Strict", "Path=/api/auth");
        String hash = jdbc.queryForObject(
                "SELECT password_hash FROM app_user WHERE email = ?", String.class, email);
        assertThat(hash).startsWith("{bcrypt}").doesNotContain(PASSWORD);
    }

    @Test
    void elClienteNoPuedeElegirSerAdministrador() throws Exception {
        enviar("/api/auth/register", """
                {"name": "Ana", "email": "%s", "password": "%s", "role": "ADMIN"}
                """.formatted(nuevoEmail(), PASSWORD))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("GUEST"));
    }

    @Test
    void noSeRepiteUnEmailAunqueCambienLasMayusculas() throws Exception {
        String email = nuevoEmail();
        registrar(email, PASSWORD, false).andExpect(status().isCreated());

        registrar("  " + email.toUpperCase() + " ", PASSWORD, true).andExpect(status().isConflict());
    }

    @Test
    void rechazaDatosInvalidos() throws Exception {
        registrar("no-es-un-email", PASSWORD, false).andExpect(status().isBadRequest());
        registrar(nuevoEmail(), "corta", false).andExpect(status().isBadRequest());
        // 40 eñes son 40 caracteres, pero 80 bytes.
        registrar(nuevoEmail(), "ñ".repeat(40), false).andExpect(status().isBadRequest());
    }

    @Test
    void ingresarConBuenasYMalasCredenciales() throws Exception {
        String email = nuevoEmail();
        registrar(email, PASSWORD, false);

        ingresar(email.toUpperCase(), PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
        ingresar(email, PASSWORD + "x").andExpect(status().isUnauthorized());
        ingresar(nuevoEmail(), PASSWORD).andExpect(status().isUnauthorized());
    }

    @Test
    void cadaRefreshTokenSirveUnaSolaVez() throws Exception {
        Cookie first = cookieDe(registrar(nuevoEmail(), PASSWORD, false));

        Cookie second = cookieDe(refrescar(first).andExpect(status().isOk()));

        assertThat(second.getValue()).isNotEqualTo(first.getValue());
        refrescar(first).andExpect(status().isUnauthorized());
        refrescar(second).andExpect(status().isOk());
    }

    @Test
    void salirInvalidaElRefreshToken() throws Exception {
        Cookie cookie = cookieDe(registrar(nuevoEmail(), PASSWORD, false));

        mockMvc.perform(post("/api/auth/logout").cookie(cookie)).andExpect(status().isNoContent());

        refrescar(cookie).andExpect(status().isUnauthorized());
    }

    @Test
    void unRefreshTokenVencidoNoSirve() throws Exception {
        String email = nuevoEmail();
        Cookie cookie = cookieDe(registrar(email, PASSWORD, false));
        jdbc.update("""
                UPDATE refresh_token SET expires_at = now() - interval '1 minute'
                WHERE user_id = (SELECT id FROM app_user WHERE email = ?)
                """, email);

        refrescar(cookie).andExpect(status().isUnauthorized());
    }

    @Test
    void lasRutasDeAnfitrionRechazanAlRestoDelMundo() throws Exception {
        String huesped = tokenDe(registrar(nuevoEmail(), PASSWORD, false));
        String anfitrion = tokenDe(registrar(nuevoEmail(), PASSWORD, true));

        mockMvc.perform(get("/api/host/bookings")).andExpect(status().isUnauthorized());
        pedirComoAnfitrion(huesped).andExpect(status().isForbidden());
        // Pasa la seguridad; el 404 es porque el endpoint llega en una fase posterior.
        pedirComoAnfitrion(anfitrion).andExpect(status().isNotFound());
        // Con la firma alterada el token deja de valer.
        pedirComoAnfitrion(anfitrion.substring(0, anfitrion.lastIndexOf('.') + 1) + "A".repeat(43))
                .andExpect(status().isUnauthorized());
    }

    private static String nuevoEmail() {
        return UUID.randomUUID() + "@prueba.test";
    }

    private ResultActions enviar(String path, String json) throws Exception {
        return mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions registrar(String email, String password, boolean host) throws Exception {
        return enviar("/api/auth/register", """
                {"name": "Ana", "email": "%s", "password": "%s", "host": %s}
                """.formatted(email, password, host));
    }

    private ResultActions ingresar(String email, String password) throws Exception {
        return enviar("/api/auth/login", """
                {"email": "%s", "password": "%s"}
                """.formatted(email, password));
    }

    private ResultActions refrescar(Cookie cookie) throws Exception {
        return mockMvc.perform(post("/api/auth/refresh").cookie(cookie));
    }

    private ResultActions pedirComoAnfitrion(String token) throws Exception {
        return mockMvc.perform(get("/api/host/bookings")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private static Cookie cookieDe(ResultActions actions) {
        return actions.andReturn().getResponse().getCookie(COOKIE);
    }

    private static String tokenDe(ResultActions actions) throws Exception {
        return JsonPath.read(actions.andReturn().getResponse().getContentAsString(), "$.accessToken");
    }
}
