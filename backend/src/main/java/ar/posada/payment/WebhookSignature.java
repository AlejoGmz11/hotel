package ar.posada.payment;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

/**
 * Comprueba que un aviso venga de Mercado Pago, con el mismo armado que su SDK: HMAC-SHA256 de
 * "id:...;request-id:...;ts:...;" con la clave secreta del webhook.
 */
@Component
public class WebhookSignature {

    private final String secret;

    WebhookSignature(PaymentProperties properties) {
        this.secret = properties.webhookSecret();
    }

    /** Sin clave configurada no se acepta ningún aviso. */
    public boolean isValid(String header, String requestId, String dataId) {
        if (secret.isBlank() || header == null) {
            return false;
        }
        Map<String, String> parts = Stream.of(header.split(","))
                .map(part -> part.split("=", 2))
                .filter(pair -> pair.length == 2)
                .collect(Collectors.toMap(pair -> pair[0].strip(), pair -> pair[1].strip(), (first, second) -> first));
        String timestamp = parts.get("ts");
        String received = parts.get("v1");
        if (timestamp == null || received == null) {
            return false;
        }
        // Las partes que no llegan se omiten del texto firmado.
        String manifest = part("id", dataId) + part("request-id", requestId) + part("ts", timestamp);
        return MessageDigest.isEqual(sign(manifest).getBytes(StandardCharsets.UTF_8),
                received.getBytes(StandardCharsets.UTF_8));
    }

    private static String part(String name, String value) {
        return value == null || value.isBlank() ? "" : name + ":" + value + ";";
    }

    private String sign(String manifest) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(manifest.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
