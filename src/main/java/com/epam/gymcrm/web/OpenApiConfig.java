package com.epam.gymcrm.web;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
@OpenAPIDefinition(info = @Info(
        title = "Gym CRM API",
        version = "1.0",
        description = "Trainees, trainers and their trainings. All endpoints except profile registration "
                + "and login require a Bearer JWT in the Authorization header."))
@SecurityScheme(
        name = OpenApiConfig.BEARER_AUTH,
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT"
)
public class OpenApiConfig {

    public static final String BEARER_AUTH = "bearerAuth";

    /** Documents the Spring Security logout endpoint handled by LogoutFilter. */
    @Bean
    public OpenApiCustomizer logoutEndpointOpenApiCustomizer() {
        return openApi -> {
            Operation logoutOp = new Operation()
                    .tags(List.of("Authentication"))
                    .summary("Log out and revoke the current Bearer JWT")
                    .description("Revokes the caller's Bearer JWT so it can no longer be used on subsequent requests.")
                    .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH))
                    .responses(new ApiResponses()
                            .addApiResponse("200", new ApiResponse().description("Logged out; token revoked"))
                            .addApiResponse("401", new ApiResponse().description("Missing, invalid or already revoked Bearer token")));
            openApi.path("/api/auth/logout", new PathItem().post(logoutOp));
        };
    }
}
