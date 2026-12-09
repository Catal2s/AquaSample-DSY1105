package com.aquasample.usuarios.service;

import com.aquasample.usuarios.dto.LoginRequest;
import com.aquasample.usuarios.dto.LoginResponse;
import com.aquasample.usuarios.dto.RecuperarResponse;
import com.aquasample.usuarios.dto.RegistroRequest;
import com.aquasample.usuarios.dto.RestablecerRequest;
import com.aquasample.usuarios.dto.UsuarioResponse;
import com.aquasample.usuarios.exception.CodigoInvalidoException;
import com.aquasample.usuarios.exception.ConflictoException;
import com.aquasample.usuarios.exception.CredencialesInvalidasException;
import com.aquasample.usuarios.exception.CuentaBloqueadaException;
import com.aquasample.usuarios.model.CodigoRecuperacion;
import com.aquasample.usuarios.model.Rol;
import com.aquasample.usuarios.model.Usuario;
import com.aquasample.usuarios.repository.CodigoRecuperacionRepository;
import com.aquasample.usuarios.repository.UsuarioRepository;
import com.aquasample.usuarios.security.JwtService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;

/** Operaciones publicas: registro, login y recuperacion de clave. */
@Service
public class AuthService {

    private static final SecureRandom ALEATORIO = new SecureRandom();

    private final UsuarioRepository usuarios;
    private final CodigoRecuperacionRepository codigos;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final Clock reloj;
    private final boolean mostrarCodigo;
    private final int minutosCodigo;
    private final int maxIntentos;

    public AuthService(UsuarioRepository usuarios, CodigoRecuperacionRepository codigos,
                       PasswordEncoder encoder, JwtService jwt, Clock reloj,
                       @Value("${app.recuperacion.mostrar-codigo:false}") boolean mostrarCodigo,
                       @Value("${app.recuperacion.minutos:15}") int minutosCodigo,
                       @Value("${app.recuperacion.max-intentos:5}") int maxIntentos) {
        this.usuarios = usuarios;
        this.codigos = codigos;
        this.encoder = encoder;
        this.jwt = jwt;
        this.reloj = reloj;
        this.mostrarCodigo = mostrarCodigo;
        this.minutosCodigo = minutosCodigo;
        this.maxIntentos = maxIntentos;
    }

    /** Crea la cuenta siempre como OPERADOR. Un administrador puede cambiarle el rol despues. */
    @Transactional
    public Usuario registrar(RegistroRequest datos) {
        String nombreUsuario = normalizar(datos.nombreUsuario());
        String correo = normalizar(datos.correo());
        if (usuarios.existsByNombreUsuarioIgnoreCase(nombreUsuario)) {
            throw new ConflictoException("El nombre de usuario ya existe");
        }
        if (usuarios.existsByCorreoIgnoreCase(correo)) {
            throw new ConflictoException("El correo ya esta registrado");
        }
        LocalDateTime ahora = LocalDateTime.now(reloj);
        Usuario u = new Usuario();
        u.setNombreUsuario(nombreUsuario);
        u.setNombreCompleto(datos.nombreCompleto().trim());
        u.setCorreo(correo);
        u.setClaveHash(encoder.encode(datos.clave()));
        u.setRol(Rol.OPERADOR);
        u.setActivo(true);
        u.setCreadoEn(ahora);
        u.setActualizadoEn(ahora);
        Usuario guardado = usuarios.save(u);
        // El codigo sale del id autoincremental: nunca se repite aunque se eliminen usuarios.
        guardado.setCodigo("U" + guardado.getId());
        return usuarios.save(guardado);
    }

