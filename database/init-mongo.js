// Script de inicialización de MongoDB (opcional).
//
// La aplicación (Spring Data) crea los índices automáticamente al arrancar
// (spring.data.mongodb.auto-index-creation=true) y carga los datos iniciales con DataSeeder.
// Este script sirve para crear las colecciones con validación de esquema y los índices
// descriptos en database/esquema-base-datos.md ANTES de iniciar el backend, o para inspeccionarlos.
//
// Uso (mongosh):
//   mongosh "mongodb://localhost:27017/inventario" database/init-mongo.js
//   mongosh "mongodb+srv://USUARIO:CLAVE@cluster0.xxxxx.mongodb.net/inventario" database/init-mongo.js

const dbName = db.getName();
print(`Inicializando base de datos "${dbName}"...`);

function crearColeccion(nombre, validador) {
  const existe = db.getCollectionNames().includes(nombre);
  if (!existe) {
    db.createCollection(nombre, validador ? { validator: { $jsonSchema: validador }, validationLevel: 'moderate' } : {});
    print(`  + colección ${nombre}`);
  } else {
    print(`  = colección ${nombre} (ya existe)`);
  }
}

// ---------- Colecciones con validación ----------
crearColeccion('categoria', {
  bsonType: 'object',
  required: ['nombre'],
  properties: { nombre: { bsonType: 'string' }, atributosEsperados: { bsonType: 'array', items: { bsonType: 'string' } } },
});

crearColeccion('producto', {
  bsonType: 'object',
  required: ['nombre', 'categoriaId', 'unidadMedida', 'precio', 'perecedero'],
  properties: {
    nombre: { bsonType: 'string' },
    categoriaId: { bsonType: 'objectId' },
    unidadMedida: { bsonType: 'string' },
    precio: { bsonType: ['decimal', 'double', 'int', 'long'], minimum: 0 },
    perecedero: { bsonType: 'bool' },
    atributosVariables: { bsonType: 'object' },
    activo: { bsonType: 'bool' },
  },
});

crearColeccion('sucursal', {
  bsonType: 'object',
  required: ['nombre', 'direccion'],
  properties: { nombre: { bsonType: 'string' }, direccion: { bsonType: 'string' }, responsableId: { bsonType: ['objectId', 'null'] }, activa: { bsonType: 'bool' } },
});

crearColeccion('stock_sucursal', {
  bsonType: 'object',
  required: ['productoId', 'sucursalId', 'cantidadActual'],
  properties: {
    productoId: { bsonType: 'objectId' },
    sucursalId: { bsonType: 'objectId' },
    // Regla de negocio 1: el stock nunca es negativo
    cantidadActual: { bsonType: ['int', 'long', 'double'], minimum: 0 },
    stockMinimo: { bsonType: ['int', 'long', 'double'], minimum: 0 },
  },
});

crearColeccion('movimiento_stock', {
  bsonType: 'object',
  required: ['productoId', 'sucursalId', 'usuarioId', 'tipo', 'subtipo', 'cantidad', 'fecha'],
  properties: {
    tipo: { enum: ['ENTRADA', 'SALIDA'] },
    subtipo: { enum: ['COMPRA', 'TRANSFERENCIA', 'DEVOLUCION', 'VENTA', 'MERMA', 'VENCIMIENTO', 'AJUSTE'] },
    cantidad: { bsonType: ['int', 'long', 'double'], minimum: 1 },
  },
});

crearColeccion('usuario', {
  bsonType: 'object',
  required: ['nombre', 'email', 'passwordHash', 'rol'],
  properties: { email: { bsonType: 'string' }, rol: { enum: ['ADMIN_CENTRAL', 'ENCARGADO_SUCURSAL'] } },
});

crearColeccion('proveedor', { bsonType: 'object', required: ['nombre', 'cuit'], properties: { cuit: { bsonType: 'string' } } });

crearColeccion('orden_compra', {
  bsonType: 'object',
  required: ['proveedorId', 'estado', 'montoTotal'],
  properties: { estado: { enum: ['PENDIENTE', 'APROBADA', 'RECHAZADA', 'RECIBIDA', 'CANCELADA'] } },
});

crearColeccion('item_orden_compra', {
  bsonType: 'object',
  required: ['ordenCompraId', 'productoId', 'cantidad'],
  properties: { cantidad: { bsonType: ['int', 'long', 'double'], minimum: 1 } },
});

crearColeccion('alerta', {
  bsonType: 'object',
  required: ['tipo', 'fechaGeneracion'],
  properties: { tipo: { enum: ['STOCK_MINIMO', 'VENCIMIENTO_PROXIMO', 'APROBACION_MONTO'] } },
});

// ---------- Índices (ver sección 4 de esquema-base-datos.md) ----------
db.categoria.createIndex({ nombre: 1 }, { unique: true });

db.producto.createIndex({ categoriaId: 1 });
db.producto.createIndex({ nombre: 'text' });
db.producto.createIndex({ activo: 1 });

db.sucursal.createIndex({ nombre: 1 }, { unique: true });

db.stock_sucursal.createIndex({ productoId: 1, sucursalId: 1 }, { unique: true, name: 'producto_sucursal_unico' });
db.stock_sucursal.createIndex({ sucursalId: 1, cantidadActual: 1 }, { name: 'sucursal_cantidad' });
db.stock_sucursal.createIndex({ fechaVencimiento: 1 });

db.movimiento_stock.createIndex({ sucursalId: 1, fecha: -1 }, { name: 'sucursal_fecha' });
db.movimiento_stock.createIndex({ productoId: 1, fecha: -1 }, { name: 'producto_fecha' });
db.movimiento_stock.createIndex({ usuarioId: 1 });

db.usuario.createIndex({ email: 1 }, { unique: true });

db.proveedor.createIndex({ cuit: 1 }, { unique: true });

db.orden_compra.createIndex({ proveedorId: 1 });
db.orden_compra.createIndex({ estado: 1 });

db.item_orden_compra.createIndex({ ordenCompraId: 1 });

db.alerta.createIndex({ notificada: 1, fechaGeneracion: 1 }, { name: 'cola_notificacion' });
db.alerta.createIndex({ sucursalId: 1, resuelta: 1 }, { name: 'sucursal_resuelta' });

print('Listo. Al iniciar el backend por primera vez se crean el administrador y los datos de ejemplo (DataSeeder).');
