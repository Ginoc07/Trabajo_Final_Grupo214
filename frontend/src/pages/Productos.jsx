import { useState } from 'react';
import { api } from '../services/api.js';
import { useAuth } from '../context/AuthContext.jsx';
import Modal from '../components/Modal.jsx';
import { Badge, Campo, Encabezado, Mensaje, Tabla, useCarga } from '../components/ui.jsx';
import { fmtMoneda } from '../utils/format.js';

const VACIO = { nombre: '', descripcion: '', categoriaId: '', unidadMedida: 'unidad', precio: '', perecedero: false, atributosVariables: {} };

export default function Productos() {
  const { esAdmin } = useAuth();
  const [q, setQ] = useState('');
  const [categoriaId, setCategoriaId] = useState('');
  const [inactivos, setInactivos] = useState(false);
  const { datos: categorias } = useCarga(() => api.get('/api/categorias'));
  const { datos, cargando, error, recargar } = useCarga(
    () => api.get('/api/productos', { q, categoriaId, incluirInactivos: inactivos }),
    [q, categoriaId, inactivos]
  );
  const [edit, setEdit] = useState(null);
  const [msg, setMsg] = useState({ tipo: 'error', texto: '' });

  const accion = async (fn, ok) => {
    try {
      await fn();
      setMsg({ tipo: 'exito', texto: ok });
      recargar();
    } catch (e) {
      setMsg({ tipo: 'error', texto: e.message });
    }
  };

  const columnas = [
    { titulo: 'Producto', render: (p) => <><strong>{p.nombre}</strong>{p.descripcion && <><br /><small style={{ color: 'var(--texto-suave)' }}>{p.descripcion}</small></>}</> },
    { titulo: 'Categoría', render: (p) => p.categoriaNombre || '—' },
    { titulo: 'Unidad', render: (p) => p.unidadMedida },
    { titulo: 'Precio', num: true, render: (p) => fmtMoneda(p.precio) },
    { titulo: 'Perecedero', render: (p) => (p.perecedero ? <Badge tipo="aviso">Sí</Badge> : <Badge>No</Badge>) },
    { titulo: 'Atributos', render: (p) => Object.entries(p.atributosVariables || {}).map(([k, v]) => `${k}: ${v}`).join(' · ') || '—' },
    { titulo: 'Estado', render: (p) => <Badge tipo={p.activo ? 'ok' : 'neutro'}>{p.activo ? 'Activo' : 'Inactivo'}</Badge> },
  ];
  if (esAdmin) {
    columnas.push({
      titulo: '', acciones: true,
      render: (p) => (
        <>
          <button className="btn chico" onClick={() => setEdit({ ...VACIO, ...p, precio: String(p.precio ?? '') })}>Editar</button>{' '}
          {p.activo ? (
            <button className="btn chico peligro" onClick={() => window.confirm(`¿Dar de baja "${p.nombre}"?`) && accion(() => api.del(`/api/productos/${p.id}`), 'Producto dado de baja')}>Dar de baja</button>
          ) : (
            <button className="btn chico" onClick={() => accion(() => api.post(`/api/productos/${p.id}/reactivar`), 'Producto reactivado')}>Reactivar</button>
          )}
        </>
      ),
    });
  }

  return (
    <>
      <Encabezado titulo="Productos" subtitulo="Catálogo de productos de la cadena">
        {esAdmin && <button className="btn primario" onClick={() => setEdit({ ...VACIO })}>+ Nuevo producto</button>}
      </Encabezado>
      <div className="filtros">
        <label>Buscar<input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Nombre del producto" /></label>
        <label>Categoría
          <select value={categoriaId} onChange={(e) => setCategoriaId(e.target.value)}>
            <option value="">Todas</option>
            {(categorias || []).map((c) => <option key={c.id} value={c.id}>{c.nombre}</option>)}
          </select>
        </label>
        {esAdmin && (
          <label className="check"><input type="checkbox" checked={inactivos} onChange={(e) => setInactivos(e.target.checked)} /> Incluir inactivos</label>
        )}
      </div>
      <Mensaje>{error}</Mensaje>
      <Mensaje tipo={msg.tipo} onClose={() => setMsg({ ...msg, texto: '' })}>{msg.texto}</Mensaje>
      <Tabla cargando={cargando} filas={datos || []} columnas={columnas} claseFila={(p) => (p.activo ? '' : 'inactivo')} />
      {edit && (
        <FormProducto
          inicial={edit}
          categorias={categorias || []}
          onClose={() => setEdit(null)}
          onGuardado={() => { setEdit(null); setMsg({ tipo: 'exito', texto: 'Producto guardado' }); recargar(); }}
        />
      )}
    </>
  );
}