    /**
     * Acepta nombre de usuario o correo. Primero revisa la clave y despues si la cuenta
     * esta bloqueada: asi alguien sin la clave no puede saber si una cuenta esta bloqueada.
     */
    public LoginResponse login(LoginRequest datos) {
        String usuarioOCorreo = normalizar(datos.usuario());
        Optional<Usuario> encontrado = usuarioOCorreo.contains("@")
                ? usuarios.findByCorreoIgnoreCase(usuarioOCorreo)
                : usuarios.findByNombreUsuarioIgnoreCase(usuarioOCorreo);
        Usuario u = encontrado
                .filter(candidato -> encoder.matches(datos.clave(), candidato.getClaveHash()))
                .orElseThrow(CredencialesInvalidasException::new);
        if (!u.isActivo()) {
            throw new CuentaBloqueadaException();
        }
        JwtService.TokenGenerado token = jwt.generar(u);
        return new LoginResponse(token.token(), "Bearer", token.expiraEn(), UsuarioResponse.desde(u));
    }

    /**
     * Genera un codigo de 6 digitos. La respuesta es la misma exista o no el correo,
     * para no revelar que cuentas existen. Solo en modo demostracion incluye el codigo.
     */
    @Transactional
    public RecuperarResponse recuperar(String correo) {
        String mensaje = "Si el correo esta registrado, se genero un codigo de recuperacion valido por "
                + minutosCodigo + " minutos";
        Optional<Usuario> encontrado = usuarios.findByCorreoIgnoreCase(normalizar(correo))
                .filter(Usuario::isActivo);
        if (encontrado.isEmpty()) {
            return new RecuperarResponse(mensaje, minutosCodigo, null);
        }
        Long usuarioId = encontrado.get().getId();
        // Un codigo nuevo invalida los anteriores: solo vale el ultimo.
        codigos.findByUsuarioIdAndUsadoFalse(usuarioId).forEach(anterior -> anterior.setUsado(true));

        LocalDateTime ahora = LocalDateTime.now(reloj);
        CodigoRecuperacion nuevo = new CodigoRecuperacion();
        nuevo.setUsuarioId(usuarioId);
        nuevo.setCodigo(String.format("%06d", ALEATORIO.nextInt(1_000_000)));
        nuevo.setCreadoEn(ahora);
        nuevo.setVenceEn(ahora.plusMinutes(minutosCodigo));
        codigos.save(nuevo);
        return new RecuperarResponse(mensaje, minutosCodigo, mostrarCodigo ? nuevo.getCodigo() : null);
    }

    /**
     * Cambia la clave con el codigo. El codigo vale una sola vez, vence y admite pocos intentos.
     * noRollbackFor: aunque el codigo sea incorrecto, el intento fallido debe quedar guardado.
     */
    @Transactional(noRollbackFor = CodigoInvalidoException.class)
    public void restablecer(RestablecerRequest datos) {
        Usuario u = usuarios.findByCorreoIgnoreCase(normalizar(datos.correo()))
                .orElseThrow(() -> new CodigoInvalidoException("El codigo no es valido"));
        CodigoRecuperacion codigo = codigos.findFirstByUsuarioIdOrderByIdDesc(u.getId())
                .orElseThrow(() -> new CodigoInvalidoException("El codigo no es valido"));
        LocalDateTime ahora = LocalDateTime.now(reloj);
        if (codigo.isUsado()) {
            throw new CodigoInvalidoException("El codigo ya fue usado o fue reemplazado. Solicita uno nuevo");
        }
        if (codigo.estaVencido(ahora)) {
            throw new CodigoInvalidoException("El codigo vencio. Solicita uno nuevo");
        }
        if (!iguales(codigo.getCodigo(), datos.codigo())) {
            codigo.setIntentos(codigo.getIntentos() + 1);
            if (codigo.getIntentos() >= maxIntentos) {
                codigo.setUsado(true);
                codigos.save(codigo);
                throw new CodigoInvalidoException("Demasiados intentos fallidos. Solicita un codigo nuevo");
            }
            codigos.save(codigo);
            throw new CodigoInvalidoException("El codigo no es correcto");
        }
        codigo.setUsado(true);
        codigos.save(codigo);
        u.setClaveHash(encoder.encode(datos.nuevaClave()));
        u.setActualizadoEn(ahora);
        usuarios.save(u);
    }

    /** Comparacion en tiempo constante, para no dar pistas por el tiempo de respuesta. */
    private static boolean iguales(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    static String normalizar(String texto) {
        return texto.trim().toLowerCase(Locale.ROOT);
    }
}
