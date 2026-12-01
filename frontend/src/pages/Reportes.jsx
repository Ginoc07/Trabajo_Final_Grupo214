import { useState } from 'react';
import { api } from '../services/api.js';
import { useAuth } from '../context/AuthContext.jsx';
import { Badge, Encabezado, Mensaje, Tabla, useCarga } from '../components/ui.jsx';
import { descargarCsv, fmtDia, labelSubtipo } from '../utils/format.js';

export default function Reportes() {
  const { esAdmin } = useAuth();
  const [tab, setTab] = useState(esAdmin ? 'consolidado' : 'movimientos');
  return (
    <>
      <Encabezado titulo="Reportes" subtitulo="Información consolidada para la toma de decisiones" />
      <div className="tabs">
        {esAdmin && <button className={tab === 'consolidado' ? 'activo' : ''} onClick={() => setTab('consolidado')}>Stock consolidado</button>}
        <button className={tab === 'movimientos' ? 'activo' : ''} onClick={() => setTab('movimientos')}>Movimientos</button>
        <button className={tab === 'vencimientos' ? 'activo' : ''} onClick={() => setTab('vencimientos')}>Vencimientos</button>
      </div>
      {tab === 'consolidado' && esAdmin && <Consolidado />}
      {tab === 'movimientos' && <ResumenMovimientos />}
      {tab === 'vencimientos' && <Vencimientos />}
    </>
  );
}

function Consolidado() {
  const { datos, cargando, error } = useCarga(() => api.get('/api/reportes/stock-consolidado'));
  const sucursales = [];
  (datos || []).forEach((p) => p.sucursales.forEach((s) => {
    if (!sucursales.find((x) => x.id === s.sucursalId)) sucursales.push({ id: s.sucursalId, nombre: s.sucursalNombre });
  }));
  sucursales.sort((a, b) => (a.nombre || '').localeCompare(b.nombre || ''));
  const filas = (datos || []).map((p) => ({ ...p, id: p.productoId }));
  const celda = (p, sid) => p.sucursales.find((s) => s.sucursalId === sid);

  const columnas = [
    { titulo: 'Producto', render: (p) => <><strong>{p.productoNombre}</strong><br /><small style={{ color: 'var(--texto-suave)' }}>{p.categoriaNombre}</small></> },
    ...sucursales.map((s) => ({
      titulo: s.nombre, num: true,
      render: (p) => {
        const c = celda(p, s.id);
        if (!c) return '—';
        return c.bajoMinimo ? <Badge tipo="mal">{c.cantidadActual}</Badge> : c.cantidadActual;
      },
    })),
    { titulo: 'Total cadena', num: true, render: (p) => <strong>{p.totalCantidad} {p.unidadMedida}</strong> },
  ];

  const exportar = () =>
    descargarCsv('stock-consolidado.csv', [
      { titulo: 'Producto', valor: (p) => p.productoNombre },
      { titulo: 'Categoría', valor: (p) => p.categoriaNombre },
      ...sucursales.map((s) => ({ titulo: s.nombre, valor: (p) => celda(p, s.id)?.cantidadActual ?? '' })),
      { titulo: 'Total', valor: (p) => p.totalCantidad },
    ], filas);

  return (
    <>
      <div className="acciones" style={{ marginBottom: 12 }}>
        <button className="btn" onClick={exportar} disabled={!filas.length}>Exportar CSV</button>
        <small style={{ color: 'var(--texto-suave)' }}>El total es una vista calculada; el stock se gestiona por sucursal. En rojo: bajo el mínimo.</small>
      </div>
      <Mensaje>{error}</Mensaje>
      <Tabla cargando={cargando} filas={filas} columnas={columnas} />
    </>
  );
}

