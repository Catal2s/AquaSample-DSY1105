package com.aquasample.usuarios.controller;

import com.aquasample.usuarios.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RolController.class)
class RolControllerTest {

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private JwtService jwt;

    @Test
    void rolesEsPublicoYDevuelveLosCuatroConSusPermisos() throws Exception {
        mvc.perform(get("/api/roles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[*].rol", contains("OPERADOR", "SUPERVISOR", "ANALISTA", "ADMINISTRADOR")))
                .andExpect(jsonPath("$[3].permisos", hasItem("GESTIONAR_USUARIOS")))
                .andExpect(jsonPath("$[0].permisos", not(hasItem("GESTIONAR_USUARIOS"))))
                .andExpect(jsonPath("$[1].pantallaInicial").value("bandeja"));
    }
}
