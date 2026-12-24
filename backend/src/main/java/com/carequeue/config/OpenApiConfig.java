package com.carequeue.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI / Swagger configuration with Bearer JWT authentication scheme.
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "CareQueue API",
                version = "v1",
                description = "CareQueue Outpatient Clinic Management — Sprint 1 Identity, Staff Admin & Clinic Configuration"
        )
)
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT"
)
public class OpenApiConfig {
}
