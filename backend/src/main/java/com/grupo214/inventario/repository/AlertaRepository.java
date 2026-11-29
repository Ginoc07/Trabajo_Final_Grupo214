package com.grupo214.inventario.repository;

import com.grupo214.inventario.model.Alerta;
import com.grupo214.inventario.model.Enums.TipoAlerta;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface AlertaRepository extends MongoRepository<Alerta, String> {

    List<Alerta> findByTipoAndProductoIdAndSucursalIdAndResueltaFalse(TipoAlerta tipo, String productoId, String sucursalId);

    List<Alerta> findByTipoAndOrdenCompraIdAndResueltaFalse(TipoAlerta tipo, String ordenCompraId);

    List<Alerta> findByNotificadaFalseAndResueltaFalseOrderByFechaGeneracionAsc();

    long countByResueltaFalse();

    long countBySucursalIdAndResueltaFalse(String sucursalId);
}
