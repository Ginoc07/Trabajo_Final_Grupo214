package com.grupo214.inventario.repository;

import com.grupo214.inventario.model.StockSucursal;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface StockSucursalRepository extends MongoRepository<StockSucursal, String> {

    Optional<StockSucursal> findByProductoIdAndSucursalId(String productoId, String sucursalId);

    List<StockSucursal> findBySucursalId(String sucursalId);

    List<StockSucursal> findByProductoId(String productoId);

    List<StockSucursal> findByFechaVencimientoLessThanEqualAndCantidadActualGreaterThan(LocalDate fecha, int cantidad);

    boolean existsByProductoIdAndCantidadActualGreaterThan(String productoId, int cantidad);
}
