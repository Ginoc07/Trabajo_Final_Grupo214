package com.grupo214.inventario.repository;

import com.grupo214.inventario.model.MovimientoStock;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MovimientoStockRepository extends MongoRepository<MovimientoStock, String> {

    Optional<MovimientoStock> findByMovimientoOrigenId(String movimientoOrigenId);

    List<MovimientoStock> findByMovimientoOrigenIdIn(Collection<String> ids);
}
