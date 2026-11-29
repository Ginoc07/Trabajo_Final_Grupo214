# Referencia de la API REST

**Base URL local:** `http://localhost:8080` · **Formato:** JSON · **Autenticación:** `Authorization: Bearer <token>`

Los errores devuelven `{ timestamp, status, error, message, details? }`. Códigos usados: `400` datos inválidos o regla de negocio
violada, `401` sin sesión, `403` sin permisos, `404` no encontrado, `409` conflicto (duplicado o estado inválido).

Roles: **ADM** = `ADMIN_CENTRAL`, **ENC** = `ENCARGADO_SUCURSAL` (solo opera sobre su sucursal, regla 7).

## Autenticación (módulo 1)

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| POST | `/api/auth/login` | Público | Body `{email, password}` → `{token, usuario}` |
| GET | `/api/auth/me` | ADM, ENC | Usuario autenticado |
| GET | `/api/health` | Público | Health check (`{status:"UP"}`) |

## Usuarios (módulo 2) — solo ADM

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/api/usuarios` | Listar |
| POST | `/api/usuarios` | Crear `{nombre, email, password, rol, sucursalId?}` |
| PUT | `/api/usuarios/{id}` | Modificar (la contraseña es opcional) |
| DELETE | `/api/usuarios/{id}` | Baja lógica |

## Categorías (módulo 3)

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| GET | `/api/categorias` | ADM, ENC | Listar |
| POST / PUT / DELETE | `/api/categorias[/{id}]` | ADM | `{nombre, atributosEsperados[]}`. No se elimina si tiene productos |

## Productos (módulo 4)

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| GET | `/api/productos?q=&categoriaId=&incluirInactivos=` | ADM, ENC | Listar / buscar |
| POST / PUT | `/api/productos[/{id}]` | ADM | `{nombre, descripcion?, categoriaId, unidadMedida, precio, perecedero, atributosVariables}` |
| DELETE | `/api/productos/{id}` | ADM | Baja lógica (solo sin stock) |
| POST | `/api/productos/{id}/reactivar` | ADM | Reactivar |

Regla 2: `atributosVariables` debe incluir todos los atributos que la categoría declara en `atributosEsperados`.

## Sucursales (módulo 5)

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| GET | `/api/sucursales` | ADM, ENC | Listar activas (ADM puede `?incluirInactivas=true`) |
| GET/POST/PUT | `/api/sucursales[/{id}]` | ADM | `{nombre, direccion, responsableId?}` |
| DELETE | `/api/sucursales/{id}` | ADM | Baja lógica (solo sin stock) |
| POST | `/api/sucursales/{id}/reactivar` | ADM | Reactivar |

## Stock (módulo 6)

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| GET | `/api/stock?sucursalId=&productoId=&soloBajoMinimo=&q=` | ADM, ENC | Con `sucursalId`: todo el catálogo activo con su stock (0 si no hay registro). ENC siempre ve su sucursal |
| PUT | `/api/stock/minimo` | ADM | `{productoId, sucursalId, stockMinimo}` (RF-07). Con 0 no se generan alertas |

El stock **no se edita directamente** (regla 9): solo cambia mediante movimientos.

## Movimientos de stock (módulo 7)

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| GET | `/api/movimientos?sucursalId=&productoId=&tipo=&desde=&hasta=&limite=` | ADM, ENC | Historial (fechas `yyyy-MM-dd`) |
| POST | `/api/movimientos` | ADM, ENC | `{productoId, sucursalId?, tipo, subtipo, cantidad, motivo?, fechaVencimiento?}` |
| POST | `/api/movimientos/transferencia` | ADM, ENC | `{productoId, sucursalOrigenId, sucursalDestinoId, cantidad, motivo?, fechaVencimiento?}` → salida + entrada |
| POST | `/api/movimientos/{id}/anular` | ADM | Genera un ajuste inverso (regla 6). Body opcional `{motivo}` |

Motivos válidos — **ENTRADA:** COMPRA, TRANSFERENCIA, DEVOLUCION, AJUSTE · **SALIDA:** VENTA, TRANSFERENCIA, MERMA, VENCIMIENTO, AJUSTE.
Una salida mayor al stock disponible responde `400` (regla 1). Las entradas de productos perecederos exigen `fechaVencimiento`.

## Alertas (módulos 8, 9, 10 y 14)

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| GET | `/api/alertas?resuelta=&tipo=&sucursalId=` | ADM, ENC | ENC ve solo las de su sucursal (sin aprobaciones de monto) |
| PATCH | `/api/alertas/{id}/resolver` | ADM, ENC | Marca como resuelta |
| POST | `/api/alertas/verificar` | ADM | Ejecuta la verificación de vencimientos y reintenta emails pendientes |

Tipos: `STOCK_MINIMO`, `VENCIMIENTO_PROXIMO`, `APROBACION_MONTO`.

## Proveedores (módulo 11) — solo ADM

`GET/POST /api/proveedores`, `GET/PUT/DELETE /api/proveedores/{id}` · `{nombre, cuit, contacto?, email?, telefono?}`. El CUIT es único.

## Órdenes de compra (módulo 12)

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| GET | `/api/ordenes-compra?estado=` | ADM, ENC | ENC ve solo las dirigidas a su sucursal |
| GET | `/api/ordenes-compra/configuracion` | ADM, ENC | `{umbralAprobacion}` |
| POST | `/api/ordenes-compra` | ADM | `{proveedorId, sucursalDestinoId, items:[{productoId,cantidad,precioUnitario}], observaciones?}` |
| POST | `/api/ordenes-compra/{id}/aprobar` · `/rechazar` · `/cancelar` | ADM | Cambios de estado |
| POST | `/api/ordenes-compra/{id}/recibir` | ADM, ENC (destino) | `{vencimientos:{productoId:"yyyy-MM-dd"}}`. Genera entradas por compra |

Estados: `PENDIENTE` → `APROBADA` → `RECIBIDA`; también `RECHAZADA` y `CANCELADA`. Si el total **supera** el umbral configurado
(`UMBRAL_APROBACION`) la orden nace `PENDIENTE` y se notifica por email al administrador (regla 8); si no, nace `APROBADA`.

## Reportes y panel (módulo 13)

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| GET | `/api/dashboard` | ADM, ENC | Indicadores del panel principal |
| GET | `/api/reportes/stock-consolidado` | ADM | Total por producto con desglose por sucursal (vista calculada, regla 3) |
| GET | `/api/reportes/movimientos?desde=&hasta=&sucursalId=` | ADM, ENC | Resumen por motivo y por sucursal (30 días por defecto) |
| GET | `/api/reportes/vencimientos?dias=` | ADM, ENC | Perecederos que vencen dentro de N días o ya vencidos |
