package com.aquasample.usuarios.repository;

import com.aquasample.usuarios.model.CodigoRecuperacion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CodigoRecuperacionRepository extends JpaRepository<CodigoRecuperacion, Long> {

    /** El ultimo codigo pedido por el usuario: es el unico que vale. */
    Optional<CodigoRecuperacion> findFirstByUsuarioIdOrderByIdDesc(Long usuarioId);

    List<CodigoRecuperacion> findByUsuarioIdAndUsadoFalse(Long usuarioId);

    void deleteByUsuarioId(Long usuarioId);
}
