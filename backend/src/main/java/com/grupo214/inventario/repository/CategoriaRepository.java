package com.grupo214.inventario.repository;

import com.grupo214.inventario.model.Categoria;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface CategoriaRepository extends MongoRepository<Categoria, String> {

    Optional<Categoria> findByNombreIgnoreCase(String nombre);
}
