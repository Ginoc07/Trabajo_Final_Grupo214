package com.grupo214.inventario.repository;

import com.grupo214.inventario.model.Enums.Rol;
import com.grupo214.inventario.model.Usuario;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends MongoRepository<Usuario, String> {

    Optional<Usuario> findByEmail(String email);

    boolean existsByEmail(String email);

    List<Usuario> findByRolAndActivoTrue(Rol rol);

    List<Usuario> findBySucursalIdAndActivoTrue(String sucursalId);

    boolean existsBySucursalId(String sucursalId);
}
