package com.aquasample.usuarios.controller;

import com.aquasample.usuarios.dto.LoginResponse;
import com.aquasample.usuarios.dto.RecuperarResponse;
import com.aquasample.usuarios.dto.UsuarioResponse;
import com.aquasample.usuarios.exception.CodigoInvalidoException;
import com.aquasample.usuarios.exception.ConflictoException;
import com.aquasample.usuarios.exception.CredencialesInvalidasException;
import com.aquasample.usuarios.exception.CuentaBloqueadaException;
import com.aquasample.usuarios.model.Rol;
import com.aquasample.usuarios.model.Usuario;
import com.aquasample.usuarios.security.JwtService;
import com.aquasample.usuarios.service.AuthService;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.matchesPattern;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Capa HTTP de /api/auth: validaciones, codigos y formato de error (servicio simulado). */
@WebMvcTest(AuthController.class)
class AuthControllerTest {

    private static final String REGISTRO = """
            {"nombreUsuario":"operador3","nombreCompleto":"Operador Demo 03",
             "correo":"operador3@aquasample.test","clave":"Clave2026"}""";

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private AuthService servicio;
    @MockitoBean
    private JwtService jwt;

    static void esError(ResultActions r, int codigo) throws Exception {
        r.andExpect(status().is(codigo))
                .andExpect(jsonPath("$.status").value(codigo))
                .andExpect(jsonPath("$.error").isNotEmpty())
                .andExpect(jsonPath("$.mensajes[0]").isNotEmpty())
                .andExpect(jsonPath("$.fecha").value(matchesPattern("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}")));
    }