function FormProducto({ inicial, categorias, onClose, onGuardado }) {
  const [f, setF] = useState(inicial);
  const [error, setError] = useState('');
  const [guardando, setGuardando] = useState(false);
  const categoria = categorias.find((c) => c.id === f.categoriaId);
  const esperados = categoria?.atributosEsperados || [];

  const guardar = async () => {
    setError('');
    setGuardando(true);
    // Solo se envían los atributos que pide la categoría seleccionada
    const atributos = {};
    esperados.forEach((a) => { atributos[a] = f.atributosVariables?.[a] ?? ''; });
    const body = {
      nombre: f.nombre,
      descripcion: f.descripcion || null,
      categoriaId: f.categoriaId,
      unidadMedida: f.unidadMedida,
      precio: Number(f.precio),
      perecedero: f.perecedero,
      atributosVariables: atributos,
    };
    try {
      if (f.id) await api.put(`/api/productos/${f.id}`, body);
      else await api.post('/api/productos', body);
      onGuardado();
    } catch (e) {
      setError(e.message);
    } finally {
      setGuardando(false);
    }
  };

  const valido = f.nombre.trim() && f.categoriaId && f.unidadMedida.trim() && f.precio !== '' && Number(f.precio) >= 0;
  return (
    <Modal
      titulo={f.id ? 'Editar producto' : 'Nuevo producto'}
      onClose={onClose}
      pie={
        <>
          <button className="btn" onClick={onClose}>Cancelar</button>
          <button className="btn primario" onClick={guardar} disabled={guardando || !valido}>Guardar</button>
        </>
      }
    >
      <Mensaje>{error}</Mensaje>
      <div className="form-grid">
        <Campo etiqueta="Nombre" completo><input value={f.nombre} onChange={(e) => setF({ ...f, nombre: e.target.value })} autoFocus /></Campo>
        <Campo etiqueta="Descripción" completo><input value={f.descripcion || ''} onChange={(e) => setF({ ...f, descripcion: e.target.value })} /></Campo>
        <Campo etiqueta="Categoría">
          <select value={f.categoriaId} onChange={(e) => setF({ ...f, categoriaId: e.target.value, atributosVariables: {} })}>
            <option value="">Seleccionar…</option>
            {categorias.map((c) => <option key={c.id} value={c.id}>{c.nombre}</option>)}
          </select>
        </Campo>
        <Campo etiqueta="Unidad de medida">
          <input list="unidades" value={f.unidadMedida} onChange={(e) => setF({ ...f, unidadMedida: e.target.value })} />
          <datalist id="unidades">{['unidad', 'kg', 'litro', 'pack', 'caja'].map((u) => <option key={u} value={u} />)}</datalist>
        </Campo>
        <Campo etiqueta="Precio (ARS)"><input type="number" min="0" step="0.01" value={f.precio} onChange={(e) => setF({ ...f, precio: e.target.value })} /></Campo>
        <Campo etiqueta="¿Perecedero?" ayuda="Exige fecha de vencimiento al ingresar mercadería">
          <select value={f.perecedero ? '1' : '0'} onChange={(e) => setF({ ...f, perecedero: e.target.value === '1' })}>
            <option value="0">No</option>
            <option value="1">Sí</option>
          </select>
        </Campo>
        {esperados.map((a) => (
          <Campo key={a} etiqueta={`Atributo: ${a}`}>
            <input
              value={f.atributosVariables?.[a] ?? ''}
              onChange={(e) => setF({ ...f, atributosVariables: { ...f.atributosVariables, [a]: e.target.value } })}
            />
          </Campo>
        ))}
      </div>
    </Modal>
  );
}
