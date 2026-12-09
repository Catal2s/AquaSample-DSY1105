package com.aquasample.usuarios.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;

/**
 * Piezas de seguridad compartidas.
 * Solo se usa spring-security-crypto (BCrypt), no Spring Security completo:
 * la autenticacion la hace InterceptorJwt.
 */
@Configuration
public class ConfiguracionSeguridad {

    /** BCrypt con costo 10 (2^10 rondas): cada hash lleva su propia sal aleatoria. */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Reloj inyectable: en las pruebas se reemplaza para simular el paso del tiempo. */
    @Bean
    public Clock reloj() {
        return Clock.systemDefaultZone();
    }
}
