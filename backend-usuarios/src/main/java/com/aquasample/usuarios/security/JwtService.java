package com.aquasample.usuarios.security;

import com.aquasample.usuarios.exception.NoAutenticadoException;
import com.aquasample.usuarios.model.Rol;
import com.aquasample.usuarios.model.Usuario;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Date;

/**
 * Crea y valida los tokens JWT.
 * El token va firmado con HMAC-SHA y un secreto que solo conoce el servidor:
 * si alguien cambia el rol dentro del token, la firma deja de calzar y se rechaza.
 */
@Component
public class JwtService {

    private static final String EMISOR = "aquasample-usuarios";
    private static final int MINIMO_BYTES_SECRETO = 32;

    private final SecretKey clave;
    private final Duration duracion;
    private final Clock reloj;

    public JwtService(@Value("${app.jwt.secreto}") String secreto,
                      @Value("${app.jwt.horas:8}") long horas,
                      Clock reloj) {
        byte[] bytes = secreto.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < MINIMO_BYTES_SECRETO) {
            throw new IllegalStateException("app.jwt.secreto (o JWT_SECRETO) debe tener al menos "
                    + MINIMO_BYTES_SECRETO + " caracteres");
        }
        this.clave = Keys.hmacShaKeyFor(bytes);
        this.duracion = Duration.ofHours(horas);
        this.reloj = reloj;
    }

    public TokenGenerado generar(Usuario usuario) {
        Instant ahora = reloj.instant();
        Instant vence = ahora.plus(duracion);
        String token = Jwts.builder()
                .issuer(EMISOR)
                .subject(String.valueOf(usuario.getId()))
                .claim("codigo", usuario.getCodigo())
                .claim("nombreUsuario", usuario.getNombreUsuario())
                .claim("rol", usuario.getRol().name())
                .issuedAt(Date.from(ahora))
                .expiration(Date.from(vence))
                .signWith(clave)
                .compact();
        return new TokenGenerado(token, LocalDateTime.ofInstant(vence, reloj.getZone()));
    }

    /** Devuelve la sesion o lanza 401 si el token esta mal firmado, vencido o incompleto. */
    public SesionUsuario validar(String token) {
        try {
            Claims datos = Jwts.parser()
                    .verifyWith(clave)
                    .requireIssuer(EMISOR)
                    .clock(() -> Date.from(reloj.instant()))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return new SesionUsuario(
                    Long.valueOf(datos.getSubject()),
                    datos.get("codigo", String.class),
                    datos.get("nombreUsuario", String.class),
                    Rol.valueOf(datos.get("rol", String.class)));
        } catch (JwtException | IllegalArgumentException | NullPointerException e) {
            throw new NoAutenticadoException("El token no es valido o ya vencio. Inicia sesion de nuevo");
        }
    }

    public record TokenGenerado(String token, LocalDateTime expiraEn) {
    }
}