    private ResultActions postJson(String ruta, String json) throws Exception {
        return mvc.perform(post(ruta).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    static Usuario usuario(Rol rol) {
        Usuario u = new Usuario();
        u.setId(6L);
        u.setCodigo("U6");
        u.setNombreUsuario("operador3");
        u.setNombreCompleto("Operador Demo 03");
        u.setCorreo("operador3@aquasample.test");
        u.setClaveHash("$2a$10$hashquenuncadebesalir");
        u.setRol(rol);
        u.setActivo(true);
        u.setCreadoEn(LocalDateTime.of(2026, 12, 9, 10, 0));
        u.setActualizadoEn(LocalDateTime.of(2026, 12, 9, 10, 0));
        return u;
    }

    @Test
    void registroValido_da201SinClave() throws Exception {
        when(servicio.registrar(any())).thenReturn(usuario(Rol.OPERADOR));
        postJson("/api/auth/registro", REGISTRO)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/usuarios/6"))
                .andExpect(jsonPath("$.codigo").value("U6"))
                .andExpect(jsonPath("$.rol").value("OPERADOR"))
                .andExpect(jsonPath("$.pantallaInicial").value("inicio"))
                .andExpect(jsonPath("$.permisos", hasItem("REGISTRAR_MUESTRA")))
                .andExpect(jsonPath("$.claveHash").doesNotExist())
                .andExpect(jsonPath("$.clave").doesNotExist());
    }

    @Test
    void registroConClaveDebil_da400ConCadaRegla() throws Exception {
        ResultActions r = postJson("/api/auth/registro", REGISTRO.replace("Clave2026", "abc"));
        esError(r, 400);
        r.andExpect(jsonPath("$.mensajes", containsInAnyOrder(
                "clave: La clave debe tener entre 8 y 64 caracteres",
                "clave: La clave debe tener al menos un numero")));
        verify(servicio, never()).registrar(any());
    }

    @ParameterizedTest
    @CsvSource({
            "Clave2026,clavesinnumero,clave: La clave debe tener al menos un numero",
            "Clave2026,12345678,clave: La clave debe tener al menos una letra",
            "operador3@aquasample.test,correo-sin-arroba,correo: El correo no tiene un formato valido",
            "operador3@aquasample.test,a@b,correo: El correo no tiene un formato valido",
            "\"operador3\",\"op 3\",'nombreUsuario: El nombre de usuario solo puede tener letras, numeros, punto, guion y guion bajo, sin espacios'",
            "\"operador3\",\"ab\",nombreUsuario: El nombre de usuario debe tener entre 3 y 30 caracteres"})
    void registroConDatoInvalido_da400(String original, String malo, String mensaje) throws Exception {
        ResultActions r = postJson("/api/auth/registro", REGISTRO.replace(original, malo));
        esError(r, 400);
        r.andExpect(jsonPath("$.mensajes", hasItem(mensaje)));
    }

    @Test
    void registroDuplicado_da409() throws Exception {
        when(servicio.registrar(any())).thenThrow(new ConflictoException("El nombre de usuario ya existe"));
        ResultActions r = postJson("/api/auth/registro", REGISTRO);
        esError(r, 409);
        r.andExpect(jsonPath("$.mensajes[0]").value("El nombre de usuario ya existe"));
    }

    @Test
    void registroQueChocaConUnDatoUnicoEnLaBase_da409() throws Exception {
        when(servicio.registrar(any())).thenThrow(new DataIntegrityViolationException("repetido",
                new ConstraintViolationException("repetido", new SQLException("duplicado"),
                        ConstraintViolationException.ConstraintKind.UNIQUE, "UK_CORREO")));
        ResultActions r = postJson("/api/auth/registro", REGISTRO);
        esError(r, 409);
        r.andExpect(jsonPath("$.mensajes[0]").value("El nombre de usuario o el correo ya estan registrados"));
    }

    @Test
    void otraRestriccionDeLaBase_da500YNoDiceQueEstaRepetido() throws Exception {
        when(servicio.registrar(any())).thenThrow(new DataIntegrityViolationException("nulo",
                new ConstraintViolationException("nulo", new SQLException("no permite NULL"),
                        ConstraintViolationException.ConstraintKind.OTHER, "CODIGO")));
        ResultActions r = postJson("/api/auth/registro", REGISTRO);
        esError(r, 500);
        r.andExpect(jsonPath("$.mensajes[0]").value("Error interno del servidor"));
    }

    @Test
    void loginCorrecto_da200ConTokenYUsuario() throws Exception {
        when(servicio.login(any())).thenReturn(new LoginResponse("abc.def.ghi", "Bearer",
                Instant.parse("2026-12-09T21:00:00Z"), UsuarioResponse.desde(usuario(Rol.ADMINISTRADOR))));
        postJson("/api/auth/login", "{\"usuario\":\"admin1\",\"clave\":\"1234\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("abc.def.ghi"))
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                // Fechas en ISO-8601 UTC con Z, sin fracciones de segundo
                .andExpect(jsonPath("$.expiraEn").value("2026-12-09T21:00:00Z"))
                .andExpect(jsonPath("$.usuario.creadoEn").value("2026-12-09T10:00:00Z"))
                .andExpect(jsonPath("$.usuario.actualizadoEn").value("2026-12-09T10:00:00Z"))
                .andExpect(jsonPath("$.usuario.rol").value("ADMINISTRADOR"))
                .andExpect(jsonPath("$.usuario.pantallaInicial").value("administracion"))
                .andExpect(jsonPath("$.usuario.permisos", hasItem("GESTIONAR_USUARIOS")))
                .andExpect(jsonPath("$.usuario.claveHash").doesNotExist());
    }

    @Test
    void loginSinDatos_da400() throws Exception {
        esError(postJson("/api/auth/login", "{\"usuario\":\"\",\"clave\":\"\"}"), 400);
        esError(postJson("/api/auth/login", "no es json"), 400);
    }

    @Test
    void loginConClaveIncorrecta_da401() throws Exception {
        when(servicio.login(any())).thenThrow(new CredencialesInvalidasException());
        ResultActions r = postJson("/api/auth/login", "{\"usuario\":\"admin1\",\"clave\":\"mala\"}");
        esError(r, 401);
        r.andExpect(jsonPath("$.mensajes[0]").value("Usuario o clave incorrectos"));
    }

    @Test
    void loginDeCuentaBloqueada_da403() throws Exception {
        when(servicio.login(any())).thenThrow(new CuentaBloqueadaException());
        ResultActions r = postJson("/api/auth/login", "{\"usuario\":\"operador2\",\"clave\":\"1234\"}");
        esError(r, 403);
        r.andExpect(jsonPath("$.mensajes[0]").value("Tu cuenta esta bloqueada. Contacta a un administrador"));
    }

    @Test
    void recuperar_da200ConCodigoEnModoDemo() throws Exception {
        when(servicio.recuperar(anyString())).thenReturn(new RecuperarResponse("Si el correo esta registrado...", 15, "123456"));
        postJson("/api/auth/recuperar", "{\"correo\":\"operador1@aquasample.test\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value("123456"))
                .andExpect(jsonPath("$.minutosVigencia").value(15));
    }

    @Test
    void recuperarDeCorreoInexistente_da200SinCampoCodigo() throws Exception {
        when(servicio.recuperar(anyString())).thenReturn(new RecuperarResponse("Si el correo esta registrado...", 15, null));
        postJson("/api/auth/recuperar", "{\"correo\":\"nadie@aquasample.test\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensaje").isNotEmpty())
                .andExpect(jsonPath("$.codigo").doesNotExist());
    }

    @Test
    void restablecerConCodigoMalFormado_da400() throws Exception {
        ResultActions r = postJson("/api/auth/restablecer",
                "{\"correo\":\"operador1@aquasample.test\",\"codigo\":\"12ab\",\"nuevaClave\":\"NuevaClave1\"}");
        esError(r, 400);
        r.andExpect(jsonPath("$.mensajes", hasItem("codigo: El codigo debe tener 6 digitos")));
    }

    @Test
    void restablecerConCodigoVencido_da400() throws Exception {
        doThrow(new CodigoInvalidoException("El codigo vencio. Solicita uno nuevo")).when(servicio).restablecer(any());
        ResultActions r = postJson("/api/auth/restablecer",
                "{\"correo\":\"operador1@aquasample.test\",\"codigo\":\"123456\",\"nuevaClave\":\"NuevaClave1\"}");
        esError(r, 400);
        r.andExpect(jsonPath("$.mensajes[0]").value("El codigo vencio. Solicita uno nuevo"));
    }

    @Test
    void restablecerCorrecto_da200() throws Exception {
        postJson("/api/auth/restablecer",
                "{\"correo\":\"operador1@aquasample.test\",\"codigo\":\"123456\",\"nuevaClave\":\"NuevaClave1\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensaje").isNotEmpty());
    }

    @Test
    void losEndpointsDeAuthSonPublicos_noPidenToken() throws Exception {
        when(servicio.recuperar(anyString())).thenReturn(new RecuperarResponse("m", 15, null));
        postJson("/api/auth/recuperar", "{\"correo\":\"operador1@aquasample.test\"}").andExpect(status().isOk());
        verify(jwt, never()).validar(anyString());
    }
}
