package com.grupo214.inventario.repository;

import com.grupo214.inventario.model.ItemOrdenCompra;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Collection;
import java.util.List;

public interface ItemOrdenCompraRepository extends MongoRepository<ItemOrdenCompra, String> {

    List<ItemOrdenCompra> findByOrdenCompraId(String ordenCompraId);

    List<ItemOrdenCompra> findByOrdenCompraIdIn(Collection<String> ordenCompraIds);
}