function ResumenMovimientos() {
  const { esAdmin } = useAuth();
  const [f, setF] = useState({ desde: '', hasta: '', sucursalId: '' });
  const { datos: sucursales } = useCarga(() => api.get('/api/sucursales'));
  const { datos, cargando, error } = useCarga(() => api.get('/api/reportes/movimientos', f), [f]);
  const set = (k) => (e) => setF({ ...f, [k]: e.target.value });

  return (
    <>
      <div className="filtros">
        <label>Desde<input type="date" value={f.desde} onChange={set('desde')} /></label>
        <label>Hasta<input type="date" value={f.hasta} onChange={set('hasta')} /></label>
        {esAdmin && (
          <label>Sucursal
            <select value={f.sucursalId} onChange={set('sucursalId')}>
              <option value="">Todas</option>
              {(sucursales || []).map((s) => <option key={s.id} value={s.id}>{s.nombre}</option>)}
            </select>
          </label>
        )}
      </div>
      <Mensaje>{error}</Mensaje>
      {datos && (
        <>
          <p style={{ color: 'var(--texto-suave)' }}>
            Período: {fmtDia(datos.desde)} al {fmtDia(datos.hasta)} (por defecto, últimos 30 días). Los movimientos anulados y sus ajustes no se cuentan.
          </p>
          <div className="grid-kpi">
            <div className="kpi"><div className="valor">{datos.cantidadMovimientos}</div><div className="etiqueta">Movimientos</div></div>
            <div className="kpi"><div className="valor">{datos.unidadesEntrada}</div><div className="etiqueta">Unidades ingresadas</div></div>
            <div className="kpi"><div className="valor">{datos.unidadesSalida}</div><div className="etiqueta">Unidades egresadas</div></div>
          </div>
          <h2>Por motivo</h2>
          <Tabla
            cargando={cargando}
            filas={datos.porSubtipo.map((s, i) => ({ ...s, id: i }))}
            vacio="Sin movimientos en el período"
            columnas={[
              { titulo: 'Tipo', render: (s) => <Badge tipo={s.tipo === 'ENTRADA' ? 'ok' : 'aviso'}>{s.tipo === 'ENTRADA' ? 'Entrada' : 'Salida'}</Badge> },
              { titulo: 'Motivo', render: (s) => labelSubtipo(s.subtipo) },
              { titulo: 'Movimientos', num: true, render: (s) => s.movimientos },
              { titulo: 'Unidades', num: true, render: (s) => s.unidades },
            ]}
          />
          <h2>Por sucursal</h2>
          <Tabla
            cargando={cargando}
            filas={datos.porSucursal.map((s) => ({ ...s, id: s.sucursalId }))}
            vacio="Sin movimientos en el período"
            columnas={[
              { titulo: 'Sucursal', render: (s) => <strong>{s.sucursalNombre}</strong> },
              { titulo: 'Unidades ingresadas', num: true, render: (s) => s.entradas },
              { titulo: 'Unidades egresadas', num: true, render: (s) => s.salidas },
              { titulo: 'Movimientos', num: true, render: (s) => s.movimientos },
            ]}
          />
        </>
      )}
    </>
  );
}

function Vencimientos() {
  const [dias, setDias] = useState('30');
  const { datos, cargando, error } = useCarga(() => api.get('/api/reportes/vencimientos', { dias }), [dias]);
  const filas = (datos || []).map((v, i) => ({ ...v, id: `${v.productoId}-${v.sucursalId}-${i}` }));

  const exportar = () =>
    descargarCsv('vencimientos.csv', [
      { titulo: 'Producto', valor: (v) => v.productoNombre },
      { titulo: 'Sucursal', valor: (v) => v.sucursalNombre },
      { titulo: 'Unidades', valor: (v) => v.cantidadActual },
      { titulo: 'Vencimiento', valor: (v) => fmtDia(v.fechaVencimiento) },
      { titulo: 'Días restantes', valor: (v) => v.diasRestantes },
    ], filas);

  return (
    <>
      <div className="filtros">
        <label>Vencen dentro de (días)
          <input type="number" min="0" value={dias} onChange={(e) => setDias(e.target.value)} style={{ width: 120 }} />
        </label>
        <button className="btn" onClick={exportar} disabled={!filas.length}>Exportar CSV</button>
      </div>
      <Mensaje>{error}</Mensaje>
      <Tabla
        cargando={cargando}
        filas={filas}
        vacio="No hay productos próximos a vencer en ese plazo"
        columnas={[
          { titulo: 'Producto', render: (v) => <strong>{v.productoNombre}</strong> },
          { titulo: 'Sucursal', render: (v) => v.sucursalNombre },
          { titulo: 'Unidades', num: true, render: (v) => v.cantidadActual },
          { titulo: 'Vencimiento', render: (v) => fmtDia(v.fechaVencimiento) },
          {
            titulo: 'Estado',
            render: (v) => (v.vencido ? <Badge tipo="mal">Vencido hace {-v.diasRestantes} d</Badge> : v.diasRestantes <= 7 ? <Badge tipo="aviso">Vence en {v.diasRestantes} d</Badge> : <Badge tipo="info">Vence en {v.diasRestantes} d</Badge>),
          },
        ]}
      />
    </>
  );
}
