package com.aquasample.usuarios.config;

import com.aquasample.usuarios.model.Rol;
import com.aquasample.usuarios.model.Usuario;
import com.aquasample.usuarios.repository.UsuarioRepository;
import com.aquasample.usuarios.util.Fechas;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Carga los mismos usuarios de la app (DatosFicticios.kt) mas un administrador,
 * solo si la tabla esta vacia. Los codigos U1..U4 son los de la app, para que
 * las muestras existentes (operadorId U1 y U2) sigan calzando.
 *
 * Los usuarios demo conservan la clave 1234 para no romper la demo, aunque no cumple
 * la regla de 8 caracteres: esa regla aplica al registro y al cambio de clave.
 */
@Component
public class DatosIniciales implements CommandLineRunner {

    static final String CLAVE_DEMO = "1234";

    private final UsuarioRepository repositorio;
    private final PasswordEncoder encoder;
    private final Clock reloj;

    public DatosIniciales(UsuarioRepository repositorio, PasswordEncoder encoder, Clock reloj) {
        this.repositorio = repositorio;
        this.encoder = encoder;
        this.reloj = reloj;
    }

    @Override
    public void run(String... args) {
        if (repositorio.count() > 0) {
            return;
        }
        repositorio.save(usuario("U1", "operador1", "Operador Demo 01", Rol.OPERADOR));
        repositorio.save(usuario("U2", "operador2", "Operador Demo 02", Rol.OPERADOR));
        repositorio.save(usuario("U3", "supervisor1", "Supervisor Demo", Rol.SUPERVISOR));
        repositorio.save(usuario("U4", "analista1", "Analista Demo", Rol.ANALISTA));
        repositorio.save(usuario("U5", "admin1", "Administrador Demo", Rol.ADMINISTRADOR));
    }

    private Usuario usuario(String codigo, String nombreUsuario, String nombre, Rol rol) {
        LocalDateTime ahora = Fechas.ahora(reloj);
        Usuario u = new Usuario();
        u.setCodigo(codigo);
        u.setNombreUsuario(nombreUsuario);
        u.setNombreCompleto(nombre);
        u.setCorreo(nombreUsuario + "@aquasample.test");
        u.setClaveHash(encoder.encode(CLAVE_DEMO));
        u.setRol(rol);
        u.setActivo(true);
        u.setCreadoEn(ahora);
        u.setActualizadoEn(ahora);
        return u;
    }
}
