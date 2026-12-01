import { useState } from 'react';
import { api } from '../services/api.js';
import { useAuth } from '../context/AuthContext.jsx';
import Modal from '../components/Modal.jsx';
import { MovimientoModal } from '../components/MovimientoModal.jsx';
import { Badge, Campo, Encabezado, Mensaje, Tabla, useCarga } from '../components/ui.jsx';
import { descargarCsv, fmtDia } from '../utils/format.js';

export default function Stock() {
  const { usuario, esAdmin } = useAuth();
  const [sucursalId, setSucursalId] = useState('');
  const [q, setQ] = useState('');
  const [soloBajo, setSoloBajo] = useState(false);
  const { datos: base } = useCarga(async () => {
    const [sucursales, productos] = await Promise.all([api.get('/api/sucursales'), api.get('/api/productos')]);
    return { sucursales, productos };
  });
  const { datos, cargando, error, recargar } = useCarga(
    () => api.get('/api/stock', { sucursalId, q, soloBajoMinimo: soloBajo }),
    [sucursalId, q, soloBajo]
  );
  const [minimo, setMinimo] = useState(null);
  const [mov, setMov] = useState(null);
  const [msg, setMsg] = useState({ tipo: 'exito', texto: '' });

  const filas = (datos || []).map((s, i) => ({ ...s, id: s.id || `${s.productoId}-${s.sucursalId}-${i}` }));

  const exportar = () =>
    descargarCsv('stock.csv', [
      { titulo: 'Producto', valor: (s) => s.productoNombre },
      { titulo: 'Categoría', valor: (s) => s.categoriaNombre },
      { titulo: 'Sucursal', valor: (s) => s.sucursalNombre },
      { titulo: 'Cantidad', valor: (s) => s.cantidadActual },
      { titulo: 'Stock mínimo', valor: (s) => s.stockMinimo },
      { titulo: 'Vencimiento', valor: (s) => s.fechaVencimiento || '' },
    ], filas);

  const columnas = [
    { titulo: 'Producto', render: (s) => <><strong>{s.productoNombre}</strong><br /><small style={{ color: 'var(--texto-suave)' }}>{s.categoriaNombre}</small></> },
    { titulo: 'Sucursal', render: (s) => s.sucursalNombre },
    { titulo: 'Cantidad', num: true, render: (s) => <strong>{s.cantidadActual}</strong> },
    { titulo: 'Unidad', render: (s) => s.unidadMedida },
    { titulo: 'Mínimo', num: true, render: (s) => (s.stockMinimo > 0 ? s.stockMinimo : '—') },
    { titulo: 'Estado', render: (s) => (s.bajoMinimo ? <Badge tipo="mal">Bajo mínimo</Badge> : s.cantidadActual === 0 ? <Badge tipo="neutro">Sin stock</Badge> : <Badge tipo="ok">OK</Badge>) },
    { titulo: 'Vencimiento', render: (s) => (s.perecedero ? fmtDia(s.fechaVencimiento) : '—') },
    {
      titulo: '', acciones: true,
      render: (s) => (
        <>
          <button className="btn chico" onClick={() => setMov({ productoId: s.productoId, sucursalId: s.sucursalId, tipo: 'ENTRADA' })}>+ Entrada</button>{' '}
          <button className="btn chico" onClick={() => setMov({ productoId: s.productoId, sucursalId: s.sucursalId, tipo: 'SALIDA' })}>− Salida</button>
          {esAdmin && <>{' '}<button className="btn chico" onClick={() => setMinimo(s)}>Mínimo</button></>}
        </>
      ),
    },
  ];

  return (
    <>
      <Encabezado
        titulo="Stock por sucursal"
        subtitulo={esAdmin ? 'Stock independiente por sucursal. El total consolidado está en Reportes.' : `Sucursal: ${usuario.sucursalNombre}`}
      >
        <button className="btn" onClick={exportar} disabled={!filas.length}>Exportar CSV</button>
        <button className="btn primario" onClick={() => setMov({})}>+ Registrar movimiento</button>
      </Encabezado>
      <div className="filtros">
        {esAdmin && (
          <label>Sucursal
            <select value={sucursalId} onChange={(e) => setSucursalId(e.target.value)}>
              <option value="">Todas (solo con registro de stock)</option>
              {(base?.sucursales || []).map((s) => <option key={s.id} value={s.id}>{s.nombre}</option>)}
            </select>
          </label>
        )}
        <label>Buscar<input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Nombre del producto" /></label>
        <label className="check"><input type="checkbox" checked={soloBajo} onChange={(e) => setSoloBajo(e.target.checked)} /> Solo bajo el mínimo</label>
      </div>
      <Mensaje>{error}</Mensaje>
      <Mensaje tipo={msg.tipo} onClose={() => setMsg({ ...msg, texto: '' })}>{msg.texto}</Mensaje>
      <Tabla cargando={cargando} filas={filas} columnas={columnas} claseFila={(s) => (s.bajoMinimo ? '' : '')} vacio="No hay stock para los filtros seleccionados" />

      {minimo && (
        <MinimoModal
          stock={minimo}
          onClose={() => setMinimo(null)}
          onGuardado={() => { setMinimo(null); setMsg({ tipo: 'exito', texto: 'Stock mínimo actualizado' }); recargar(); }}
        />
      )}
      {mov && base && (
        <MovimientoModal
          sucursales={base.sucursales}
          productos={base.productos}
          esAdmin={esAdmin}
          usuario={usuario}
          preset={mov}
          onClose={() => setMov(null)}
          onGuardado={() => { setMov(null); setMsg({ tipo: 'exito', texto: 'Movimiento registrado' }); recargar(); }}
        />
      )}
    </>
  );
}

function MinimoModal({ stock, onClose, onGuardado }) {
  const [valor, setValor] = useState(String(stock.stockMinimo ?? 0));
  const [error, setError] = useState('');
  const guardar = async () => {
    setError('');
    try {
      await api.put('/api/stock/minimo', { productoId: stock.productoId, sucursalId: stock.sucursalId, stockMinimo: Number(valor) });
      onGuardado();
    } catch (e) {
      setError(e.message);
    }
  };
  return (
    <Modal
      titulo="Configurar stock mínimo"
      onClose={onClose}
      pie={
        <>
          <button className="btn" onClick={onClose}>Cancelar</button>
          <button className="btn primario" onClick={guardar} disabled={valor === '' || Number(valor) < 0}>Guardar</button>
        </>
      }
    >
      <Mensaje>{error}</Mensaje>
      <p><strong>{stock.productoNombre}</strong> en {stock.sucursalNombre}. Stock actual: {stock.cantidadActual}.</p>
      <Campo etiqueta="Stock mínimo" ayuda="Al llegar a este valor (o por debajo) se genera una alerta. Con 0 no se generan alertas.">
        <input type="number" min="0" step="1" value={valor} onChange={(e) => setValor(e.target.value)} autoFocus />
      </Campo>
    </Modal>
  );
}
