package com.grupo214.inventario.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("proveedor")
public class Proveedor {

    @Id
    public String id;
    public String nombre;
    @Indexed(unique = true)
    public String cuit;
    public String contacto;
    public String email;
    public String telefono;
    public boolean activo = true;
}
