package com.example.animalpictures.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(info = @Info(
        title = "Animal Picture API",
        version = "1.0",
        description = "Fetches random cat, dog and bear pictures from public APIs (with fallbacks) and stores them."))
public class OpenApiConfig {
}
