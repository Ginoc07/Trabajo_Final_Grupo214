package com.grupo214.inventario.repository;

import com.grupo214.inventario.model.Enums.EstadoOrden;
import com.grupo214.inventario.model.OrdenCompra;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface OrdenCompraRepository extends MongoRepository<OrdenCompra, String> {

    List<OrdenCompra> findByEstadoOrderByFechaDesc(EstadoOrden estado);

    boolean existsByProveedorId(String proveedorId);
}
