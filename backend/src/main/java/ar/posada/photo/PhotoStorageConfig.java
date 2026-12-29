package ar.posada.photo;

import java.net.http.HttpClient;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
class PhotoStorageConfig {

    @Bean
    PhotoStorage photoStorage(@Value("${app.photos.cloudinary-url}") String cloudinaryUrl,
            @Value("${app.photos.dir}") Path directory) {
        if (cloudinaryUrl.isBlank()) {
            return new LocalPhotoStorage(directory);
        }
        JdkClientHttpRequestFactory requests = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        requests.setReadTimeout(Duration.ofSeconds(30));
        return new CloudinaryPhotoStorage(cloudinaryUrl, RestClient.builder().requestFactory(requests),
                Clock.systemUTC());
    }
}
