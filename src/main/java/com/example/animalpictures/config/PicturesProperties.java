package com.example.animalpictures.config;

import com.example.animalpictures.domain.AnimalType;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@ConfigurationProperties("pictures")
public record PicturesProperties(
        @DefaultValue("10MB") DataSize maxImageSize,
        @DefaultValue("animal-picture-app/1.0") String userAgent,
        @DefaultValue("60s") Duration failureCooldown,
        Map<AnimalType, List<Source>> sources) {

    public PicturesProperties {
        sources = sources == null ? Map.of() : sources;
    }

    public record Source(String name, SourceType type, String url, String jsonField) {
    }

    public enum SourceType {
        DIRECT,
        JSON
    }
}
