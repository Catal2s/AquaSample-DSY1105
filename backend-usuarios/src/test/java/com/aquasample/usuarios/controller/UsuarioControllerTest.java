package com.aquasample.usuarios.controller;

import com.aquasample.usuarios.exception.AccesoDenegadoException;
import com.aquasample.usuarios.exception.ConflictoException;
import com.aquasample.usuarios.exception.CuentaBloqueadaException;
import com.aquasample.usuarios.exception.NoAutenticadoException;
import com.aquasample.usuarios.exception.RecursoNoEncontradoException;
import com.aquasample.usuarios.model.Rol;
import com.aquasample.usuarios.security.JwtService;
import com.aquasample.usuarios.security.SesionUsuario;
import com.aquasample.usuarios.service.UsuarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;

import static com.aquasample.usuarios.controller.AuthControllerTest.esError;
import static com.aquasample.usuarios.controller.AuthControllerTest.usuario;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Capa HTTP de /api/usuarios: el token (401) y el formato de las respuestas (servicio simulado). */
@WebMvcTest(UsuarioController.class)
class UsuarioControllerTest {

    private static final SesionUsuario ADMIN = new SesionUsuario(5L, "U5", "admin1", Rol.ADMINISTRADOR);

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private UsuarioService servicio;
    @MockitoBean
    private JwtService jwt;

    @BeforeEach
    void preparar() {
        when(jwt.validar("token-admin")).thenReturn(ADMIN);
        when(jwt.validar("token-malo")).thenThrow(new NoAutenticadoException("El token no es valido o ya vencio. Inicia sesion de nuevo"));
    }

    private ResultActions conToken(MockHttpServletRequestBuilder req) throws Exception {
        return mvc.perform(req.header("Authorization", "Bearer token-admin"));
    }

    // ---------- Nombres ----------

    @Test
    void nombres_da200SoloConCodigoYNombreCompleto() throws Exception {
        when(servicio.nombres(ADMIN)).thenReturn(List.of(usuario(Rol.OPERADOR)));
        conToken(get("/api/usuarios/nombres"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].codigo").value("U6"))
                .andExpect(jsonPath("$[0].nombreCompleto").value("Operador Demo 03"))
                // No expone nada mas de la cuenta
                .andExpect(jsonPath("$[0].*", hasSize(2)))
                .andExpect(jsonPath("$[0].correo").doesNotExist())
                .andExpect(jsonPath("$[0].rol").doesNotExist())
                .andExpect(jsonPath("$[0].activo").doesNotExist())
                .andExpect(jsonPath("$[0].id").doesNotExist())
                .andExpect(jsonPath("$[0].claveHash").doesNotExist());
    }

    @Test
    void nombres_noChocaConLasRutasDeId() throws Exception {
        // DELETE /nombres cae en DELETE /{id} con un id no numerico: 400, sin llamar al servicio.
        esError(conToken(delete("/api/usuarios/nombres")), 400);
        verify(servicio, never()).eliminar(any(), anyLong());
    }

    // ---------- 401 ----------

    @ParameterizedTest
    @ValueSource(strings = {"/api/usuarios/me", "/api/usuarios", "/api/usuarios?rol=OPERADOR", "/api/usuarios/nombres"})
    void sinToken_da401(String ruta) throws Exception {
        ResultActions r = mvc.perform(get(ruta));
        esError(r, 401);
        r.andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.mensajes[0]").value("Falta el token: envia el header Authorization: Bearer <token>"));
        verifyNoInteractions(servicio);
    }

    @Test
    void sinTokenEnEscrituras_da401() throws Exception {
        esError(mvc.perform(patch("/api/usuarios/1/rol").contentType(MediaType.APPLICATION_JSON).content("{\"rol\":\"SUPERVISOR\"}")), 401);
        esError(mvc.perform(patch("/api/usuarios/1/activo").contentType(MediaType.APPLICATION_JSON).content("{\"activo\":false}")), 401);
        esError(mvc.perform(delete("/api/usuarios/1")), 401);
        esError(mvc.perform(post("/api/usuarios/me/clave").contentType(MediaType.APPLICATION_JSON).content("{}")), 401);
        verifyNoInteractions(servicio);
    }

    @Test
    void conTokenInvalido_da401() throws Exception {
        ResultActions r = mvc.perform(get("/api/usuarios/me").header("Authorization", "Bearer token-malo"));
        esError(r, 401);
        r.andExpect(jsonPath("$.mensajes[0]").value("El token no es valido o ya vencio. Inicia sesion de nuevo"));
    }

    @Test
    void conOtroEsquemaQueNoEsBearer_da401() throws Exception {
        esError(mvc.perform(get("/api/usuarios/me").header("Authorization", "Basic YWRtaW4xOjEyMzQ=")), 401);
        verify(jwt, never()).validar(any());
    }

    // ---------- Perfil ----------

    @Test
    void me_conToken_devuelveElPerfilSinClave() throws Exception {
        when(servicio.perfil(ADMIN)).thenReturn(usuario(Rol.ADMINISTRADOR));
        conToken(get("/api/usuarios/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombreUsuario").value("operador3"))
                .andExpect(jsonPath("$.rol").value("ADMINISTRADOR"))
                .andExpect(jsonPath("$.rolNombre").value("Administrador"))
                .andExpect(jsonPath("$.claveHash").doesNotExist());
    }

    @Test
    void elPrefijoBearerNoDistingueMayusculas() throws Exception {
        when(servicio.perfil(ADMIN)).thenReturn(usuario(Rol.ADMINISTRADOR));
        mvc.perform(get("/api/usuarios/me").header("Authorization", "bearer token-admin")).andExpect(status().isOk());
    }

    @Test
    void me_deCuentaBloqueada_da403() throws Exception {
        when(servicio.perfil(ADMIN)).thenThrow(new CuentaBloqueadaException());
        esError(conToken(get("/api/usuarios/me")), 403);
    }

    @Test
    void editarPerfilConCorreoInvalido_da400() throws Exception {
        ResultActions r = conToken(put("/api/usuarios/me").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombreCompleto\":\"Admin\",\"correo\":\"no-es-correo\"}"));
        esError(r, 400);
        r.andExpect(jsonPath("$.mensajes", hasItem("correo: El correo no tiene un formato valido")));
    }

