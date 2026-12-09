package com.aquasample.usuarios.config;

import com.aquasample.usuarios.security.InterceptorJwt;
import com.aquasample.usuarios.security.JwtService;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Registra el interceptor del token solo en las rutas protegidas.
 * /api/auth/** y /api/roles quedan publicas.
 */
@Configuration
public class ConfiguracionWeb implements WebMvcConfigurer {

    private final JwtService jwt;

    public ConfiguracionWeb(JwtService jwt) {
        this.jwt = jwt;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new InterceptorJwt(jwt))
                .addPathPatterns("/api/usuarios", "/api/usuarios/**");
    }
}
