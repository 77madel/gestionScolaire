package com.gestionscolaire.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Documentation interactive de l'API : accessible sur /swagger-ui.html
 * (JSON brut sur /v3/api-docs). Permet de tester tous les CRUD sans client externe.
 *
 * Le bouton "Authorize" (cadenas en haut de Swagger UI) permet de coller le jeton
 * JWT obtenu via POST /api/auth/login - collez uniquement le jeton (sans le préfixe
 * "Bearer "), Swagger l'ajoute automatiquement sur chaque requête envoyée ensuite.
 */
@Configuration
public class OpenApiConfig {

    private static final String BEARER_SCHEME_NAME = "bearerAuth";

    @Bean
    public OpenAPI gestionScolaireOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("API Gestion Scolaire")
                        .description("Inscription des élèves, cartes scolaires, classes, emplois du temps, "
                                + "absences, notes et bulletins.")
                        .version("1.0.0"))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME_NAME))
                .components(new Components()
                        .addSecuritySchemes(BEARER_SCHEME_NAME, new SecurityScheme()
                                .name(BEARER_SCHEME_NAME)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }
}
