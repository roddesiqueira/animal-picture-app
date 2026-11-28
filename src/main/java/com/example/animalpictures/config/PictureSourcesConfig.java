package com.example.animalpictures.config;

import com.example.animalpictures.domain.AnimalType;
import com.example.animalpictures.service.FallbackPictureFetcher;
import com.example.animalpictures.source.DirectImageSource;
import com.example.animalpictures.source.ImageDownloader;
import com.example.animalpictures.source.JsonUrlSource;
import com.example.animalpictures.source.PictureSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Builds the ordered source chain of every animal from the "pictures.sources" configuration. */
@Configuration
@EnableConfigurationProperties(PicturesProperties.class)
public class PictureSourcesConfig {

    @Bean
    RestClient pictureRestClient(RestClient.Builder builder, PicturesProperties properties) {
        // Timeouts come from spring.http.clients.* in application.yml
        return builder
                .defaultHeader(HttpHeaders.USER_AGENT, properties.userAgent())
                .build();
    }

    @Bean
    FallbackPictureFetcher fallbackPictureFetcher(RestClient pictureRestClient, PicturesProperties properties) {
        ImageDownloader downloader = new ImageDownloader(pictureRestClient, properties.maxImageSize().toBytes());

        Map<AnimalType, List<PictureSource>> sourcesByAnimal = new EnumMap<>(AnimalType.class);
        for (AnimalType animal : AnimalType.values()) {
            List<PicturesProperties.Source> configured = properties.sources().getOrDefault(animal, List.of());
            if (configured.isEmpty()) {
                throw new IllegalStateException("No picture sources configured for " + animal);
            }
            sourcesByAnimal.put(animal, configured.stream()
                    .map(source -> createSource(source, pictureRestClient, downloader))
                    .toList());
        }
        return new FallbackPictureFetcher(sourcesByAnimal, properties.failureCooldown(), Clock.systemUTC());
    }

    private static PictureSource createSource(PicturesProperties.Source source, RestClient restClient,
                                              ImageDownloader downloader) {
        return switch (source.type()) {
            case DIRECT -> new DirectImageSource(source.name(), source.url(), downloader);
            case JSON -> {
                if (source.jsonField() == null || source.jsonField().isBlank()) {
                    throw new IllegalStateException("Source " + source.name() + " is of type json but has no json-field");
                }
                yield new JsonUrlSource(source.name(), source.url(), source.jsonField(), restClient, downloader);
            }
        };
    }
}