    @Test
    void editarPerfil_da200() throws Exception {
        when(servicio.actualizarPerfil(eq(ADMIN), any())).thenReturn(usuario(Rol.ADMINISTRADOR));
        conToken(put("/api/usuarios/me").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombreCompleto\":\"Operador Demo 03\",\"correo\":\"operador3@aquasample.test\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.correo").value("operador3@aquasample.test"));
    }

    @Test
    void cambiarClaveConNuevaDebil_da400() throws Exception {
        ResultActions r = conToken(post("/api/usuarios/me/clave").contentType(MediaType.APPLICATION_JSON)
                .content("{\"claveActual\":\"1234\",\"nuevaClave\":\"corta1\"}"));
        esError(r, 400);
        r.andExpect(jsonPath("$.mensajes", hasItem("nuevaClave: La clave debe tener entre 8 y 64 caracteres")));
    }

    @Test
    void cambiarClave_da200ConMensaje() throws Exception {
        conToken(post("/api/usuarios/me/clave").contentType(MediaType.APPLICATION_JSON)
                .content("{\"claveActual\":\"1234\",\"nuevaClave\":\"NuevaClave1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensaje").value("La clave se cambio correctamente"));
    }

    // ---------- Administracion ----------

    @Test
    void listar_pasaLosFiltros() throws Exception {
        when(servicio.listar(ADMIN, Rol.OPERADOR, true)).thenReturn(List.of(usuario(Rol.OPERADOR)));
        conToken(get("/api/usuarios").param("rol", "OPERADOR").param("activo", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].codigo").value("U6"))
                .andExpect(jsonPath("$[0].claveHash").doesNotExist());
    }

    @Test
    void listarConRolInexistente_da400() throws Exception {
        ResultActions r = conToken(get("/api/usuarios").param("rol", "JEFE"));
        esError(r, 400);
        r.andExpect(jsonPath("$.mensajes[0]").value("El parametro rol tiene un valor invalido"));
    }

    @Test
    void listarSinPermiso_da403() throws Exception {
        when(servicio.listar(any(), any(), any()))
                .thenThrow(new AccesoDenegadoException("Tu rol (Operador de muestreo) no tiene permiso para gestionar usuarios"));
        esError(conToken(get("/api/usuarios")), 403);
    }

    @Test
    void cambiarRol_da200() throws Exception {
        when(servicio.cambiarRol(ADMIN, 6L, Rol.SUPERVISOR)).thenReturn(usuario(Rol.SUPERVISOR));
        conToken(patch("/api/usuarios/6/rol").contentType(MediaType.APPLICATION_JSON).content("{\"rol\":\"SUPERVISOR\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("SUPERVISOR"))
                .andExpect(jsonPath("$.pantallaInicial").value("bandeja"));
    }

    @Test
    void cambiarRolConValorInvalido_da400() throws Exception {
        esError(conToken(patch("/api/usuarios/6/rol").contentType(MediaType.APPLICATION_JSON).content("{\"rol\":\"JEFE\"}")), 400);
        esError(conToken(patch("/api/usuarios/6/rol").contentType(MediaType.APPLICATION_JSON).content("{}")), 400);
        verify(servicio, never()).cambiarRol(any(), anyLong(), any());
    }

    @Test
    void cambiarRolPropio_da409() throws Exception {
        when(servicio.cambiarRol(ADMIN, 5L, Rol.OPERADOR))
                .thenThrow(new ConflictoException("No puedes cambiar tu propio rol: pidele a otro administrador que lo haga"));
        esError(conToken(patch("/api/usuarios/5/rol").contentType(MediaType.APPLICATION_JSON).content("{\"rol\":\"OPERADOR\"}")), 409);
    }

    @Test
    void bloquear_da200() throws Exception {
        var bloqueado = usuario(Rol.OPERADOR);
        bloqueado.setActivo(false);
        when(servicio.cambiarActivo(ADMIN, 6L, false)).thenReturn(bloqueado);
        conToken(patch("/api/usuarios/6/activo").contentType(MediaType.APPLICATION_JSON).content("{\"activo\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));
    }

    @Test
    void bloquearSinValor_da400() throws Exception {
        esError(conToken(patch("/api/usuarios/6/activo").contentType(MediaType.APPLICATION_JSON).content("{}")), 400);
        verify(servicio, never()).cambiarActivo(any(), anyLong(), anyBoolean());
    }

    @Test
    void eliminar_da204() throws Exception {
        conToken(delete("/api/usuarios/6")).andExpect(status().isNoContent());
        verify(servicio).eliminar(ADMIN, 6L);
    }

    @Test
    void eliminarInexistente_da404() throws Exception {
        doThrow(new RecursoNoEncontradoException("No existe el usuario con id 99")).when(servicio).eliminar(ADMIN, 99L);
        esError(conToken(delete("/api/usuarios/99")), 404);
    }

    @Test
    void idNoNumerico_da400() throws Exception {
        esError(conToken(delete("/api/usuarios/U6")), 400);
    }
}
