import { useState } from 'react';
import { api } from '../services/api.js';
import { useAuth } from '../context/AuthContext.jsx';
import Modal from '../components/Modal.jsx';
import { MovimientoModal, TransferenciaModal } from '../components/MovimientoModal.jsx';
import { Badge, Campo, Encabezado, Mensaje, Tabla, useCarga } from '../components/ui.jsx';
import { descargarCsv, fmtFechaHora, labelSubtipo } from '../utils/format.js';

export default function Movimientos() {
  const { usuario, esAdmin } = useAuth();
  const [filtros, setFiltros] = useState({ sucursalId: '', productoId: '', tipo: '', desde: '', hasta: '' });
  const { datos: base } = useCarga(async () => {
    const [sucursales, productos] = await Promise.all([api.get('/api/sucursales'), api.get('/api/productos')]);
    return { sucursales, productos };
  });
  const { datos, cargando, error, recargar } = useCarga(() => api.get('/api/movimientos', { ...filtros, limite: 300 }), [filtros]);
  const [modal, setModal] = useState(null); // 'mov' | 'transf'
  const [anular, setAnular] = useState(null);
  const [msg, setMsg] = useState({ tipo: 'exito', texto: '' });
  const set = (k) => (e) => setFiltros({ ...filtros, [k]: e.target.value });

  const exportar = () =>
    descargarCsv('movimientos.csv', [
      { titulo: 'Fecha', valor: (m) => fmtFechaHora(m.fecha) },
      { titulo: 'Sucursal', valor: (m) => m.sucursalNombre },
      { titulo: 'Producto', valor: (m) => m.productoNombre },
      { titulo: 'Tipo', valor: (m) => m.tipo },
      { titulo: 'Motivo', valor: (m) => labelSubtipo(m.subtipo) },
      { titulo: 'Cantidad', valor: (m) => m.cantidad },
      { titulo: 'Usuario', valor: (m) => m.usuarioNombre },
      { titulo: 'Observación', valor: (m) => m.motivo },
    ], datos || []);

  const columnas = [
    { titulo: 'Fecha', render: (m) => fmtFechaHora(m.fecha) },
    { titulo: 'Sucursal', render: (m) => m.sucursalNombre },
    { titulo: 'Producto', render: (m) => <strong>{m.productoNombre}</strong> },
    { titulo: 'Tipo', render: (m) => <Badge tipo={m.tipo === 'ENTRADA' ? 'ok' : 'aviso'}>{m.tipo === 'ENTRADA' ? 'Entrada' : 'Salida'}</Badge> },
    { titulo: 'Motivo', render: (m) => labelSubtipo(m.subtipo) },
    { titulo: 'Cantidad', num: true, render: (m) => (m.tipo === 'ENTRADA' ? '+' : '−') + m.cantidad },
    { titulo: 'Usuario', render: (m) => m.usuarioNombre },
    { titulo: 'Observación', render: (m) => <>{m.motivo || '—'} {m.anulado && <Badge tipo="mal">Anulado</Badge>}{m.movimientoOrigenId && <Badge tipo="neutro">Ajuste</Badge>}</> },
  ];
  if (esAdmin) {
    columnas.push({
      titulo: '', acciones: true,
      render: (m) => (!m.anulado && !m.movimientoOrigenId ? <button className="btn chico peligro" onClick={() => setAnular(m)}>Anular</button> : null),
    });
  }

  const listo = () => { setModal(null); setMsg({ tipo: 'exito', texto: 'Movimiento registrado correctamente' }); recargar(); };

  return (
    <>
      <Encabezado titulo="Movimientos de stock" subtitulo="Registro histórico e inmutable: los movimientos no se eliminan, solo se anulan con un ajuste inverso">
        <button className="btn" onClick={exportar} disabled={!datos?.length}>Exportar CSV</button>
        <button className="btn" onClick={() => setModal('transf')}>⇄ Transferencia</button>
        <button className="btn primario" onClick={() => setModal('mov')}>+ Registrar movimiento</button>
      </Encabezado>
      <div className="filtros">
        {esAdmin && (
          <label>Sucursal
            <select value={filtros.sucursalId} onChange={set('sucursalId')}>
              <option value="">Todas</option>
              {(base?.sucursales || []).map((s) => <option key={s.id} value={s.id}>{s.nombre}</option>)}
            </select>
          </label>
        )}
        <label>Producto
          <select value={filtros.productoId} onChange={set('productoId')}>
            <option value="">Todos</option>
            {(base?.productos || []).map((p) => <option key={p.id} value={p.id}>{p.nombre}</option>)}
          </select>
        </label>
        <label>Tipo
          <select value={filtros.tipo} onChange={set('tipo')}>
            <option value="">Todos</option>
            <option value="ENTRADA">Entradas</option>
            <option value="SALIDA">Salidas</option>
          </select>
        </label>
        <label>Desde<input type="date" value={filtros.desde} onChange={set('desde')} /></label>
        <label>Hasta<input type="date" value={filtros.hasta} onChange={set('hasta')} /></label>
      </div>
      <Mensaje>{error}</Mensaje>
      <Mensaje tipo={msg.tipo} onClose={() => setMsg({ ...msg, texto: '' })}>{msg.texto}</Mensaje>
      <Tabla cargando={cargando} filas={datos || []} columnas={columnas} vacio="No hay movimientos para los filtros seleccionados" />

      {modal === 'mov' && base && (
        <MovimientoModal sucursales={base.sucursales} productos={base.productos} esAdmin={esAdmin} usuario={usuario} onClose={() => setModal(null)} onGuardado={listo} />
      )}
      {modal === 'transf' && base && (
        <TransferenciaModal sucursales={base.sucursales} productos={base.productos} esAdmin={esAdmin} usuario={usuario} onClose={() => setModal(null)} onGuardado={listo} />
      )}
      {anular && (
        <AnularModal
          movimiento={anular}
          onClose={() => setAnular(null)}
          onGuardado={() => { setAnular(null); setMsg({ tipo: 'exito', texto: 'Movimiento anulado mediante un ajuste inverso' }); recargar(); }}
        />
      )}
    </>
  );
}

function AnularModal({ movimiento, onClose, onGuardado }) {
  const [motivo, setMotivo] = useState('');
  const [error, setError] = useState('');
  const [enviando, setEnviando] = useState(false);
  const confirmar = async () => {
    setError('');
    setEnviando(true);
    try {
      await api.post(`/api/movimientos/${movimiento.id}/anular`, { motivo: motivo || null });
      onGuardado();
    } catch (e) {
      setError(e.message);
    } finally {
      setEnviando(false);
    }
  };
  return (
    <Modal
      titulo="Anular movimiento"
      onClose={onClose}
      pie={
        <>
          <button className="btn" onClick={onClose}>Cancelar</button>
          <button className="btn peligro" onClick={confirmar} disabled={enviando}>Anular movimiento</button>
        </>
      }
    >
      <Mensaje>{error}</Mensaje>
      <p>
        Se registrará un movimiento de ajuste inverso para <strong>{movimiento.productoNombre}</strong> en {movimiento.sucursalNombre}{' '}
        ({movimiento.tipo === 'ENTRADA' ? 'salida' : 'entrada'} de {movimiento.cantidad}). El movimiento original se conserva en el historial.
      </p>
      <Campo etiqueta="Motivo de la anulación">
        <input value={motivo} onChange={(e) => setMotivo(e.target.value)} placeholder="Opcional" autoFocus />
      </Campo>
    </Modal>
  );
}
