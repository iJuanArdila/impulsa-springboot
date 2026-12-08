package com.example.demo.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    // Título y descripción que se ven en la parte superior de Swagger UI (/swagger-ui.html)
    @Bean
    public OpenAPI impulsaOpenAPI() {
        return new OpenAPI().info(new Info()
                .title("Impulsa API")
                .version("v1")
                .description("API REST para que pequeños negocios planeen sus publicaciones en redes "
                        + "sociales y registren sus métricas. Juan Ardila y Brayan Castañeda."));
    }
}
