package com.aquasample.usuarios.security;

import com.aquasample.usuarios.RelojMutable;
import com.aquasample.usuarios.exception.NoAutenticadoException;
import com.aquasample.usuarios.model.Rol;
import com.aquasample.usuarios.model.Usuario;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRETO = "secreto-de-pruebas-con-mas-de-32-caracteres";

    private final RelojMutable reloj = new RelojMutable(Instant.parse("2026-12-09T12:00:00Z"));
    private final JwtService jwt = new JwtService(SECRETO, 8, reloj);

    private static Usuario admin() {
        Usuario u = new Usuario();
        u.setId(5L);
        u.setCodigo("U5");
        u.setNombreUsuario("admin1");
        u.setRol(Rol.ADMINISTRADOR);
        return u;
    }

    @Test
    void elTokenLlevaIdNombreUsuarioYRol() {
        JwtService.TokenGenerado generado = jwt.generar(admin());
        SesionUsuario sesion = jwt.validar(generado.token());
        assertThat(sesion).isEqualTo(new SesionUsuario(5L, "U5", "admin1", Rol.ADMINISTRADOR));
    }

    @Test
    void venceEnOchoHoras() {
        JwtService.TokenGenerado generado = jwt.generar(admin());
        // Es un instante (UTC): el mismo valor que el exp del token
        assertThat(generado.expiraEn()).isEqualTo(reloj.instant().plus(Duration.ofHours(8)));

        reloj.adelantar(Duration.ofHours(7).plusMinutes(59));
        assertThat(jwt.validar(generado.token()).id()).isEqualTo(5L);

        reloj.adelantar(Duration.ofMinutes(2));
        assertThatThrownBy(() -> jwt.validar(generado.token())).isInstanceOf(NoAutenticadoException.class);
    }

    @Test
    void unTokenModificadoSeRechaza() {
        String token = jwt.generar(admin()).token();
        String[] partes = token.split("\\.");
        // Se cambia un caracter de la firma.
        char ultimo = partes[2].charAt(partes[2].length() - 2);
        String firmaAlterada = partes[2].substring(0, partes[2].length() - 2) + (ultimo == 'A' ? 'B' : 'A')
                + partes[2].charAt(partes[2].length() - 1);
        String alterado = partes[0] + "." + partes[1] + "." + firmaAlterada;
        assertThatThrownBy(() -> jwt.validar(alterado)).isInstanceOf(NoAutenticadoException.class);
    }

    @Test
    void unTokenFirmadoConOtroSecretoSeRechaza() {
        JwtService otro = new JwtService("otro-secreto-distinto-con-mas-de-32-caracteres", 8, reloj);
        String token = otro.generar(admin()).token();
        assertThatThrownBy(() -> jwt.validar(token)).isInstanceOf(NoAutenticadoException.class);
    }

    @Test
    void textoQueNoEsTokenSeRechaza() {
        assertThatThrownBy(() -> jwt.validar("esto-no-es-un-token")).isInstanceOf(NoAutenticadoException.class);
        assertThatThrownBy(() -> jwt.validar("")).isInstanceOf(NoAutenticadoException.class);
    }

    @Test
    void unSecretoCortoNoSeAcepta() {
        assertThatThrownBy(() -> new JwtService("corto", 8, reloj))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32");
    }
}
