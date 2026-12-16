package com.app.listings.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * PROVIDED - declares HTTP Basic in the OpenAPI document, so that the
 * "Authorize" button of Swagger UI (/swagger-ui.html) sends the credentials
 * of alice or bob with every "Try it out" request.
 *
 * Nothing to change here. The OpenAPI groups V1 / V2 are yours (Step 6b,
 * config/OpenApiConfig.java).
 */
@Configuration
@SecurityScheme(name = "basicAuth", type = SecuritySchemeType.HTTP, scheme = "basic")
@OpenAPIDefinition(
        info = @Info(title = "Listings API", version = "1"),
        security = @SecurityRequirement(name = "basicAuth"))
public class OpenApiSecurityConfig {
}
