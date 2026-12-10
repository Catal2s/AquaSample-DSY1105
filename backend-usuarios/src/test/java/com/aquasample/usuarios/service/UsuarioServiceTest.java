package com.aquasample.usuarios.service;

import com.aquasample.usuarios.RelojMutable;
import com.aquasample.usuarios.dto.CambioClaveRequest;
import com.aquasample.usuarios.dto.PerfilRequest;
import com.aquasample.usuarios.exception.AccesoDenegadoException;
import com.aquasample.usuarios.exception.ConflictoException;
import com.aquasample.usuarios.exception.CuentaBloqueadaException;
import com.aquasample.usuarios.exception.DatoInvalidoException;
import com.aquasample.usuarios.exception.NoAutenticadoException;
import com.aquasample.usuarios.exception.RecursoNoEncontradoException;
import com.aquasample.usuarios.model.Rol;
import com.aquasample.usuarios.model.Usuario;
import com.aquasample.usuarios.repository.CodigoRecuperacionRepository;
import com.aquasample.usuarios.repository.UsuarioRepository;
import com.aquasample.usuarios.security.SesionUsuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UsuarioServiceTest {

    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final CodigoRecuperacionRepository codigos = mock(CodigoRecuperacionRepository.class);
    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final UsuarioService servicio = new UsuarioService(usuarios, codigos, encoder,
            new RelojMutable(Instant.parse("2026-12-09T12:00:00Z")));

    private final List<Usuario> base = new ArrayList<>();
    private Usuario operador;
    private Usuario admin;

    @BeforeEach
    void preparar() {
        operador = agregar(1L, "operador1", Rol.OPERADOR);
        agregar(3L, "supervisor1", Rol.SUPERVISOR);
        admin = agregar(5L, "admin1", Rol.ADMINISTRADOR);
        when(usuarios.findById(any())).thenAnswer(inv ->
                base.stream().filter(u -> u.getId().equals(inv.getArgument(0))).findFirst());
        when(usuarios.findByActivoTrue()).thenAnswer(inv -> base.stream().filter(Usuario::isActivo).toList());
        when(usuarios.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private Usuario agregar(Long id, String nombre, Rol rol) {
        Usuario u = new Usuario();
        u.setId(id);
        u.setCodigo("U" + id);
        u.setNombreUsuario(nombre);
        u.setNombreCompleto("Nombre " + nombre);
        u.setCorreo(nombre + "@aquasample.test");
        u.setClaveHash(encoder.encode("1234"));
        u.setRol(rol);
        u.setActivo(true);
        base.add(u);
        return u;
    }

    private static SesionUsuario sesion(Usuario u) {
        return new SesionUsuario(u.getId(), u.getCodigo(), u.getNombreUsuario(), u.getRol());
    }

    // ---------- Nombres ----------

    @ParameterizedTest
    @EnumSource(Rol.class)
    void nombres_cualquierRolVeTodosInclusoLosBloqueados(Rol rol) {
        Usuario actor = agregar(9L, "actor", rol);
        Usuario bloqueado = agregar(7L, "bloqueado", Rol.OPERADOR);
        bloqueado.setActivo(false);
        when(usuarios.findAll(any(Sort.class))).thenReturn(base);

        assertThat(servicio.nombres(sesion(actor))).hasSize(base.size()).contains(bloqueado, admin);
    }

    @Test
    void nombres_conCuentaBloqueada_da403YNoLeeLaLista() {
        operador.setActivo(false);
        assertThatThrownBy(() -> servicio.nombres(sesion(operador))).isInstanceOf(CuentaBloqueadaException.class);
        verify(usuarios, never()).findAll(any(Sort.class));
    }

    // ---------- Quien llama ----------

    @Test
    void tokenDeCuentaEliminada_da401() {
        assertThatThrownBy(() -> servicio.perfil(new SesionUsuario(99L, "U99", "fantasma", Rol.OPERADOR)))
                .isInstanceOf(NoAutenticadoException.class);
    }

    @Test
    void tokenDeCuentaBloqueada_da403() {
        operador.setActivo(false);
        assertThatThrownBy(() -> servicio.perfil(sesion(operador))).isInstanceOf(CuentaBloqueadaException.class);
    }

    @Test
    void elPermisoSeRevisaConElRolDeLaBaseNoElDelToken() {
        // El token dice ADMINISTRADOR, pero en la base ya es OPERADOR: se le niega.
        SesionUsuario tokenViejo = new SesionUsuario(1L, "U1", "operador1", Rol.ADMINISTRADOR);
        assertThatThrownBy(() -> servicio.listar(tokenViejo, null, null)).isInstanceOf(AccesoDenegadoException.class);
    }

    // ---------- Perfil ----------

    @ParameterizedTest
    @EnumSource(Rol.class)
    void todosLosRolesVenSuPerfil(Rol rol) {
        operador.setRol(rol);
        assertThat(servicio.perfil(sesion(operador)).getNombreUsuario()).isEqualTo("operador1");
    }

    @Test
    void actualizarPerfil_cambiaNombreYCorreo() {
        Usuario r = servicio.actualizarPerfil(sesion(operador), new PerfilRequest(" Operador Uno ", "Nuevo@AquaSample.test"));
        assertThat(r.getNombreCompleto()).isEqualTo("Operador Uno");
        assertThat(r.getCorreo()).isEqualTo("nuevo@aquasample.test");
    }

    @Test
    void actualizarPerfilConCorreoDeOtro_da409() {
        when(usuarios.existsByCorreoIgnoreCase("admin1@aquasample.test")).thenReturn(true);
        assertThatThrownBy(() -> servicio.actualizarPerfil(sesion(operador), new PerfilRequest("Operador", "admin1@aquasample.test")))
                .isInstanceOf(ConflictoException.class);
    }

    @Test
    void actualizarPerfilConservandoSuCorreo_noEsConflicto() {
        when(usuarios.existsByCorreoIgnoreCase("operador1@aquasample.test")).thenReturn(true);
        assertThat(servicio.actualizarPerfil(sesion(operador), new PerfilRequest("Otro Nombre", "operador1@aquasample.test"))
                .getNombreCompleto()).isEqualTo("Otro Nombre");
    }

    @Test
    void cambiarClave_conClaveActualCorrecta() {
        servicio.cambiarClave(sesion(operador), new CambioClaveRequest("1234", "NuevaClave1"));
        assertThat(encoder.matches("NuevaClave1", operador.getClaveHash())).isTrue();
    }

    @Test
    void cambiarClave_conClaveActualIncorrecta_da400() {
        assertThatThrownBy(() -> servicio.cambiarClave(sesion(operador), new CambioClaveRequest("mala", "NuevaClave1")))
                .isInstanceOf(DatoInvalidoException.class).hasMessage("La clave actual no es correcta");
    }

    @Test
    void cambiarClave_igualALaActual_da400() {
        operador.setClaveHash(encoder.encode("Clave2026"));
        assertThatThrownBy(() -> servicio.cambiarClave(sesion(operador), new CambioClaveRequest("Clave2026", "Clave2026")))
                .isInstanceOf(DatoInvalidoException.class).hasMessageContaining("distinta");
    }

    // ---------- Administracion: permisos ----------

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"OPERADOR", "SUPERVISOR", "ANALISTA"})
    void soloElAdministradorPuedeAdministrar(Rol rol) {
        operador.setRol(rol);
        SesionUsuario s = sesion(operador);
        assertThatThrownBy(() -> servicio.listar(s, null, null)).isInstanceOf(AccesoDenegadoException.class)
                .hasMessageContaining("gestionar usuarios");
        assertThatThrownBy(() -> servicio.cambiarRol(s, 3L, Rol.OPERADOR)).isInstanceOf(AccesoDenegadoException.class);
        assertThatThrownBy(() -> servicio.cambiarActivo(s, 3L, false)).isInstanceOf(AccesoDenegadoException.class);
        assertThatThrownBy(() -> servicio.eliminar(s, 3L)).isInstanceOf(AccesoDenegadoException.class);
    }

    @Test
    void listarConFiltros_pasaLosFiltrosAlRepositorio() {
        when(usuarios.buscar(Rol.OPERADOR, true)).thenReturn(List.of(operador));
        assertThat(servicio.listar(sesion(admin), Rol.OPERADOR, true)).containsExactly(operador);
    }

    @Test
    void cambiarRolDeOtro_funciona() {
        assertThat(servicio.cambiarRol(sesion(admin), 1L, Rol.SUPERVISOR).getRol()).isEqualTo(Rol.SUPERVISOR);
    }

    @Test
    void cambiarRolDeUsuarioInexistente_da404() {
        assertThatThrownBy(() -> servicio.cambiarRol(sesion(admin), 99L, Rol.SUPERVISOR))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void bloquearYDesbloquearAOtro_funciona() {
        assertThat(servicio.cambiarActivo(sesion(admin), 1L, false).isActivo()).isFalse();
        assertThat(servicio.cambiarActivo(sesion(admin), 1L, true).isActivo()).isTrue();
    }

    @Test
    void eliminarAOtro_borraTambienSusCodigos() {
        servicio.eliminar(sesion(admin), 1L);
        verify(codigos).deleteByUsuarioId(1L);
        verify(usuarios).delete(operador);
    }

    // ---------- Reglas del administrador ----------

    @Test
    void elAdministradorNoPuedeQuitarseSuPropioRol() {
        assertThatThrownBy(() -> servicio.cambiarRol(sesion(admin), 5L, Rol.OPERADOR))
                .isInstanceOf(ConflictoException.class).hasMessageContaining("propio rol");
        assertThat(admin.getRol()).isEqualTo(Rol.ADMINISTRADOR);
    }

    @Test
    void elAdministradorNoPuedeBloquearse() {
        assertThatThrownBy(() -> servicio.cambiarActivo(sesion(admin), 5L, false))
                .isInstanceOf(ConflictoException.class).hasMessageContaining("bloquear tu propia cuenta");
    }

    @Test
    void elAdministradorNoPuedeEliminarse() {
        assertThatThrownBy(() -> servicio.eliminar(sesion(admin), 5L))
                .isInstanceOf(ConflictoException.class).hasMessageContaining("eliminar tu propia cuenta");
        verify(usuarios, never()).delete(any());
    }

    @Test
    void conDosAdministradores_unoPuedeBloquearAlOtro_yElUltimoQuedaProtegido() {
        Usuario admin2 = agregar(6L, "admin2", Rol.ADMINISTRADOR);
        servicio.cambiarActivo(sesion(admin), 6L, false);
        assertThat(admin2.isActivo()).isFalse();
        // Ahora admin1 es el unico activo: no puede bloquearse ni quitarse el rol.
        assertThatThrownBy(() -> servicio.cambiarActivo(sesion(admin), 5L, false)).isInstanceOf(ConflictoException.class);
        assertThatThrownBy(() -> servicio.cambiarRol(sesion(admin), 5L, Rol.ANALISTA)).isInstanceOf(ConflictoException.class);
    }

    @Test
    void siempreQuedaUnAdministradorActivo_aunqueLaBaseCambieEntreMedio() {
        // Caso borde: otro administrador activo existe en la base, pero al momento de revisar
        // la regla el unico activo que gestiona usuarios es el afectado (por ejemplo, otra
        // solicitud bloqueo a admin1 entre medio). La regla debe frenar la operacion.
        Usuario admin2 = agregar(6L, "admin2", Rol.ADMINISTRADOR);
        when(usuarios.findByActivoTrue()).thenReturn(List.of(admin2, operador));
        assertThatThrownBy(() -> servicio.cambiarRol(sesion(admin), 6L, Rol.OPERADOR))
                .isInstanceOf(ConflictoException.class).hasMessage("Debe quedar al menos un administrador activo");
        assertThatThrownBy(() -> servicio.cambiarActivo(sesion(admin), 6L, false))
                .isInstanceOf(ConflictoException.class).hasMessage("Debe quedar al menos un administrador activo");
        assertThatThrownBy(() -> servicio.eliminar(sesion(admin), 6L))
                .isInstanceOf(ConflictoException.class).hasMessage("Debe quedar al menos un administrador activo");
        assertThat(admin2.getRol()).isEqualTo(Rol.ADMINISTRADOR);
        assertThat(admin2.isActivo()).isTrue();
    }

    @Test
    void cambiarRolDeAdministradorAOtroRolConOtroAdminActivo_funciona() {
        agregar(6L, "admin2", Rol.ADMINISTRADOR);
        assertThat(servicio.cambiarRol(sesion(admin), 6L, Rol.SUPERVISOR).getRol()).isEqualTo(Rol.SUPERVISOR);
    }
}
