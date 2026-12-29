package ar.posada.payment;

import java.math.BigDecimal;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param publicUrl URL https por la que el proveedor llega a la app; vacía en local
 * @param arsPerUsd los precios son en dólares y Mercado Pago cobra en pesos
 * @param hold cuánto se aparta la habitación mientras se paga
 */
@ConfigurationProperties("app.payments")
public record PaymentProperties(String accessToken, String webhookSecret, String publicUrl, BigDecimal arsPerUsd,
        boolean simulated, Duration hold) {
}
