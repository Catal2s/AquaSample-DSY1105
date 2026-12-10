package com.aquasample.usuarios.repository;

import com.aquasample.usuarios.model.Rol;
import com.aquasample.usuarios.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByNombreUsuarioIgnoreCase(String nombreUsuario);

    Optional<Usuario> findByCorreoIgnoreCase(String correo);

    boolean existsByNombreUsuarioIgnoreCase(String nombreUsuario);

    boolean existsByCorreoIgnoreCase(String correo);

    List<Usuario> findByActivoTrue();

    /** Filtros opcionales: si un parametro es null no filtra por el. */
    @Query("select u from Usuario u where (:rol is null or u.rol = :rol) "
            + "and (:activo is null or u.activo = :activo) order by u.id")
    List<Usuario> buscar(@Param("rol") Rol rol, @Param("activo") Boolean activo);
}
