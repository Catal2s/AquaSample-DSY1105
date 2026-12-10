package com.aquasample.usuarios.service;

import com.aquasample.usuarios.dto.CambioClaveRequest;
import com.aquasample.usuarios.dto.PerfilRequest;
import com.aquasample.usuarios.exception.AccesoDenegadoException;
import com.aquasample.usuarios.exception.ConflictoException;
import com.aquasample.usuarios.exception.CuentaBloqueadaException;
import com.aquasample.usuarios.exception.DatoInvalidoException;
import com.aquasample.usuarios.exception.NoAutenticadoException;
import com.aquasample.usuarios.exception.RecursoNoEncontradoException;
import com.aquasample.usuarios.model.Accion;
import com.aquasample.usuarios.model.PerfilRol;
import com.aquasample.usuarios.model.Rol;
import com.aquasample.usuarios.model.Usuario;
import com.aquasample.usuarios.repository.CodigoRecuperacionRepository;
import com.aquasample.usuarios.repository.UsuarioRepository;
import com.aquasample.usuarios.security.SesionUsuario;
import com.aquasample.usuarios.util.Fechas;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;

/**
 * Perfil propio y administracion de cuentas.
 * Los permisos se revisan SIEMPRE con la referencia abstracta PerfilRol (perfil.puede(accion)):
 * aqui no hay ningun if ni switch que pregunte por un rol concreto.
 */
@Service
public class UsuarioService {

    private final UsuarioRepository usuarios;
    private final CodigoRecuperacionRepository codigos;
    private final PasswordEncoder encoder;
    private final Clock reloj;

    public UsuarioService(UsuarioRepository usuarios, CodigoRecuperacionRepository codigos,
                          PasswordEncoder encoder, Clock reloj) {
        this.usuarios = usuarios;
        this.codigos = codigos;
        this.encoder = encoder;
        this.reloj = reloj;
    }

    /**
     * Carga desde la base a quien hizo la solicitud y exige un permiso.
     * Se lee la base (y no solo el token) para que un bloqueo o un cambio de rol
     * tenga efecto de inmediato, aunque el usuario tenga un token anterior.
     */
    public Usuario exigir(SesionUsuario sesion, Accion accion) {
        Usuario actor = usuarios.findById(sesion.id())
                .orElseThrow(() -> new NoAutenticadoException("La sesion ya no es valida: la cuenta no existe. Inicia sesion de nuevo"));
        if (!actor.isActivo()) {
            throw new CuentaBloqueadaException();
        }
        PerfilRol perfil = actor.getPerfil();
        if (!perfil.puede(accion)) {
            throw new AccesoDenegadoException("Tu rol (" + perfil.nombre() + ") no tiene permiso para "
                    + accion.descripcion());
        }
        return actor;
    }

    // ---------- Nombres (todos los roles) ----------

    /**
     * Codigo y nombre de todos los usuarios, tambien los bloqueados: sus muestras siguen existiendo.
     * Lo pide cualquier rol que pueda consultar el historial, para mostrar quien registro cada muestra.
     */
    public List<Usuario> nombres(SesionUsuario sesion) {
        exigir(sesion, Accion.CONSULTAR_HISTORIAL);
        return usuarios.findAll(Sort.by("id"));
    }

    // ---------- Perfil propio ----------

    public Usuario perfil(SesionUsuario sesion) {
        return exigir(sesion, Accion.EDITAR_PERFIL);
    }

    @Transactional
    public Usuario actualizarPerfil(SesionUsuario sesion, PerfilRequest datos) {
        Usuario u = exigir(sesion, Accion.EDITAR_PERFIL);
        String correo = AuthService.normalizar(datos.correo());
        if (!correo.equalsIgnoreCase(u.getCorreo()) && usuarios.existsByCorreoIgnoreCase(correo)) {
            throw new ConflictoException("El correo ya esta registrado");
        }
        u.setNombreCompleto(datos.nombreCompleto().trim());
        u.setCorreo(correo);
        u.setActualizadoEn(Fechas.ahora(reloj));
        return usuarios.save(u);
    }

