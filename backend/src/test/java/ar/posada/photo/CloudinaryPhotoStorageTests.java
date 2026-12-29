package ar.posada.photo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** Comprueba la forma de los pedidos contra un servidor simulado, no contra Cloudinary. */
class CloudinaryPhotoStorageTests {

    private final Clock clock = Clock.fixed(Instant.ofEpochSecond(1_800_000_000), ZoneOffset.UTC);

    @Test
    void subeFirmandoLosParametrosYDevuelveLaUrl() throws Exception {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        CloudinaryPhotoStorage storage = new CloudinaryPhotoStorage("cloudinary://clave:secreto@nube", builder, clock);
        String firma = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1")
                .digest("folder=posada&timestamp=1800000000secreto".getBytes(StandardCharsets.UTF_8)));
        server.expect(requestTo("https://api.cloudinary.com/v1_1/nube/image/upload"))
                .andExpect(content().string(containsString(firma)))
                .andExpect(content().string(containsString("foto.png")))
                .andRespond(withSuccess("""
                        {"secure_url": "https://res.cloudinary.com/nube/a.png", "public_id": "posada/a", "x": 1}
                        """, MediaType.APPLICATION_JSON));

        PhotoStorage.StoredPhoto stored = storage.save(new byte[] {1, 2, 3}, ImageType.PNG);

        assertThat(stored.url()).isEqualTo("https://res.cloudinary.com/nube/a.png");
        assertThat(stored.key()).isEqualTo("posada/a");
        server.verify();
    }

    @Test
    void unaUrlMalFormadaNoRevelaSuContenido() {
        assertThatThrownBy(() -> new CloudinaryPhotoStorage("https://clave:secreto@nube", RestClient.builder(), clock))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageNotContaining("secreto");
    }
}
