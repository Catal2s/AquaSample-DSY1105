package com.aquasample.usuarios.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Herencia y polimorfismo de los roles: cada subclase responde distinto al mismo mensaje. */
class PerfilRolTest {

    /** Lo que se espera de cada rol, escrito a mano para que la prueba no copie el codigo. */
    private static final Map<Rol, Set<Accion>> ESPERADO = Map.of(
            Rol.OPERADOR, EnumSet.of(Accion.EDITAR_PERFIL, Accion.REGISTRAR_MUESTRA, Accion.CONSULTAR_HISTORIAL),
            Rol.SUPERVISOR, EnumSet.of(Accion.EDITAR_PERFIL, Accion.REVISAR_MUESTRA, Accion.ELIMINAR_MUESTRA,
                    Accion.CONSULTAR_HISTORIAL, Accion.EXPORTAR),
            Rol.ANALISTA, EnumSet.of(Accion.EDITAR_PERFIL, Accion.CONSULTAR_HISTORIAL, Accion.EXPORTAR),
            Rol.ADMINISTRADOR, EnumSet.of(Accion.EDITAR_PERFIL, Accion.GESTIONAR_USUARIOS,
                    Accion.CONSULTAR_HISTORIAL, Accion.EXPORTAR));

    @ParameterizedTest
    @EnumSource(Rol.class)
    void cadaRolTieneExactamenteSusPermisos(Rol rol) {
        PerfilRol perfil = rol.perfil();   // referencia abstracta
        assertThat(perfil.permisos()).containsExactlyInAnyOrderElementsOf(ESPERADO.get(rol));
        for (Accion accion : Accion.values()) {
            assertThat(perfil.puede(accion)).isEqualTo(ESPERADO.get(rol).contains(accion));
        }
    }

    @ParameterizedTest
    @EnumSource(Rol.class)
    void todosHeredanEditarPerfil(Rol rol) {
        assertThat(rol.perfil().puede(Accion.EDITAR_PERFIL)).isTrue();
    }

    @Test
    void soloElAdministradorGestionaUsuarios() {
        List<Rol> gestionan = List.of(Rol.values()).stream()
                .filter(r -> r.perfil().puede(Accion.GESTIONAR_USUARIOS))
                .toList();
        assertThat(gestionan).containsExactly(Rol.ADMINISTRADOR);
    }

    @Test
    void elAnalistaNoRegistraNiRevisa() {
        PerfilRol analista = new Analista();
        assertThat(analista.puede(Accion.REGISTRAR_MUESTRA)).isFalse();
        assertThat(analista.puede(Accion.REVISAR_MUESTRA)).isFalse();
        assertThat(analista.puede(Accion.ELIMINAR_MUESTRA)).isFalse();
    }

    @Test
    void cadaRolTieneSuPantallaInicial() {
        assertThat(Rol.OPERADOR.perfil().pantallaInicial()).isEqualTo("inicio");
        assertThat(Rol.SUPERVISOR.perfil().pantallaInicial()).isEqualTo("bandeja");
        assertThat(Rol.ANALISTA.perfil().pantallaInicial()).isEqualTo("dashboard");
        assertThat(Rol.ADMINISTRADOR.perfil().pantallaInicial()).isEqualTo("administracion");
    }

    @ParameterizedTest
    @EnumSource(Rol.class)
    void elPerfilConoceSuRolYEsSubclaseDePerfilRol(Rol rol) {
        PerfilRol perfil = rol.perfil();
        assertThat(perfil.rol()).isEqualTo(rol);
        assertThat(perfil.getClass().getSuperclass()).isEqualTo(PerfilRol.class);
        assertThat(perfil.nombre()).isNotBlank();
        assertThat(perfil.descripcion()).isNotBlank();
    }

    @Test
    void losPermisosNoSePuedenModificarDesdeAfuera() {
        assertThatThrownBy(() -> new Operador().permisos().add(Accion.GESTIONAR_USUARIOS))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
