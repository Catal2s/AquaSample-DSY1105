package com.aquasample.usuarios.security;

import com.aquasample.usuarios.exception.NoAutenticadoException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Se ejecuta antes de cada endpoint protegido (/api/usuarios/**).
 * Lee "Authorization: Bearer <token>", lo valida y deja la sesion en la solicitud.
 * Si falta o no es valido lanza NoAutenticadoException (401), que el ManejadorErrores
 * convierte al formato de error comun.
 * Los permisos (403) no se revisan aqui: los revisa el servicio con el polimorfismo de PerfilRol.
 */
public class InterceptorJwt implements HandlerInterceptor {

    public static final String ATRIBUTO_SESION = "sesionUsuario";
    private static final String PREFIJO = "Bearer ";

    private final JwtService jwt;

    public InterceptorJwt(JwtService jwt) {
        this.jwt = jwt;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || header.isBlank()) {
            throw new NoAutenticadoException("Falta el token: envia el header Authorization: Bearer <token>");
        }
        if (!header.regionMatches(true, 0, PREFIJO, 0, PREFIJO.length())) {
            throw new NoAutenticadoException("El header Authorization debe tener el formato Bearer <token>");
        }
        String token = header.substring(PREFIJO.length()).trim();
        request.setAttribute(ATRIBUTO_SESION, jwt.validar(token));
        return true;
    }
}
