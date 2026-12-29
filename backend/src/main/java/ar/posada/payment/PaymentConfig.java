package ar.posada.payment;

import java.net.http.HttpClient;
import java.time.Duration;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.client.RestClient;

@Configuration
@EnableScheduling
@EnableConfigurationProperties(PaymentProperties.class)
class PaymentConfig {

    @Bean
    PaymentGateway paymentGateway(PaymentProperties properties) {
        if (!properties.accessToken().isBlank()) {
            JdkClientHttpRequestFactory requests = new JdkClientHttpRequestFactory(
                    HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
            requests.setReadTimeout(Duration.ofSeconds(15));
            return new MercadoPagoGateway(properties.accessToken(), properties.publicUrl(),
                    RestClient.builder().requestFactory(requests));
        }
        if (properties.simulated()) {
            LoggerFactory.getLogger(PaymentConfig.class)
                    .warn("Pagos SIMULADOS: cualquiera puede confirmar sus reservas sin pagar. Solo para pruebas.");
            return new SimulatedGateway();
        }
        return new DisabledGateway();
    }
}
