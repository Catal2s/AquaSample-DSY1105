package com.aquasample.usuarios.controller;

import com.aquasample.usuarios.dto.ErrorResponse;
import com.aquasample.usuarios.dto.LoginRequest;
import com.aquasample.usuarios.dto.LoginResponse;
import com.aquasample.usuarios.dto.MensajeResponse;
import com.aquasample.usuarios.dto.RecuperarRequest;
import com.aquasample.usuarios.dto.RecuperarResponse;
import com.aquasample.usuarios.dto.RegistroRequest;
import com.aquasample.usuarios.dto.RestablecerRequest;
import com.aquasample.usuarios.dto.UsuarioResponse;
import com.aquasample.usuarios.model.Usuario;
import com.aquasample.usuarios.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

/** Endpoints publicos (sin token): registro, login y recuperacion de clave. */
@RestController
@RequestMapping("/api/auth")
@Tag(name = "Autenticacion", description = "Registro, login y recuperacion de clave (publicos)")
public class AuthController {

    private final AuthService servicio;

    public AuthController(AuthService servicio) {
        this.servicio = servicio;
    }

    @PostMapping("/registro")
    @Operation(summary = "Crear una cuenta", description = "La cuenta queda como OPERADOR. Clave: 8 a 64 caracteres, al menos una letra y un numero")
    @ApiResponse(responseCode = "201", description = "Creada", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Datos invalidos", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Usuario o correo ya existen", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<UsuarioResponse> registrar(@Valid @RequestBody RegistroRequest datos) {
        Usuario creado = servicio.registrar(datos);
        return ResponseEntity.created(URI.create("/api/usuarios/" + creado.getId()))
                .body(UsuarioResponse.desde(creado));
    }

    @PostMapping("/login")
    @Operation(summary = "Iniciar sesion", description = "Con nombre de usuario o correo. Devuelve el token JWT (8 horas), el rol, los permisos y la pantalla inicial")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Faltan datos", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "401", description = "Usuario o clave incorrectos", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "403", description = "Cuenta bloqueada", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
    public LoginResponse login(@Valid @RequestBody LoginRequest datos) {
        return servicio.login(datos);
    }

    @PostMapping("/recuperar")
    @Operation(summary = "Pedir un codigo de recuperacion",
            description = "Genera un codigo de 6 digitos que vence en 15 minutos. Responde 200 aunque el correo no exista. "
                    + "En modo demostracion (sin correo real) la respuesta incluye el codigo")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Correo invalido", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
    public RecuperarResponse recuperar(@Valid @RequestBody RecuperarRequest datos) {
        return servicio.recuperar(datos.correo());
    }

    @PostMapping("/restablecer")
    @Operation(summary = "Restablecer la clave con el codigo", description = "El codigo es de un solo uso, vence y admite 5 intentos")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Datos invalidos o codigo incorrecto, vencido o usado", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
    public MensajeResponse restablecer(@Valid @RequestBody RestablecerRequest datos) {
        servicio.restablecer(datos);
        return new MensajeResponse("La clave se restablecio correctamente. Ya puedes iniciar sesion");
    }
}
