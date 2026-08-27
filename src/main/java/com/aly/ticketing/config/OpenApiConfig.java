package com.aly.ticketing.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Interactive API documentation, served at {@code /swagger-ui.html}.
 *
 * <p>springdoc reads the controllers, DTOs and validation annotations at startup and generates
 * the OpenAPI description from them. Because it is derived from the code rather than written
 * alongside it, it cannot drift out of date the way a hand-maintained document does.
 *
 * <p>This class only supplies the parts that cannot be inferred: the title and the fact that
 * endpoints are protected by a bearer token. Declaring the security scheme is what puts the
 * "Authorize" button in the UI, so a reviewer can paste a token in and exercise the whole API
 * from the browser without a separate HTTP client.
 */
@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class OpenApiConfig {

    private static final String SECURITY_SCHEME_NAME = "bearerAuth";

    @Bean
    public OpenAPI supportTicketingOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Customer Support Ticketing API")
                        .version("1.0.0")
                        .description("""
                                REST API for a customer support ticketing system.

                                **Getting started**
                                1. `POST /api/v1/auth/register` or `POST /api/v1/auth/login` to obtain a token.
                                2. Click **Authorize** above and paste the token value.
                                3. All other endpoints are then available.

                                **Roles** — `CUSTOMER` raises tickets, `AGENT` works them, `ADMIN` sees and does everything.

                                **Status workflow** — `OPEN → IN_PROGRESS → RESOLVED → CLOSED`, with
                                `IN_PROGRESS → OPEN` and `RESOLVED → IN_PROGRESS` also permitted.
                                `CLOSED` is terminal. Any other transition is rejected with **409 Conflict**.
                                """)
                        .contact(new Contact().name("Aly Ahmed"))
                        .license(new License().name("MIT")))

                .components(new Components().addSecuritySchemes(SECURITY_SCHEME_NAME,
                        new SecurityScheme()
                                .name(SECURITY_SCHEME_NAME)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Paste the raw token; Swagger adds the 'Bearer ' prefix itself.")));
    }
}
