package com.grupo214.inventario.repository;

import com.grupo214.inventario.model.Sucursal;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface SucursalRepository extends MongoRepository<Sucursal, String> {

    List<Sucursal> findByActivaTrue();

    Optional<Sucursal> findByNombreIgnoreCase(String nombre);
}
