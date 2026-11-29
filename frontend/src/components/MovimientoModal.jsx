import { useState } from 'react';
import { api } from '../services/api.js';
import Modal from './Modal.jsx';
import { Campo, Mensaje } from './ui.jsx';
import { SUBTIPOS_ENTRADA, SUBTIPOS_SALIDA, hoyISO, labelSubtipo } from '../utils/format.js';

/** Registro de una entrada o salida de mercadería (RF-04, RF-05, RF-10). */
export function MovimientoModal({ sucursales, productos, esAdmin, usuario, preset, onClose, onGuardado }) {
  const [f, setF] = useState({
    sucursalId: preset?.sucursalId || (esAdmin ? '' : usuario.sucursalId),
    productoId: preset?.productoId || '',
    tipo: preset?.tipo || 'ENTRADA',
    subtipo: preset?.tipo === 'SALIDA' ? 'VENTA' : 'COMPRA',
    cantidad: '',
    motivo: '',
    fechaVencimiento: '',
  });
  const [error, setError] = useState('');
  const [guardando, setGuardando] = useState(false);

  const producto = productos.find((p) => p.id === f.productoId);
  const subtipos = f.tipo === 'ENTRADA' ? SUBTIPOS_ENTRADA : SUBTIPOS_SALIDA;
  const pideVencimiento = f.tipo === 'ENTRADA' && producto?.perecedero && f.subtipo !== 'AJUSTE';

  const cambiarTipo = (tipo) => setF({ ...f, tipo, subtipo: tipo === 'ENTRADA' ? 'COMPRA' : 'VENTA' });

  const guardar = async () => {
    setError('');
    setGuardando(true);
    try {
      await api.post('/api/movimientos', {
        productoId: f.productoId,
        sucursalId: f.sucursalId || null,
        tipo: f.tipo,
        subtipo: f.subtipo,
        cantidad: Number(f.cantidad),
        motivo: f.motivo || null,
        fechaVencimiento: pideVencimiento && f.fechaVencimiento ? f.fechaVencimiento : null,
      });
      onGuardado();
    } catch (e) {
      setError(e.message);
    } finally {
      setGuardando(false);
    }
  };

  const valido = f.productoId && f.sucursalId && Number(f.cantidad) >= 1 && (!pideVencimiento || f.fechaVencimiento);
  return (
    <Modal
      titulo="Registrar movimiento"
      onClose={onClose}
      pie={
        <>
          <button className="btn" onClick={onClose}>Cancelar</button>
          <button className="btn primario" onClick={guardar} disabled={guardando || !valido}>Registrar</button>
        </>
      }
    >
      <Mensaje>{error}</Mensaje>
      <div className="form-grid">
        {esAdmin && (
          <Campo etiqueta="Sucursal" completo>
            <select value={f.sucursalId} onChange={(e) => setF({ ...f, sucursalId: e.target.value })}>
              <option value="">Seleccionar…</option>
              {sucursales.map((s) => <option key={s.id} value={s.id}>{s.nombre}</option>)}
            </select>
          </Campo>
        )}
        <Campo etiqueta="Producto" completo>
          <select value={f.productoId} onChange={(e) => setF({ ...f, productoId: e.target.value })}>
            <option value="">Seleccionar…</option>
            {productos.map((p) => <option key={p.id} value={p.id}>{p.nombre}{p.perecedero ? ' (perecedero)' : ''}</option>)}
          </select>
        </Campo>
        <Campo etiqueta="Tipo">
          <select value={f.tipo} onChange={(e) => cambiarTipo(e.target.value)}>
            <option value="ENTRADA">Entrada</option>
            <option value="SALIDA">Salida</option>
          </select>
        </Campo>
        <Campo etiqueta="Motivo">
          <select value={f.subtipo} onChange={(e) => setF({ ...f, subtipo: e.target.value })}>
            {subtipos.map((s) => <option key={s} value={s}>{labelSubtipo(s)}</option>)}
          </select>
        </Campo>
        <Campo etiqueta={`Cantidad${producto ? ` (${producto.unidadMedida})` : ''}`}>
          <input type="number" min="1" step="1" value={f.cantidad} onChange={(e) => setF({ ...f, cantidad: e.target.value })} />
        </Campo>
        {pideVencimiento && (
          <Campo etiqueta="Fecha de vencimiento" ayuda="Obligatoria para productos perecederos">
            <input type="date" min={hoyISO()} value={f.fechaVencimiento} onChange={(e) => setF({ ...f, fechaVencimiento: e.target.value })} />
          </Campo>
        )}
        <Campo etiqueta="Observación" completo>
          <input value={f.motivo} onChange={(e) => setF({ ...f, motivo: e.target.value })} placeholder="Opcional" />
        </Campo>
      </div>
    </Modal>
  );
}

