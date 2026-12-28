package com.feedback.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    private static final String SECURITY_SCHEME = "bearerAuth";

    @Bean
    public OpenAPI feedbackManagementOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Multi-College Feedback Management System API")
                        .version("1.0.0")
                        .description("""
                                REST API for the Multi-College Feedback Management System.

                                Roles:
                                - SUPER_ADMIN: manages colleges and college administrators.
                                - COLLEGE_ADMIN: manages feedback forms, questions, responses, analytics and reports for one college.
                                - PUBLIC_USER: opens published feedback forms by public token and submits feedback without login.

                                Protected endpoints use a JWT access token in the `Authorization: Bearer <token>` header.
                                """)
                        .contact(new Contact().name("Feedback System Team"))
                        .license(new License().name("Proprietary")))
                .components(new Components()
                        .addSecuritySchemes(SECURITY_SCHEME, new SecurityScheme()
                                .name(SECURITY_SCHEME)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Paste the access token returned by POST /api/auth/login")))
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME));
    }
}
