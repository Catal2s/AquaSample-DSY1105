package com.aquasample.usuarios;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Instant;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Prueba de punta a punta con todo real: base H2 en memoria, BCrypt, JWT, interceptor y servicios.
 * Cada prueba usa usuarios distintos para no depender del orden.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:usuarios-test;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class FlujoUsuariosIntegracionTest {

    /** ISO-8601 en UTC con Z y sin fracciones: 2026-12-10T06:59:20Z */
    private static final String PATRON = "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}Z";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;

    private ResultActions enviar(MockHttpServletRequestBuilder req, String cuerpo) throws Exception {
        return mvc.perform(req.contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private String login(String usuario, String clave) throws Exception {
        String respuesta = enviar(post("/api/auth/login"), "{\"usuario\":\"" + usuario + "\",\"clave\":\"" + clave + "\"}")
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(respuesta).get("token").asText();
    }

    private static MockHttpServletRequestBuilder conToken(MockHttpServletRequestBuilder req, String token) {
        return req.header("Authorization", "Bearer " + token);
    }

    private long idDe(String token) throws Exception {
        String r = mvc.perform(conToken(get("/api/usuarios/me"), token)).andReturn().getResponse().getContentAsString();
        return json.readTree(r).get("id").asLong();
    }

    @Test
    void losUsuariosDemoExistenConLosCodigosDeLaApp() throws Exception {
        String admin = login("admin1", "1234");
        mvc.perform(conToken(get("/api/usuarios"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].codigo").value("U1"))
                .andExpect(jsonPath("$[0].nombreUsuario").value("operador1"))
                .andExpect(jsonPath("$[1].codigo").value("U2"))
                .andExpect(jsonPath("$[2].nombreUsuario").value("supervisor1"))
                .andExpect(jsonPath("$[3].nombreUsuario").value("analista1"))
                .andExpect(jsonPath("$[4].nombreUsuario").value("admin1"))
                .andExpect(jsonPath("$[4].codigo").value("U5"));
        mvc.perform(conToken(get("/api/usuarios").param("rol", "SUPERVISOR"), admin))
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void registroLoginPerfilRecuperacionYNuevaClave() throws Exception {
        enviar(post("/api/auth/registro"), """
                {"nombreUsuario":"flujo1","nombreCompleto":"Usuario Flujo","correo":"flujo1@aquasample.test","clave":"Clave2026"}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rol").value("OPERADOR"))
                .andExpect(jsonPath("$.codigo", startsWith("U")));
        enviar(post("/api/auth/registro"), """
                {"nombreUsuario":"FLUJO1","nombreCompleto":"Repetido","correo":"otro@aquasample.test","clave":"Clave2026"}""")
                .andExpect(status().isConflict());

        String token = login("flujo1", "Clave2026");
        mvc.perform(conToken(get("/api/usuarios/me"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.correo").value("flujo1@aquasample.test"))
                .andExpect(jsonPath("$.claveHash").doesNotExist());
        enviar(conToken(put("/api/usuarios/me"), token), "{\"nombreCompleto\":\"Usuario Flujo Editado\",\"correo\":\"flujo1@aquasample.test\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombreCompleto").value("Usuario Flujo Editado"));

        String codigo = json.readTree(enviar(post("/api/auth/recuperar"), "{\"correo\":\"flujo1@aquasample.test\"}")
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).get("codigo").asText();

        enviar(post("/api/auth/restablecer"),
                "{\"correo\":\"flujo1@aquasample.test\",\"codigo\":\"" + codigo + "\",\"nuevaClave\":\"OtraClave99\"}")
                .andExpect(status().isOk());
        // El codigo ya no sirve una segunda vez.
        enviar(post("/api/auth/restablecer"),
                "{\"correo\":\"flujo1@aquasample.test\",\"codigo\":\"" + codigo + "\",\"nuevaClave\":\"OtraClave77\"}")
                .andExpect(status().isBadRequest());

        enviar(post("/api/auth/login"), "{\"usuario\":\"flujo1\",\"clave\":\"Clave2026\"}").andExpect(status().isUnauthorized());
        login("flujo1@aquasample.test", "OtraClave99");
    }

    @Test
    void cambiarClaveConLaClaveActual() throws Exception {
        String token = login("analista1", "1234");
        enviar(conToken(post("/api/usuarios/me/clave"), token), "{\"claveActual\":\"mala\",\"nuevaClave\":\"Analista2026\"}")
                .andExpect(status().isBadRequest());
        enviar(conToken(post("/api/usuarios/me/clave"), token), "{\"claveActual\":\"1234\",\"nuevaClave\":\"Analista2026\"}")
                .andExpect(status().isOk());
        login("analista1", "Analista2026");
    }

    @Test
    void sinTokenOConTokenFalso_da401() throws Exception {
        mvc.perform(get("/api/usuarios/me")).andExpect(status().isUnauthorized());
        mvc.perform(conToken(get("/api/usuarios/me"), "eyJhbGciOiJIUzI1NiJ9.e30.firmafalsa")).andExpect(status().isUnauthorized());
    }

    @Test
    void unOperadorNoPuedeAdministrar_da403() throws Exception {
        String token = login("operador1", "1234");
        mvc.perform(conToken(get("/api/usuarios"), token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensajes[0]").value("Tu rol (Operador de muestreo) no tiene permiso para gestionar usuarios"));
        enviar(conToken(patch("/api/usuarios/1/rol"), token), "{\"rol\":\"ADMINISTRADOR\"}").andExpect(status().isForbidden());
    }

    @Test
    void administradorCambiaRolBloqueaYElBloqueoAplicaDeInmediato() throws Exception {
        enviar(post("/api/auth/registro"), """
                {"nombreUsuario":"bloq1","nombreCompleto":"Para Bloquear","correo":"bloq1@aquasample.test","clave":"Clave2026"}""")
                .andExpect(status().isCreated());
        String tokenUsuario = login("bloq1", "Clave2026");
        long id = idDe(tokenUsuario);
        String admin = login("admin1", "1234");

        enviar(conToken(patch("/api/usuarios/" + id + "/rol"), admin), "{\"rol\":\"SUPERVISOR\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("SUPERVISOR"))
                .andExpect(jsonPath("$.permisos", hasItem("REVISAR_MUESTRA")));

        enviar(conToken(patch("/api/usuarios/" + id + "/activo"), admin), "{\"activo\":false}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));

        // No puede iniciar sesion y su token anterior deja de servir.
        enviar(post("/api/auth/login"), "{\"usuario\":\"bloq1\",\"clave\":\"Clave2026\"}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensajes[0]").value("Tu cuenta esta bloqueada. Contacta a un administrador"));
        mvc.perform(conToken(get("/api/usuarios/me"), tokenUsuario)).andExpect(status().isForbidden());

        mvc.perform(conToken(delete("/api/usuarios/" + id), admin)).andExpect(status().isNoContent());
        mvc.perform(conToken(get("/api/usuarios/me"), tokenUsuario)).andExpect(status().isUnauthorized());
        mvc.perform(conToken(delete("/api/usuarios/" + id), admin)).andExpect(status().isNotFound());
    }

    @Test
    void elUnicoAdministradorNoPuedeQuitarseElRolBloquearseNiEliminarse() throws Exception {
        String admin = login("admin1", "1234");
        long id = idDe(admin);
        enviar(conToken(patch("/api/usuarios/" + id + "/rol"), admin), "{\"rol\":\"OPERADOR\"}").andExpect(status().isConflict());
        enviar(conToken(patch("/api/usuarios/" + id + "/activo"), admin), "{\"activo\":false}").andExpect(status().isConflict());
        mvc.perform(conToken(delete("/api/usuarios/" + id), admin)).andExpect(status().isConflict());
        mvc.perform(conToken(get("/api/usuarios/me"), admin))
                .andExpect(jsonPath("$.rol").value("ADMINISTRADOR"))
                .andExpect(jsonPath("$.activo").value(true));
    }

    // ---------- Nombres de operadores ----------

    /**
     * Registra una cuenta propia de la prueba (no depende de las claves de los usuarios demo) y le da el rol.
     * La prueba la elimina al final con [eliminar], para no cambiar los conteos de las otras pruebas.
     */
    private String cuentaConRol(String nombreUsuario, String rol) throws Exception {
        enviar(post("/api/auth/registro"), "{\"nombreUsuario\":\"" + nombreUsuario + "\",\"nombreCompleto\":\"Cuenta "
                + nombreUsuario + "\",\"correo\":\"" + nombreUsuario + "@aquasample.test\",\"clave\":\"Clave2026\"}")
                .andExpect(status().isCreated());
        String token = login(nombreUsuario, "Clave2026");
        enviar(conToken(patch("/api/usuarios/" + idDe(token) + "/rol"), login("admin1", "1234")), "{\"rol\":\"" + rol + "\"}")
                .andExpect(status().isOk());
        return token;
    }

    @ParameterizedTest
    @ValueSource(strings = {"OPERADOR", "SUPERVISOR", "ANALISTA", "ADMINISTRADOR"})
    void nombres_cualquierRolConToken_veCodigoYNombreSinDatosDeLaCuenta(String rol) throws Exception {
        String token = cuentaConRol("nombres" + rol.toLowerCase(), rol);
        try {
            verNombres(token);
        } finally {
            eliminar(token);
        }
    }

    private void eliminar(String token) throws Exception {
        mvc.perform(conToken(delete("/api/usuarios/" + idDe(token)), login("admin1", "1234"))).andExpect(status().isNoContent());
    }

    private void verNombres(String token) throws Exception {
        mvc.perform(conToken(get("/api/usuarios/nombres"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.codigo == 'U1')].nombreCompleto", hasItem("Operador Demo 01")))
                .andExpect(jsonPath("$[?(@.codigo == 'U4')].nombreCompleto", hasItem("Analista Demo")))
                .andExpect(jsonPath("$[0].*", hasSize(2)))
                .andExpect(jsonPath("$[*].correo", hasSize(0)))
                .andExpect(jsonPath("$[*].rol", hasSize(0)))
                .andExpect(jsonPath("$[*].activo", hasSize(0)));
    }

    @Test
    void nombres_sinToken_da401() throws Exception {
        mvc.perform(get("/api/usuarios/nombres")).andExpect(status().isUnauthorized());
    }

    @Test
    void nombres_incluyeALosBloqueados() throws Exception {
        enviar(post("/api/auth/registro"), """
                {"nombreUsuario":"nombre1","nombreCompleto":"Operador Bloqueado","correo":"nombre1@aquasample.test","clave":"Clave2026"}""")
                .andExpect(status().isCreated());
        String tokenBloqueado = login("nombre1", "Clave2026");
        long id = idDe(tokenBloqueado);
        enviar(conToken(patch("/api/usuarios/" + id + "/activo"), login("admin1", "1234")), "{\"activo\":false}")
                .andExpect(status().isOk());

        mvc.perform(conToken(get("/api/usuarios/nombres"), login("operador1", "1234")))
                .andExpect(jsonPath("$[?(@.codigo == 'U" + id + "')].nombreCompleto", hasItem("Operador Bloqueado")));
        mvc.perform(conToken(delete("/api/usuarios/" + id), login("admin1", "1234"))).andExpect(status().isNoContent());
    }

    // ---------- Fechas ----------

    @Test
    void lasFechasVanEnUtcConZYExpiraEnCalzaConElToken() throws Exception {
        String tokenPrueba = cuentaConRol("fechas1", "ANALISTA");
        String respuesta = enviar(post("/api/auth/login"), "{\"usuario\":\"fechas1\",\"clave\":\"Clave2026\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expiraEn").value(matchesPattern(PATRON)))
                .andExpect(jsonPath("$.usuario.creadoEn").value(matchesPattern(PATRON)))
                .andExpect(jsonPath("$.usuario.actualizadoEn").value(matchesPattern(PATRON)))
                .andReturn().getResponse().getContentAsString();
        JsonNode login = json.readTree(respuesta);

        // expiraEn es el mismo instante que el exp del token (segundos desde 1970, UTC)
        String carga = login.get("token").asText().split("[.]")[1];
        long exp = json.readTree(Base64.getUrlDecoder().decode(carga)).get("exp").asLong();
        assertThat(Instant.parse(login.get("expiraEn").asText())).isEqualTo(Instant.ofEpochSecond(exp));
        eliminar(tokenPrueba);
    }

    @Test
    void rolesEsPublico() throws Exception {
        mvc.perform(get("/api/roles")).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(4)));
    }
}
