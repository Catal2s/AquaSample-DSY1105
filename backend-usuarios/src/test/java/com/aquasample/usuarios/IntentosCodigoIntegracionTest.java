package com.aquasample.usuarios;

import com.aquasample.usuarios.model.CodigoRecuperacion;
import com.aquasample.usuarios.model.Rol;
import com.aquasample.usuarios.model.Usuario;
import com.aquasample.usuarios.repository.CodigoRecuperacionRepository;
import com.aquasample.usuarios.repository.UsuarioRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Codigo de recuperacion contra la base H2 real: que se guarde cifrado y que el
 * limite de intentos sobreviva al rollback de la transaccion (noRollbackFor).
 * Cada prueba usa un usuario distinto para no depender del orden.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:usuarios-intentos;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class IntentosCodigoIntegracionTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private UsuarioRepository usuarios;
    @Autowired
    private CodigoRecuperacionRepository codigos;
    @Autowired
    private PasswordEncoder encoder;

    private String recuperar(String correo) throws Exception {
        String r = mvc.perform(post("/api/auth/recuperar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"" + correo + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(r).get("codigo").asText();
    }

    private ResultActions restablecer(String correo, String codigo, String nuevaClave) throws Exception {
        return mvc.perform(post("/api/auth/restablecer").contentType(MediaType.APPLICATION_JSON)
                .content("{\"correo\":\"" + correo + "\",\"codigo\":\"" + codigo
                        + "\",\"nuevaClave\":\"" + nuevaClave + "\"}"));
    }

    private CodigoRecuperacion ultimoCodigoDe(String nombreUsuario) {
        Long id = usuarios.findByNombreUsuarioIgnoreCase(nombreUsuario).orElseThrow().getId();
        return codigos.findFirstByUsuarioIdOrderByIdDesc(id).orElseThrow();
    }

    private static String otroCodigo(String codigo) {
        return codigo.equals("000000") ? "111111" : "000000";
    }

    @Test
    void enLaBaseQuedaElHashBCryptYNoElCodigoEnClaro() throws Exception {
        String codigo = recuperar("supervisor1@aquasample.test");

        String guardado = ultimoCodigoDe("supervisor1").getCodigoHash();
        assertThat(guardado).startsWith("$2a$").hasSize(60).isNotEqualTo(codigo).doesNotContain(codigo);
        assertThat(encoder.matches(codigo, guardado)).isTrue();
    }

    @Test
    void elCodigoCorrectoSirveUnaSolaVez() throws Exception {
        String codigo = recuperar("analista1@aquasample.test");
        restablecer("analista1@aquasample.test", codigo, "NuevaClave1").andExpect(status().isOk());
        restablecer("analista1@aquasample.test", codigo, "OtraClave22")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensajes[0]").value("El codigo ya fue usado o fue reemplazado. Solicita uno nuevo"));
        assertThat(ultimoCodigoDe("analista1").isUsado()).isTrue();
    }

    @Test
    void losIntentosFallidosQuedanGuardadosEnLaBase() throws Exception {
        String codigo = recuperar("operador1@aquasample.test");
        for (int i = 1; i <= 3; i++) {
            restablecer("operador1@aquasample.test", otroCodigo(codigo), "NuevaClave1").andExpect(status().isBadRequest());
        }
        CodigoRecuperacion enBase = ultimoCodigoDe("operador1");
        assertThat(enBase.getIntentos()).isEqualTo(3);
        assertThat(enBase.isUsado()).isFalse();
        // Con intentos de sobra, el codigo correcto todavia funciona.
        restablecer("operador1@aquasample.test", codigo, "NuevaClave1").andExpect(status().isOk());
    }

    @Test
    void cincoIntentosFallidos_elCodigoCorrectoYaNoSirveAlSexto() throws Exception {
        String codigo = recuperar("operador2@aquasample.test");
        for (int i = 1; i <= 4; i++) {
            restablecer("operador2@aquasample.test", otroCodigo(codigo), "NuevaClave1")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensajes[0]").value("El codigo no es correcto"));
        }
        restablecer("operador2@aquasample.test", otroCodigo(codigo), "NuevaClave1")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensajes[0]").value("Demasiados intentos fallidos. Solicita un codigo nuevo"));

        CodigoRecuperacion enBase = ultimoCodigoDe("operador2");
        assertThat(enBase.getIntentos()).isEqualTo(5);
        assertThat(enBase.isUsado()).isTrue();

        // Sexto intento, ahora con el codigo correcto: ya no sirve y la clave no cambia.
        restablecer("operador2@aquasample.test", codigo, "NuevaClave1")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensajes[0]").value("El codigo ya fue usado o fue reemplazado. Solicita uno nuevo"));
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\":\"operador2\",\"clave\":\"1234\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void pedirUnCodigoNuevoAnulaElAnterior() throws Exception {
        enviarRegistro();
        String primero = recuperar("intentos1@aquasample.test");
        String segundo = recuperar("intentos1@aquasample.test");
        if (!primero.equals(segundo)) {
            restablecer("intentos1@aquasample.test", primero, "NuevaClave1").andExpect(status().isBadRequest());
        }
        restablecer("intentos1@aquasample.test", segundo, "NuevaClave1").andExpect(status().isOk());
    }

    @Test
    void unCorreoRepetidoEnLaBaseSeReconoceComoRestriccionUnica() {
        // Si el servicio no alcanzara a revisarlo (dos registros al mismo tiempo), la base lo frena
        // y el ManejadorErrores lo reconoce como UNIQUE para responder 409 y no 500.
        Usuario copia = new Usuario();
        copia.setNombreUsuario("copia1");
        copia.setNombreCompleto("Copia");
        copia.setCorreo("admin1@aquasample.test");
        copia.setClaveHash(encoder.encode("Clave2026"));
        copia.setRol(Rol.OPERADOR);
        copia.setCreadoEn(LocalDateTime.now());
        copia.setActualizadoEn(LocalDateTime.now());
        assertThatThrownBy(() -> usuarios.saveAndFlush(copia))
                .isInstanceOf(DataIntegrityViolationException.class)
                .cause()
                .isInstanceOfSatisfying(ConstraintViolationException.class,
                        e -> assertThat(e.getKind()).isEqualTo(ConstraintViolationException.ConstraintKind.UNIQUE));
    }

    private void enviarRegistro() throws Exception {
        mvc.perform(post("/api/auth/registro").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombreUsuario\":\"intentos1\",\"nombreCompleto\":\"Usuario Intentos\","
                                + "\"correo\":\"intentos1@aquasample.test\",\"clave\":\"Clave2026\"}"))
                .andExpect(status().isCreated());
    }
}
