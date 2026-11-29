package com.grupo214.inventario.repository;

import com.grupo214.inventario.model.Producto;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface ProductoRepository extends MongoRepository<Producto, String> {

    List<Producto> findByActivoTrue();

    boolean existsByCategoriaId(String categoriaId);
}