    @Transactional
    public void cambiarClave(SesionUsuario sesion, CambioClaveRequest datos) {
        Usuario u = exigir(sesion, Accion.EDITAR_PERFIL);
        if (!encoder.matches(datos.claveActual(), u.getClaveHash())) {
            throw new DatoInvalidoException("La clave actual no es correcta");
        }
        if (encoder.matches(datos.nuevaClave(), u.getClaveHash())) {
            throw new DatoInvalidoException("La nueva clave debe ser distinta de la actual");
        }
        u.setClaveHash(encoder.encode(datos.nuevaClave()));
        u.setActualizadoEn(Fechas.ahora(reloj));
        usuarios.save(u);
    }

    // ---------- Administracion (permiso GESTIONAR_USUARIOS) ----------

    public List<Usuario> listar(SesionUsuario sesion, Rol rol, Boolean activo) {
        exigir(sesion, Accion.GESTIONAR_USUARIOS);
        return usuarios.buscar(rol, activo);
    }

    @Transactional
    public Usuario cambiarRol(SesionUsuario sesion, Long id, Rol nuevoRol) {
        Usuario admin = exigir(sesion, Accion.GESTIONAR_USUARIOS);
        Usuario objetivo = buscar(id);
        if (objetivo.getRol() == nuevoRol) {
            return objetivo;
        }
        if (esElMismo(admin, objetivo)) {
            throw new ConflictoException("No puedes cambiar tu propio rol: pidele a otro administrador que lo haga");
        }
        // Si con el nuevo rol deja de poder gestionar usuarios, debe quedar otro administrador activo.
        if (gestionaUsuarios(objetivo) && !nuevoRol.perfil().puede(Accion.GESTIONAR_USUARIOS)) {
            exigirOtroAdministradorActivo(objetivo);
        }
        objetivo.setRol(nuevoRol);
        objetivo.setActualizadoEn(Fechas.ahora(reloj));
        return usuarios.save(objetivo);
    }

    @Transactional
    public Usuario cambiarActivo(SesionUsuario sesion, Long id, boolean activo) {
        Usuario admin = exigir(sesion, Accion.GESTIONAR_USUARIOS);
        Usuario objetivo = buscar(id);
        if (objetivo.isActivo() == activo) {
            return objetivo;
        }
        if (!activo) {
            if (esElMismo(admin, objetivo)) {
                throw new ConflictoException("No puedes bloquear tu propia cuenta");
            }
            if (gestionaUsuarios(objetivo)) {
                exigirOtroAdministradorActivo(objetivo);
            }
        }
        objetivo.setActivo(activo);
        objetivo.setActualizadoEn(Fechas.ahora(reloj));
        return usuarios.save(objetivo);
    }

    @Transactional
    public void eliminar(SesionUsuario sesion, Long id) {
        Usuario admin = exigir(sesion, Accion.GESTIONAR_USUARIOS);
        Usuario objetivo = buscar(id);
        if (esElMismo(admin, objetivo)) {
            throw new ConflictoException("No puedes eliminar tu propia cuenta");
        }
        if (gestionaUsuarios(objetivo)) {
            exigirOtroAdministradorActivo(objetivo);
        }
        codigos.deleteByUsuarioId(objetivo.getId());
        usuarios.delete(objetivo);
    }

    private Usuario buscar(Long id) {
        return usuarios.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el usuario con id " + id));
    }

    private static boolean esElMismo(Usuario a, Usuario b) {
        return a.getId().equals(b.getId());
    }

    /** "Es administrador" se pregunta por el permiso (polimorfismo), no por el nombre del rol. */
    private static boolean gestionaUsuarios(Usuario u) {
        return u.isActivo() && u.getPerfil().puede(Accion.GESTIONAR_USUARIOS);
    }

    /** Regla: siempre debe quedar al menos un administrador activo ademas del afectado. */
    private void exigirOtroAdministradorActivo(Usuario afectado) {
        boolean quedaOtro = usuarios.findByActivoTrue().stream()
                .filter(u -> !esElMismo(u, afectado))
                .anyMatch(u -> u.getPerfil().puede(Accion.GESTIONAR_USUARIOS));
        if (!quedaOtro) {
            throw new ConflictoException("Debe quedar al menos un administrador activo");
        }
    }
}
