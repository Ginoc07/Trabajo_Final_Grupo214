import { useState } from 'react';
import { api } from '../services/api.js';
import { useAuth } from '../context/AuthContext.jsx';
import Modal from '../components/Modal.jsx';
import { Badge, Campo, Encabezado, Mensaje, Tabla, useCarga } from '../components/ui.jsx';
import { fmtFechaHora, fmtMoneda, hoyISO } from '../utils/format.js';

const COLOR_ESTADO = { PENDIENTE: 'aviso', APROBADA: 'info', RECIBIDA: 'ok', RECHAZADA: 'mal', CANCELADA: 'neutro' };
const TEXTO_ESTADO = { PENDIENTE: 'Pendiente de aprobación', APROBADA: 'Aprobada', RECIBIDA: 'Recibida', RECHAZADA: 'Rechazada', CANCELADA: 'Cancelada' };

export default function OrdenesCompra() {
  const { esAdmin } = useAuth();
  const [estado, setEstado] = useState('');
  const { datos: base } = useCarga(async () => {
    const [sucursales, productos, config, proveedores] = await Promise.all([
      api.get('/api/sucursales'),
      api.get('/api/productos'),
      api.get('/api/ordenes-compra/configuracion'),
      esAdmin ? api.get('/api/proveedores') : Promise.resolve([]),
    ]);
    return { sucursales, productos, config, proveedores };
  });
  const { datos, cargando, error, recargar } = useCarga(() => api.get('/api/ordenes-compra', { estado }), [estado]);
  const [modal, setModal] = useState(null); // { tipo: 'nueva' | 'detalle' | 'recibir', orden? }
  const [msg, setMsg] = useState({ tipo: 'exito', texto: '' });

  const accion = async (promesa, ok) => {
    try {
      await promesa();
      setMsg({ tipo: 'exito', texto: ok });
      recargar();
    } catch (e) {
      setMsg({ tipo: 'error', texto: e.message });
    }
  };

  const columnas = [
    { titulo: 'Fecha', render: (o) => fmtFechaHora(o.fecha) },
    { titulo: 'Proveedor', render: (o) => <strong>{o.proveedorNombre}</strong> },
    { titulo: 'Destino', render: (o) => o.sucursalDestinoNombre },
    { titulo: 'Ítems', num: true, render: (o) => o.items.length },
    { titulo: 'Total', num: true, render: (o) => fmtMoneda(o.montoTotal) },
    { titulo: 'Estado', render: (o) => <Badge tipo={COLOR_ESTADO[o.estado]}>{TEXTO_ESTADO[o.estado]}</Badge> },
    {
      titulo: '', acciones: true,
      render: (o) => (
        <>
          <button className="btn chico" onClick={() => setModal({ tipo: 'detalle', orden: o })}>Detalle</button>
          {esAdmin && o.estado === 'PENDIENTE' && (
            <>
              {' '}<button className="btn chico primario" onClick={() => accion(() => api.post(`/api/ordenes-compra/${o.id}/aprobar`), 'Orden aprobada')}>Aprobar</button>
              {' '}<button className="btn chico peligro" onClick={() => window.confirm('¿Rechazar la orden?') && accion(() => api.post(`/api/ordenes-compra/${o.id}/rechazar`), 'Orden rechazada')}>Rechazar</button>
            </>
          )}
          {o.estado === 'APROBADA' && <>{' '}<button className="btn chico primario" onClick={() => setModal({ tipo: 'recibir', orden: o })}>Recibir</button></>}
          {esAdmin && (o.estado === 'PENDIENTE' || o.estado === 'APROBADA') && (
            <>{' '}<button className="btn chico" onClick={() => window.confirm('¿Cancelar la orden?') && accion(() => api.post(`/api/ordenes-compra/${o.id}/cancelar`), 'Orden cancelada')}>Cancelar</button></>
          )}
        </>
      ),
    },
  ];

  return (
    <>
      <Encabezado titulo="Órdenes de compra" subtitulo={`Las órdenes que superan ${base ? fmtMoneda(base.config.umbralAprobacion) : '…'} requieren aprobación del administrador central`}>
        {esAdmin && <button className="btn primario" onClick={() => setModal({ tipo: 'nueva' })}>+ Nueva orden</button>}
      </Encabezado>
      <div className="filtros">
        <label>Estado
          <select value={estado} onChange={(e) => setEstado(e.target.value)}>
            <option value="">Todos</option>
            {Object.entries(TEXTO_ESTADO).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select>
        </label>
      </div>
      <Mensaje>{error}</Mensaje>
      <Mensaje tipo={msg.tipo} onClose={() => setMsg({ ...msg, texto: '' })}>{msg.texto}</Mensaje>
      <Tabla cargando={cargando} filas={datos || []} columnas={columnas} vacio="No hay órdenes de compra" />

      {modal?.tipo === 'nueva' && base && (
        <NuevaOrden base={base} onClose={() => setModal(null)} onGuardado={(o) => { setModal(null); setMsg({ tipo: 'exito', texto: o.requiereAprobacion ? 'Orden creada: requiere aprobación por superar el monto configurado' : 'Orden creada y aprobada automáticamente' }); recargar(); }} />
      )}
      {modal?.tipo === 'detalle' && <Detalle orden={modal.orden} onClose={() => setModal(null)} />}
      {modal?.tipo === 'recibir' && base && (
        <Recibir orden={modal.orden} productos={base.productos} onClose={() => setModal(null)} onGuardado={() => { setModal(null); setMsg({ tipo: 'exito', texto: 'Mercadería recibida: el stock de la sucursal fue actualizado' }); recargar(); }} />
      )}
    </>
  );
}

function Detalle({ orden, onClose }) {
  return (
    <Modal titulo="Detalle de la orden" onClose={onClose} ancho pie={<button className="btn" onClick={onClose}>Cerrar</button>}>
      <p>
        <strong>{orden.proveedorNombre}</strong> → {orden.sucursalDestinoNombre}<br />
        <small>Solicitada por {orden.solicitanteNombre} el {fmtFechaHora(orden.fecha)}</small><br />
        <Badge tipo={COLOR_ESTADO[orden.estado]}>{TEXTO_ESTADO[orden.estado]}</Badge>{' '}
        {orden.requiereAprobacion && orden.aprobadaPorNombre && <small>Resuelta por {orden.aprobadaPorNombre} ({fmtFechaHora(orden.fechaAprobacion)})</small>}
      </p>
      {orden.observaciones && <p>Observaciones: {orden.observaciones}</p>}
      <div className="tabla-wrap">
        <table>
          <thead><tr><th>Producto</th><th className="num">Cantidad</th><th className="num">Precio unit.</th><th className="num">Subtotal</th></tr></thead>
          <tbody>
            {orden.items.map((i) => (
              <tr key={i.id}><td>{i.productoNombre}</td><td className="num">{i.cantidad}</td><td className="num">{fmtMoneda(i.precioUnitario)}</td><td className="num">{fmtMoneda(i.subtotal)}</td></tr>
            ))}
          </tbody>
        </table>
      </div>
      <div className="total-orden">Total: {fmtMoneda(orden.montoTotal)}</div>
    </Modal>
  );
}

function NuevaOrden({ base, onClose, onGuardado }) {
  const [f, setF] = useState({ proveedorId: '', sucursalDestinoId: '', observaciones: '' });
  const [items, setItems] = useState([{ productoId: '', cantidad: '1', precioUnitario: '' }]);
  const [error, setError] = useState('');
  const [guardando, setGuardando] = useState(false);

  const total = items.reduce((acc, i) => acc + (Number(i.cantidad) || 0) * (Number(i.precioUnitario) || 0), 0);
  const requiereAprobacion = total > Number(base.config.umbralAprobacion);

  const setItem = (idx, cambios) => setItems(items.map((it, i) => (i === idx ? { ...it, ...cambios } : it)));
  const elegirProducto = (idx, productoId) => {
    const p = base.productos.find((x) => x.id === productoId);
    setItem(idx, { productoId, precioUnitario: p ? String(p.precio) : '' });
  };

  const guardar = async () => {
    setError('');
    setGuardando(true);
    try {
      const orden = await api.post('/api/ordenes-compra', {
        proveedorId: f.proveedorId,
        sucursalDestinoId: f.sucursalDestinoId,
        observaciones: f.observaciones || null,
        items: items.map((i) => ({ productoId: i.productoId, cantidad: Number(i.cantidad), precioUnitario: Number(i.precioUnitario) })),
      });
      onGuardado(orden);
    } catch (e) {
      setError(e.message);
    } finally {
      setGuardando(false);
    }
  };

  const valido = f.proveedorId && f.sucursalDestinoId && items.length > 0 && items.every((i) => i.productoId && Number(i.cantidad) >= 1 && i.precioUnitario !== '' && Number(i.precioUnitario) >= 0);
  return (
    <Modal
      titulo="Nueva orden de compra"
      ancho
      onClose={onClose}
      pie={
        <>
          <button className="btn" onClick={onClose}>Cancelar</button>
          <button className="btn primario" onClick={guardar} disabled={guardando || !valido}>Crear orden</button>
        </>
      }
    >
      <Mensaje>{error}</Mensaje>
      <div className="form-grid">
        <Campo etiqueta="Proveedor">
          <select value={f.proveedorId} onChange={(e) => setF({ ...f, proveedorId: e.target.value })}>
            <option value="">Seleccionar…</option>
            {base.proveedores.map((p) => <option key={p.id} value={p.id}>{p.nombre}</option>)}
          </select>
        </Campo>
        <Campo etiqueta="Sucursal destino">
          <select value={f.sucursalDestinoId} onChange={(e) => setF({ ...f, sucursalDestinoId: e.target.value })}>
            <option value="">Seleccionar…</option>
            {base.sucursales.map((s) => <option key={s.id} value={s.id}>{s.nombre}</option>)}
          </select>
        </Campo>
      </div>
      <h3 style={{ marginTop: 18 }}>Ítems</h3>
      <div className="items-orden">
        {items.map((it, idx) => (
          <div className="fila" key={idx}>
            <select value={it.productoId} onChange={(e) => elegirProducto(idx, e.target.value)}>
              <option value="">Producto…</option>
              {base.productos.map((p) => <option key={p.id} value={p.id}>{p.nombre}</option>)}
            </select>
            <input type="number" min="1" step="1" value={it.cantidad} onChange={(e) => setItem(idx, { cantidad: e.target.value })} placeholder="Cant." />
            <input type="number" min="0" step="0.01" value={it.precioUnitario} onChange={(e) => setItem(idx, { precioUnitario: e.target.value })} placeholder="Precio" />
            <button className="btn chico peligro" onClick={() => setItems(items.filter((_, i) => i !== idx))} disabled={items.length === 1} aria-label="Quitar ítem">×</button>
          </div>
        ))}
      </div>
      <button className="btn chico" onClick={() => setItems([...items, { productoId: '', cantidad: '1', precioUnitario: '' }])}>+ Agregar ítem</button>
      <div className="total-orden">Total: {fmtMoneda(total)}</div>
      {requiereAprobacion && (
        <Mensaje tipo="aviso">El total supera {fmtMoneda(base.config.umbralAprobacion)}: la orden quedará pendiente de aprobación y se notificará por email.</Mensaje>
      )}
      <Campo etiqueta="Observaciones" completo>
        <input value={f.observaciones} onChange={(e) => setF({ ...f, observaciones: e.target.value })} placeholder="Opcional" />
      </Campo>
    </Modal>
  );
}

function Recibir({ orden, productos, onClose, onGuardado }) {
  const perecederos = orden.items.filter((i) => productos.find((p) => p.id === i.productoId)?.perecedero);
  const [venc, setVenc] = useState({});
  const [error, setError] = useState('');
  const [guardando, setGuardando] = useState(false);

  const confirmar = async () => {
    setError('');
    setGuardando(true);
    try {
      await api.post(`/api/ordenes-compra/${orden.id}/recibir`, { vencimientos: venc });
      onGuardado();
    } catch (e) {
      setError(e.message);
    } finally {
      setGuardando(false);
    }
  };

  const completo = perecederos.every((i) => venc[i.productoId]);
  return (
    <Modal
      titulo="Recibir mercadería"
      onClose={onClose}
      pie={
        <>
          <button className="btn" onClick={onClose}>Cancelar</button>
          <button className="btn primario" onClick={confirmar} disabled={guardando || !completo}>Confirmar recepción</button>
        </>
      }
    >
      <Mensaje>{error}</Mensaje>
      <p>
        Se registrará una <strong>entrada por compra</strong> en <strong>{orden.sucursalDestinoNombre}</strong> por cada ítem de la orden:
      </p>
      <ul>{orden.items.map((i) => <li key={i.id}>{i.cantidad} × {i.productoNombre}</li>)}</ul>
      {perecederos.length > 0 && (
        <>
          <h3>Fechas de vencimiento (productos perecederos)</h3>
          <div className="form-grid">
            {perecederos.map((i) => (
              <Campo key={i.productoId} etiqueta={i.productoNombre}>
                <input type="date" min={hoyISO()} value={venc[i.productoId] || ''} onChange={(e) => setVenc({ ...venc, [i.productoId]: e.target.value })} />
              </Campo>
            ))}
          </div>
        </>
      )}
    </Modal>
  );
}
