package com.aquasample.usuarios.service;

import com.aquasample.usuarios.RelojMutable;
import com.aquasample.usuarios.dto.LoginRequest;
import com.aquasample.usuarios.dto.LoginResponse;
import com.aquasample.usuarios.dto.RecuperarResponse;
import com.aquasample.usuarios.dto.RegistroRequest;
import com.aquasample.usuarios.dto.RestablecerRequest;
import com.aquasample.usuarios.exception.CodigoInvalidoException;
import com.aquasample.usuarios.exception.ConflictoException;
import com.aquasample.usuarios.exception.CredencialesInvalidasException;
import com.aquasample.usuarios.exception.CuentaBloqueadaException;
import com.aquasample.usuarios.model.Accion;
import com.aquasample.usuarios.model.CodigoRecuperacion;
import com.aquasample.usuarios.model.Rol;
import com.aquasample.usuarios.model.Usuario;
import com.aquasample.usuarios.repository.CodigoRecuperacionRepository;
import com.aquasample.usuarios.repository.UsuarioRepository;
import com.aquasample.usuarios.security.JwtService;
import com.aquasample.usuarios.util.Fechas;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceTest {

    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final CodigoRecuperacionRepository codigos = mock(CodigoRecuperacionRepository.class);
    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final RelojMutable reloj = new RelojMutable(Instant.parse("2026-12-09T12:00:00Z"));
    private final JwtService jwt = new JwtService("secreto-de-pruebas-con-mas-de-32-caracteres", 8, reloj);
    private AuthService servicio;

    @BeforeEach
    void preparar() {
        servicio = new AuthService(usuarios, codigos, encoder, jwt, reloj, true, 15, 5);
        when(usuarios.save(any(Usuario.class))).thenAnswer(inv -> {
            Usuario u = inv.getArgument(0);
            if (u.getId() == null) {
                u.setId(6L);
            }
            return u;
        });
        when(codigos.save(any(CodigoRecuperacion.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private Usuario usuario(String nombre, Rol rol, String clave, boolean activo) {
        Usuario u = new Usuario();
        u.setId(1L);
        u.setCodigo("U1");
        u.setNombreUsuario(nombre);
        u.setNombreCompleto("Nombre " + nombre);
        u.setCorreo(nombre + "@aquasample.test");
        u.setClaveHash(encoder.encode(clave));
        u.setRol(rol);
        u.setActivo(activo);
        return u;
    }

    // ---------- Registro ----------

    @Test
    void registroValido_creaOperadorConClaveCifradaYCodigoU() {
        Usuario creado = servicio.registrar(new RegistroRequest(" Operador3 ", "Operador Demo 03",
                "Operador3@AquaSample.test", "Clave2026"));

        assertThat(creado.getRol()).isEqualTo(Rol.OPERADOR);
        assertThat(creado.getCodigo()).isEqualTo("U6");
        assertThat(creado.getNombreUsuario()).isEqualTo("operador3");
        assertThat(creado.getCorreo()).isEqualTo("operador3@aquasample.test");
        assertThat(creado.isActivo()).isTrue();
        assertThat(creado.getClaveHash()).isNotEqualTo("Clave2026").startsWith("$2a$");
        assertThat(encoder.matches("Clave2026", creado.getClaveHash())).isTrue();
    }

    @Test
    void registroConUsuarioRepetido_da409() {
        when(usuarios.existsByNombreUsuarioIgnoreCase("operador1")).thenReturn(true);
        assertThatThrownBy(() -> servicio.registrar(new RegistroRequest("operador1", "Otro", "nuevo@aquasample.test", "Clave2026")))
                .isInstanceOf(ConflictoException.class).hasMessage("El nombre de usuario ya existe");
        verify(usuarios, never()).save(any());
    }

    @Test
    void registroConCorreoRepetido_da409() {
        when(usuarios.existsByCorreoIgnoreCase("operador1@aquasample.test")).thenReturn(true);
        assertThatThrownBy(() -> servicio.registrar(new RegistroRequest("nuevo", "Otro", "OPERADOR1@aquasample.test", "Clave2026")))
                .isInstanceOf(ConflictoException.class).hasMessage("El correo ya esta registrado");
    }

    // ---------- Login ----------

    @Test
    void loginCorrecto_devuelveTokenRolPermisosYPantalla() {
        Usuario supervisor = usuario("supervisor1", Rol.SUPERVISOR, "1234", true);
        when(usuarios.findByNombreUsuarioIgnoreCase("supervisor1")).thenReturn(Optional.of(supervisor));

        LoginResponse r = servicio.login(new LoginRequest("Supervisor1", "1234"));

        assertThat(r.tipo()).isEqualTo("Bearer");
        assertThat(jwt.validar(r.token()).rol()).isEqualTo(Rol.SUPERVISOR);
        assertThat(r.expiraEn()).isEqualTo(reloj.instant().plus(Duration.ofHours(8)));
        assertThat(r.usuario().rol()).isEqualTo(Rol.SUPERVISOR);
        assertThat(r.usuario().pantallaInicial()).isEqualTo("bandeja");
        assertThat(r.usuario().permisos()).contains(Accion.REVISAR_MUESTRA).doesNotContain(Accion.GESTIONAR_USUARIOS);
    }

    @Test
    void loginConCorreo_buscaPorCorreo() {
        Usuario operador = usuario("operador1", Rol.OPERADOR, "1234", true);
        when(usuarios.findByCorreoIgnoreCase("operador1@aquasample.test")).thenReturn(Optional.of(operador));
        assertThat(servicio.login(new LoginRequest("operador1@aquasample.test", "1234")).usuario().codigo()).isEqualTo("U1");
        verify(usuarios, never()).findByNombreUsuarioIgnoreCase(anyString());
    }

    @Test
    void loginConClaveIncorrecta_da401() {
        when(usuarios.findByNombreUsuarioIgnoreCase("operador1"))
                .thenReturn(Optional.of(usuario("operador1", Rol.OPERADOR, "1234", true)));
        assertThatThrownBy(() -> servicio.login(new LoginRequest("operador1", "9999")))
                .isInstanceOf(CredencialesInvalidasException.class).hasMessage("Usuario o clave incorrectos");
    }

    @Test
    void loginDeUsuarioInexistente_daElMismo401() {
        when(usuarios.findByNombreUsuarioIgnoreCase("nadie")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> servicio.login(new LoginRequest("nadie", "1234")))
                .isInstanceOf(CredencialesInvalidasException.class).hasMessage("Usuario o clave incorrectos");
    }

    @Test
    void loginDeCuentaBloqueada_da403() {
        when(usuarios.findByNombreUsuarioIgnoreCase("operador2"))
                .thenReturn(Optional.of(usuario("operador2", Rol.OPERADOR, "1234", false)));
        assertThatThrownBy(() -> servicio.login(new LoginRequest("operador2", "1234")))
                .isInstanceOf(CuentaBloqueadaException.class).hasMessageContaining("bloqueada");
    }

    @Test
    void loginDeCuentaBloqueadaConClaveIncorrecta_noRevelaElBloqueo() {
        when(usuarios.findByNombreUsuarioIgnoreCase("operador2"))
                .thenReturn(Optional.of(usuario("operador2", Rol.OPERADOR, "1234", false)));
        assertThatThrownBy(() -> servicio.login(new LoginRequest("operador2", "mala")))
                .isInstanceOf(CredencialesInvalidasException.class);
    }

    // ---------- Recuperacion ----------

    @Test
    void recuperar_generaCodigoDe6DigitosQueVenceEn15Minutos() {
        Usuario u = usuario("operador1", Rol.OPERADOR, "1234", true);
        CodigoRecuperacion anterior = new CodigoRecuperacion();
        when(usuarios.findByCorreoIgnoreCase("operador1@aquasample.test")).thenReturn(Optional.of(u));
        when(codigos.findByUsuarioIdAndUsadoFalse(1L)).thenReturn(List.of(anterior));

        RecuperarResponse r = servicio.recuperar("operador1@aquasample.test");

        ArgumentCaptor<CodigoRecuperacion> guardado = ArgumentCaptor.forClass(CodigoRecuperacion.class);
        verify(codigos).save(guardado.capture());
        assertThat(r.codigo()).matches("\\d{6}");
        assertThat(encoder.matches(r.codigo(), guardado.getValue().getCodigoHash())).isTrue();
        assertThat(r.minutosVigencia()).isEqualTo(15);
        assertThat(guardado.getValue().getVenceEn()).isEqualTo(Fechas.ahora(reloj).plusMinutes(15));
        assertThat(guardado.getValue().getUsuarioId()).isEqualTo(1L);
        assertThat(anterior.isUsado()).as("el codigo anterior queda invalidado").isTrue();
    }

    @Test
    void recuperar_guardaElCodigoCifradoConBCryptYNoEnClaro() {
        when(usuarios.findByCorreoIgnoreCase("operador1@aquasample.test"))
                .thenReturn(Optional.of(usuario("operador1", Rol.OPERADOR, "1234", true)));

        RecuperarResponse r = servicio.recuperar("operador1@aquasample.test");

        ArgumentCaptor<CodigoRecuperacion> guardado = ArgumentCaptor.forClass(CodigoRecuperacion.class);
        verify(codigos).save(guardado.capture());
        String hash = guardado.getValue().getCodigoHash();
        assertThat(hash).startsWith("$2a$").hasSize(60).doesNotContain(r.codigo());
        assertThat(encoder.matches(r.codigo(), hash)).isTrue();
        assertThat(encoder.matches("000000".equals(r.codigo()) ? "111111" : "000000", hash)).isFalse();
    }

    @Test
    void dosCodigosIgualesTienenHashesDistintos() {
        // BCrypt usa una sal aleatoria: ni siquiera el mismo codigo produce el mismo hash.
        assertThat(encoder.encode("123456")).isNotEqualTo(encoder.encode("123456"));
    }

    @Test
    void recuperarConCorreoInexistente_respondeIgualPeroSinCodigo() {
        when(usuarios.findByCorreoIgnoreCase(anyString())).thenReturn(Optional.empty());
        Usuario u = usuario("operador1", Rol.OPERADOR, "1234", true);
        when(usuarios.findByCorreoIgnoreCase("operador1@aquasample.test")).thenReturn(Optional.of(u));

        RecuperarResponse existe = servicio.recuperar("operador1@aquasample.test");
        RecuperarResponse noExiste = servicio.recuperar("nadie@aquasample.test");

        assertThat(noExiste.mensaje()).isEqualTo(existe.mensaje());
        assertThat(noExiste.minutosVigencia()).isEqualTo(existe.minutosVigencia());
        assertThat(noExiste.codigo()).isNull();
    }

    @Test
    void recuperarDeCuentaBloqueada_noGeneraCodigo() {
        when(usuarios.findByCorreoIgnoreCase("operador2@aquasample.test"))
                .thenReturn(Optional.of(usuario("operador2", Rol.OPERADOR, "1234", false)));
        assertThat(servicio.recuperar("operador2@aquasample.test").codigo()).isNull();
        verify(codigos, never()).save(any());
    }

    @Test
    void sinModoDemostracion_laRespuestaNoTraeElCodigo() {
        AuthService produccion = new AuthService(usuarios, codigos, encoder, jwt, reloj, false, 15, 5);
        when(usuarios.findByCorreoIgnoreCase("operador1@aquasample.test"))
                .thenReturn(Optional.of(usuario("operador1", Rol.OPERADOR, "1234", true)));
        assertThat(produccion.recuperar("operador1@aquasample.test").codigo()).isNull();
        verify(codigos).save(any());
    }

    // ---------- Restablecer ----------

    private CodigoRecuperacion codigoVigente(String valor) {
        CodigoRecuperacion c = new CodigoRecuperacion();
        c.setId(10L);
        c.setUsuarioId(1L);
        c.setCodigoHash(encoder.encode(valor));
        c.setCreadoEn(Fechas.ahora(reloj));
        c.setVenceEn(Fechas.ahora(reloj).plusMinutes(15));
        return c;
    }

    private Usuario prepararRestablecer(CodigoRecuperacion c) {
        Usuario u = usuario("operador1", Rol.OPERADOR, "1234", true);
        when(usuarios.findByCorreoIgnoreCase("operador1@aquasample.test")).thenReturn(Optional.of(u));
        when(codigos.findFirstByUsuarioIdOrderByIdDesc(1L)).thenReturn(Optional.of(c));
        return u;
    }

    @Test
    void restablecerConCodigoValido_cambiaLaClaveYGastaElCodigo() {
        CodigoRecuperacion c = codigoVigente("123456");
        Usuario u = prepararRestablecer(c);

        servicio.restablecer(new RestablecerRequest("operador1@aquasample.test", "123456", "NuevaClave1"));

        assertThat(encoder.matches("NuevaClave1", u.getClaveHash())).isTrue();
        assertThat(encoder.matches("1234", u.getClaveHash())).isFalse();
        assertThat(c.isUsado()).isTrue();
    }

    @Test
    void restablecerConCodigoVencido_da400() {
        CodigoRecuperacion c = codigoVigente("123456");
        Usuario u = prepararRestablecer(c);
        String hashOriginal = u.getClaveHash();
        reloj.adelantar(Duration.ofMinutes(15).plusSeconds(1));

        assertThatThrownBy(() -> servicio.restablecer(new RestablecerRequest("operador1@aquasample.test", "123456", "NuevaClave1")))
                .isInstanceOf(CodigoInvalidoException.class).hasMessageContaining("vencio");
        assertThat(u.getClaveHash()).isEqualTo(hashOriginal);
    }

    @Test
    void restablecerConCodigoYaUsado_da400() {
        CodigoRecuperacion c = codigoVigente("123456");
        prepararRestablecer(c);
        servicio.restablecer(new RestablecerRequest("operador1@aquasample.test", "123456", "NuevaClave1"));

        assertThatThrownBy(() -> servicio.restablecer(new RestablecerRequest("operador1@aquasample.test", "123456", "OtraClave22")))
                .isInstanceOf(CodigoInvalidoException.class).hasMessageContaining("ya fue usado");
    }

    @Test
    void restablecerConCodigoIncorrecto_sumaIntentosYAlQuintoLoInvalida() {
        CodigoRecuperacion c = codigoVigente("123456");
        prepararRestablecer(c);
        RestablecerRequest malo = new RestablecerRequest("operador1@aquasample.test", "000000", "NuevaClave1");

        for (int i = 1; i <= 4; i++) {
            assertThatThrownBy(() -> servicio.restablecer(malo)).hasMessage("El codigo no es correcto");
        }
        assertThat(c.getIntentos()).isEqualTo(4);
        assertThatThrownBy(() -> servicio.restablecer(malo)).hasMessageContaining("Demasiados intentos");
        assertThat(c.isUsado()).isTrue();
        // Ni siquiera el codigo correcto sirve despues.
        assertThatThrownBy(() -> servicio.restablecer(new RestablecerRequest("operador1@aquasample.test", "123456", "NuevaClave1")))
                .isInstanceOf(CodigoInvalidoException.class);
    }

    @Test
    void restablecerConCorreoInexistente_da400() {
        when(usuarios.findByCorreoIgnoreCase(anyString())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> servicio.restablecer(new RestablecerRequest("nadie@aquasample.test", "123456", "NuevaClave1")))
                .isInstanceOf(CodigoInvalidoException.class).hasMessage("El codigo no es valido");
    }

    @Test
    void restablecerSinHaberPedidoCodigo_da400() {
        when(usuarios.findByCorreoIgnoreCase("operador1@aquasample.test"))
                .thenReturn(Optional.of(usuario("operador1", Rol.OPERADOR, "1234", true)));
        when(codigos.findFirstByUsuarioIdOrderByIdDesc(1L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> servicio.restablecer(new RestablecerRequest("operador1@aquasample.test", "123456", "NuevaClave1")))
                .isInstanceOf(CodigoInvalidoException.class);
    }
}
