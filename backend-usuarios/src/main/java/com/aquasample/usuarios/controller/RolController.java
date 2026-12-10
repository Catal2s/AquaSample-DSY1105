package com.aquasample.usuarios.controller;

import com.aquasample.usuarios.dto.RolResponse;
import com.aquasample.usuarios.model.Rol;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;

/** Catalogo publico de roles. Cada uno se describe a si mismo (polimorfismo de PerfilRol). */
@RestController
@RequestMapping("/api/roles")
@Tag(name = "Roles", description = "Roles con sus permisos y pantalla inicial (publico)")
public class RolController {

    @GetMapping
    @Operation(summary = "Listar los roles con sus permisos")
    public List<RolResponse> listar() {
        return Arrays.stream(Rol.values())
                .map(Rol::perfil)
                .map(RolResponse::desde)
                .toList();
    }
}
