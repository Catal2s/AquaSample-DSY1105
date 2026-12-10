package com.aquasample.usuarios.controller;

import com.aquasample.usuarios.config.OpenApiConfig;
import com.aquasample.usuarios.dto.CambioActivoRequest;
import com.aquasample.usuarios.dto.CambioClaveRequest;
import com.aquasample.usuarios.dto.CambioRolRequest;
import com.aquasample.usuarios.dto.ErrorResponse;
import com.aquasample.usuarios.dto.MensajeResponse;
import com.aquasample.usuarios.dto.NombreUsuarioResponse;
import com.aquasample.usuarios.dto.PerfilRequest;
import com.aquasample.usuarios.dto.UsuarioResponse;
import com.aquasample.usuarios.model.Rol;
import com.aquasample.usuarios.security.InterceptorJwt;
import com.aquasample.usuarios.security.SesionUsuario;
import com.aquasample.usuarios.service.UsuarioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Endpoints con token: perfil propio y administracion de cuentas.
 * El InterceptorJwt ya valido el token (401) y dejo la sesion; los permisos (403) los revisa el servicio.
 */
@RestController
@RequestMapping("/api/usuarios")
@Tag(name = "Usuarios", description = "Perfil propio y administracion de cuentas (requieren token)")
@SecurityRequirement(name = OpenApiConfig.ESQUEMA_TOKEN)
@ApiResponse(responseCode = "401", description = "Sin token, token invalido o vencido",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
@ApiResponse(responseCode = "403", description = "Cuenta bloqueada o rol sin permiso",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
public class UsuarioController {

    private final UsuarioService servicio;

    public UsuarioController(UsuarioService servicio) {
        this.servicio = servicio;
    }

    // ---------- Nombres (todos los roles) ----------

    @GetMapping("/nombres")
    @Operation(summary = "Nombres de los usuarios",
            description = "Codigo y nombre completo de todos los usuarios (tambien los bloqueados), para mostrar "
                    + "quien registro cada muestra. Pide el permiso CONSULTAR_HISTORIAL. No incluye correo, rol ni estado")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    public List<NombreUsuarioResponse> nombres(@Parameter(hidden = true) @RequestAttribute(InterceptorJwt.ATRIBUTO_SESION) SesionUsuario sesion) {
        return servicio.nombres(sesion).stream().map(NombreUsuarioResponse::desde).toList();
    }

    // ---------- Perfil propio (todos los roles) ----------

    @GetMapping("/me")
    @Operation(summary = "Ver mi perfil")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    public UsuarioResponse perfil(@Parameter(hidden = true) @RequestAttribute(InterceptorJwt.ATRIBUTO_SESION) SesionUsuario sesion) {
        return UsuarioResponse.desde(servicio.perfil(sesion));
    }

    @PutMapping("/me")
    @Operation(summary = "Editar mi perfil", description = "Nombre completo y correo")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Datos invalidos", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "El correo ya esta registrado", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
    public UsuarioResponse actualizarPerfil(@Parameter(hidden = true) @RequestAttribute(InterceptorJwt.ATRIBUTO_SESION) SesionUsuario sesion,
                                           @Valid @RequestBody PerfilRequest datos) {
        return UsuarioResponse.desde(servicio.actualizarPerfil(sesion, datos));
    }

    @PostMapping("/me/clave")
    @Operation(summary = "Cambiar mi clave", description = "Exige la clave actual. Nueva clave: 8 a 64 caracteres, al menos una letra y un numero")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Clave actual incorrecta o nueva clave invalida", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
    public MensajeResponse cambiarClave(@Parameter(hidden = true) @RequestAttribute(InterceptorJwt.ATRIBUTO_SESION) SesionUsuario sesion,
                                        @Valid @RequestBody CambioClaveRequest datos) {
        servicio.cambiarClave(sesion, datos);
        return new MensajeResponse("La clave se cambio correctamente");
    }

    // ---------- Administracion (solo ADMINISTRADOR) ----------

    @GetMapping
    @Operation(summary = "Listar usuarios (administrador)", description = "Filtros opcionales por rol y por activo")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Filtro con valor invalido", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
    public List<UsuarioResponse> listar(@Parameter(hidden = true) @RequestAttribute(InterceptorJwt.ATRIBUTO_SESION) SesionUsuario sesion,
                                        @RequestParam(required = false) Rol rol,
                                        @RequestParam(required = false) Boolean activo) {
        return servicio.listar(sesion, rol, activo).stream().map(UsuarioResponse::desde).toList();
    }

    @PatchMapping("/{id}/rol")
    @Operation(summary = "Cambiar el rol de un usuario (administrador)", description = "No se puede cambiar el propio rol y siempre debe quedar un administrador activo")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Rol invalido", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "No existe", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Regla del administrador", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
    public UsuarioResponse cambiarRol(@Parameter(hidden = true) @RequestAttribute(InterceptorJwt.ATRIBUTO_SESION) SesionUsuario sesion,
                                      @PathVariable Long id, @Valid @RequestBody CambioRolRequest datos) {
        return UsuarioResponse.desde(servicio.cambiarRol(sesion, id, datos.rol()));
    }

    @PatchMapping("/{id}/activo")
    @Operation(summary = "Bloquear o desbloquear (administrador)", description = "activo=false bloquea. No se puede bloquear la propia cuenta")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Valor invalido", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "No existe", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Regla del administrador", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
    public UsuarioResponse cambiarActivo(@Parameter(hidden = true) @RequestAttribute(InterceptorJwt.ATRIBUTO_SESION) SesionUsuario sesion,
                                         @PathVariable Long id, @Valid @RequestBody CambioActivoRequest datos) {
        return UsuarioResponse.desde(servicio.cambiarActivo(sesion, id, datos.activo()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Eliminar un usuario (administrador)", description = "No se puede eliminar la propia cuenta. Si el usuario tiene muestras, conviene bloquearlo en vez de eliminarlo")
    @ApiResponse(responseCode = "204", description = "Eliminado")
    @ApiResponse(responseCode = "404", description = "No existe", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Regla del administrador", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
    public void eliminar(@Parameter(hidden = true) @RequestAttribute(InterceptorJwt.ATRIBUTO_SESION) SesionUsuario sesion,
                         @PathVariable Long id) {
        servicio.eliminar(sesion, id);
    }
}
