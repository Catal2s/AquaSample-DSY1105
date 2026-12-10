package com.example.aquasample.model

/**
 * Acciones que un rol puede hacer en la app. Son las mismas del backend de usuarios
 * (campo `permisos` de UsuarioResponse en docs/API_USUARIOS.md).
 */
enum class Accion {
    REGISTRAR_MUESTRA,
    REVISAR_MUESTRA,
    ELIMINAR_MUESTRA,
    CONSULTAR_HISTORIAL,
    EXPORTAR,
    GESTIONAR_USUARIOS,
    EDITAR_PERFIL
}

/**
 * Perfil de un rol: qué puede hacer y dónde parte después del login.
 * Es la misma jerarquía que la del backend de usuarios (PerfilRol.java).
 *
 * Herencia: todas las subclases heredan [puede], [permisos] y el permiso común EDITAR_PERFIL.
 * Polimorfismo: cada subclase define [permisosPropios], [pantallaInicial] y [descripcion].
 * Las pantallas no preguntan "¿es supervisor?", sino `perfil.puede(Accion.X)`. Así, un rol
 * nuevo solo necesita su subclase y las pantallas no cambian.
 */
sealed class PerfilRol {

    /** Pantalla de inicio. Es el mismo texto que envía el backend en `pantallaInicial`. */
    abstract val pantallaInicial: String

    /** Qué hace el rol, en palabras simples. */
    abstract val descripcion: String

    /** Lo que solo este rol puede hacer. Cada subclase lo define. */
    protected abstract val permisosPropios: Set<Accion>

    /** Permisos que tienen todos los roles por el solo hecho de ser usuarios. */
    protected open val permisosComunes: Set<Accion> = setOf(Accion.EDITAR_PERFIL)

    /** Permisos completos = comunes (heredados) + propios (de cada subclase). */
    val permisos: Set<Accion> get() = permisosComunes + permisosPropios

    fun puede(accion: Accion): Boolean = accion in permisos

    /**
     * Quien registra muestras ve solo las suyas en Inicio e Historial.
     * Los demás roles (revisión, análisis y administración) ven todas.
     */
    val soloSusMuestras: Boolean get() = puede(Accion.REGISTRAR_MUESTRA)

    object Operador : PerfilRol() {
        override val pantallaInicial = "inicio"
        override val descripcion = "Registra las muestras en terreno y corrige las observadas"
        override val permisosPropios = setOf(Accion.REGISTRAR_MUESTRA, Accion.CONSULTAR_HISTORIAL)
    }

    object Supervisor : PerfilRol() {
        override val pantallaInicial = "bandeja"
        override val descripcion = "Revisa las muestras: las valida, las observa o las elimina"
        override val permisosPropios = setOf(
            Accion.REVISAR_MUESTRA, Accion.ELIMINAR_MUESTRA, Accion.CONSULTAR_HISTORIAL, Accion.EXPORTAR
        )
    }

    object Analista : PerfilRol() {
        override val pantallaInicial = "dashboard"
        override val descripcion = "Consulta el historial, el dashboard y exporta reportes"
        override val permisosPropios = setOf(Accion.CONSULTAR_HISTORIAL, Accion.EXPORTAR)
    }

    object Administrador : PerfilRol() {
        override val pantallaInicial = "administracion"
        override val descripcion = "Gestiona las cuentas y los permisos de los usuarios"
        override val permisosPropios = setOf(
            Accion.GESTIONAR_USUARIOS, Accion.CONSULTAR_HISTORIAL, Accion.EXPORTAR
        )
    }
}
