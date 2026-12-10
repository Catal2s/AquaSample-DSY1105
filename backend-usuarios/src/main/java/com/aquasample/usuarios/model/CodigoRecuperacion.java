package com.aquasample.usuarios.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Codigo de 6 digitos para restablecer la clave. Es de un solo uso, vence y admite pocos intentos.
 * Igual que la clave, el codigo no se guarda en claro: solo su hash BCrypt.
 */
@Entity
@Table(name = "codigos_recuperacion")
public class CodigoRecuperacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Id del usuario dueno del codigo. */
    @Column(nullable = false)
    private Long usuarioId;

    /** Hash BCrypt del codigo. El codigo en claro solo existe en la respuesta (modo demo) o en el correo. */
    @Column(nullable = false, length = 72)
    private String codigoHash;

    @Column(nullable = false)
    private LocalDateTime venceEn;

    @Column(nullable = false)
    private boolean usado = false;

    /** Intentos fallidos con este codigo. Al llegar al maximo queda invalidado. */
    @Column(nullable = false)
    private int intentos = 0;

    @Column(nullable = false)
    private LocalDateTime creadoEn;

    public boolean estaVencido(LocalDateTime ahora) {
        return ahora.isAfter(venceEn);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getUsuarioId() { return usuarioId; }
    public void setUsuarioId(Long usuarioId) { this.usuarioId = usuarioId; }

    public String getCodigoHash() { return codigoHash; }
    public void setCodigoHash(String codigoHash) { this.codigoHash = codigoHash; }

    public LocalDateTime getVenceEn() { return venceEn; }
    public void setVenceEn(LocalDateTime venceEn) { this.venceEn = venceEn; }

    public boolean isUsado() { return usado; }
    public void setUsado(boolean usado) { this.usado = usado; }

    public int getIntentos() { return intentos; }
    public void setIntentos(int intentos) { this.intentos = intentos; }

    public LocalDateTime getCreadoEn() { return creadoEn; }
    public void setCreadoEn(LocalDateTime creadoEn) { this.creadoEn = creadoEn; }
}
