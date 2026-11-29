package com.grupo214.inventario.model;

import com.grupo214.inventario.model.Enums.TipoAlerta;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.time.Instant;

@Document("alerta")
@CompoundIndexes({
        @CompoundIndex(name = "cola_notificacion", def = "{'notificada': 1, 'fechaGeneracion': 1}"),
        @CompoundIndex(name = "sucursal_resuelta", def = "{'sucursalId': 1, 'resuelta': 1}")
})
public class Alerta {

    @Id
    public String id;
    public TipoAlerta tipo;
    @Field(targetType = FieldType.OBJECT_ID)
    public String productoId;
    @Field(targetType = FieldType.OBJECT_ID)
    public String sucursalId;
    @Field(targetType = FieldType.OBJECT_ID)
    public String ordenCompraId;
    public String mensaje;
    public Instant fechaGeneracion;
    public boolean notificada;
    public Instant fechaNotificacion;
    public boolean resuelta;
}
