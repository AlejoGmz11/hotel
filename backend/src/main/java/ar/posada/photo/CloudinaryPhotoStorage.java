package ar.posada.photo;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Sube a Cloudinary con pedidos firmados. Se activa al definir CLOUDINARY_URL. */
class CloudinaryPhotoStorage implements PhotoStorage {

    private record UploadResult(@JsonProperty("secure_url") String secureUrl,
            @JsonProperty("public_id") String publicId) {
    }

    private final RestClient client;
    private final String apiKey;
    private final String apiSecret;
    private final Clock clock;

    /** @param url con el formato que entrega Cloudinary: cloudinary://key:secret@nube */
    CloudinaryPhotoStorage(String url, RestClient.Builder builder, Clock clock) {
        URI uri = URI.create(url);
        String[] credentials = uri.getUserInfo() == null ? new String[0] : uri.getUserInfo().split(":", 2);
        if (!"cloudinary".equals(uri.getScheme()) || credentials.length != 2 || uri.getHost() == null) {
            // Sin incluir la URL en el mensaje: contiene el secreto.
            throw new IllegalStateException("CLOUDINARY_URL debe ser cloudinary://key:secret@nube");
        }
        this.apiKey = credentials[0];
        this.apiSecret = credentials[1];
        this.client = builder.baseUrl("https://api.cloudinary.com/v1_1/" + uri.getHost() + "/image").build();
        this.clock = clock;
    }

    @Override
    public StoredPhoto save(byte[] bytes, ImageType type) {
        MultiValueMap<String, Object> body = signed(new TreeMap<>(Map.of("folder", "posada")));
        body.add("file", new ByteArrayResource(bytes) {
            @Override
            public String getFilename() {
                return "foto." + type.extension();
            }
        });
        UploadResult result = client.post().uri("/upload")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(body)
                .retrieve()
                .body(UploadResult.class);
        return new StoredPhoto(result.secureUrl(), result.publicId());
    }

    @Override
    public void delete(String key) {
        try {
            client.post().uri("/destroy")
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(signed(new TreeMap<>(Map.of("public_id", key))))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            LoggerFactory.getLogger(CloudinaryPhotoStorage.class).warn("No se pudo borrar {}", key, e);
        }
    }

    /** Firma: los parámetros en orden alfabético, seguidos del secreto, con SHA-1. */
    private MultiValueMap<String, Object> signed(TreeMap<String, String> parameters) {
        parameters.put("timestamp", String.valueOf(clock.instant().getEpochSecond()));
        String toSign = parameters.entrySet().stream()
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .collect(Collectors.joining("&")) + apiSecret;
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        parameters.forEach(body::add);
        body.add("api_key", apiKey);
        body.add("signature", sha1(toSign));
        return body;
    }

    private static String sha1(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
