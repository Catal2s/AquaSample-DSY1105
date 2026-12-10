package com.aquasample.usuarios.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Titulo de Swagger UI y el boton "Authorize" para pegar el token. */
@Configuration
public class OpenApiConfig {

    public static final String ESQUEMA_TOKEN = "bearer";

    @Bean
    public OpenAPI usuariosOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("AquaSample Usuarios API")
                        .version("1.0.0")
                        .description("Microservicio de usuarios (caso ALDEMAR, DSY1105): registro, login con JWT, "
                                + "recuperacion de clave, perfil y administracion de cuentas. "
                                + "Los endpoints de /api/usuarios exigen Authorization: Bearer <token> "
                                + "(obtenerlo en POST /api/auth/login y pegarlo en Authorize). Todos los datos son ficticios."))
                .components(new Components().addSecuritySchemes(ESQUEMA_TOKEN, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")));
    }
}
