package com.grupo214.inventario.repository;

import com.grupo214.inventario.model.Proveedor;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface ProveedorRepository extends MongoRepository<Proveedor, String> {

    Optional<Proveedor> findByCuit(String cuit);
}