/** Transferencia entre sucursales: genera una salida en el origen y una entrada en el destino. */
export function TransferenciaModal({ sucursales, productos, esAdmin, usuario, onClose, onGuardado }) {
  const [f, setF] = useState({
    sucursalOrigenId: esAdmin ? '' : usuario.sucursalId,
    sucursalDestinoId: '',
    productoId: '',
    cantidad: '',
    motivo: '',
    fechaVencimiento: '',
  });
  const [error, setError] = useState('');
  const [guardando, setGuardando] = useState(false);
  const producto = productos.find((p) => p.id === f.productoId);

  const guardar = async () => {
    setError('');
    setGuardando(true);
    try {
      await api.post('/api/movimientos/transferencia', {
        productoId: f.productoId,
        sucursalOrigenId: f.sucursalOrigenId,
        sucursalDestinoId: f.sucursalDestinoId,
        cantidad: Number(f.cantidad),
        motivo: f.motivo || null,
        fechaVencimiento: f.fechaVencimiento || null,
      });
      onGuardado();
    } catch (e) {
      setError(e.message);
    } finally {
      setGuardando(false);
    }
  };

  const valido = f.productoId && f.sucursalOrigenId && f.sucursalDestinoId && f.sucursalOrigenId !== f.sucursalDestinoId && Number(f.cantidad) >= 1;
  return (
    <Modal
      titulo="Transferir entre sucursales"
      onClose={onClose}
      pie={
        <>
          <button className="btn" onClick={onClose}>Cancelar</button>
          <button className="btn primario" onClick={guardar} disabled={guardando || !valido}>Transferir</button>
        </>
      }
    >
      <Mensaje>{error}</Mensaje>
      <div className="form-grid">
        <Campo etiqueta="Sucursal de origen">
          <select value={f.sucursalOrigenId} disabled={!esAdmin} onChange={(e) => setF({ ...f, sucursalOrigenId: e.target.value })}>
            <option value="">Seleccionar…</option>
            {sucursales.map((s) => <option key={s.id} value={s.id}>{s.nombre}</option>)}
          </select>
        </Campo>
        <Campo etiqueta="Sucursal de destino">
          <select value={f.sucursalDestinoId} onChange={(e) => setF({ ...f, sucursalDestinoId: e.target.value })}>
            <option value="">Seleccionar…</option>
            {sucursales.filter((s) => s.id !== f.sucursalOrigenId).map((s) => <option key={s.id} value={s.id}>{s.nombre}</option>)}
          </select>
        </Campo>
        <Campo etiqueta="Producto" completo>
          <select value={f.productoId} onChange={(e) => setF({ ...f, productoId: e.target.value })}>
            <option value="">Seleccionar…</option>
            {productos.map((p) => <option key={p.id} value={p.id}>{p.nombre}</option>)}
          </select>
        </Campo>
        <Campo etiqueta={`Cantidad${producto ? ` (${producto.unidadMedida})` : ''}`}>
          <input type="number" min="1" step="1" value={f.cantidad} onChange={(e) => setF({ ...f, cantidad: e.target.value })} />
        </Campo>
        {producto?.perecedero && (
          <Campo etiqueta="Fecha de vencimiento" ayuda="Si se deja vacía, se usa la del stock de origen">
            <input type="date" min={hoyISO()} value={f.fechaVencimiento} onChange={(e) => setF({ ...f, fechaVencimiento: e.target.value })} />
          </Campo>
        )}
        <Campo etiqueta="Observación" completo>
          <input value={f.motivo} onChange={(e) => setF({ ...f, motivo: e.target.value })} placeholder="Opcional" />
        </Campo>
      </div>
    </Modal>
  );
}
