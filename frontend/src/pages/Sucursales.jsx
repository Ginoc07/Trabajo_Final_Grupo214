import { useState } from 'react';
import { api } from '../services/api.js';
import Modal from '../components/Modal.jsx';
import { Badge, Campo, Encabezado, Mensaje, Tabla, useCarga } from '../components/ui.jsx';

export default function Sucursales() {
  const { datos, cargando, error, recargar } = useCarga(async () => {
    const [sucursales, usuarios] = await Promise.all([
      api.get('/api/sucursales', { incluirInactivas: true }),
      api.get('/api/usuarios'),
    ]);
    return { sucursales, usuarios };
  });
  const [edit, setEdit] = useState(null);
  const [msg, setMsg] = useState({ tipo: 'error', texto: '' });

  const accion = async (promesa, ok) => {
    try {
      await promesa();
      setMsg({ tipo: 'exito', texto: ok });
      recargar();
    } catch (e) {
      setMsg({ tipo: 'error', texto: e.message });
    }
  };

  return (
    <>
      <Encabezado titulo="Sucursales" subtitulo="Alta, baja y modificación de sucursales de la cadena">
        <button className="btn primario" onClick={() => setEdit({ nombre: '', direccion: '', responsableId: '' })}>+ Nueva sucursal</button>
      </Encabezado>
      <Mensaje>{error}</Mensaje>
      <Mensaje tipo={msg.tipo} onClose={() => setMsg({ ...msg, texto: '' })}>{msg.texto}</Mensaje>
      <Tabla
        cargando={cargando}
        filas={datos?.sucursales || []}
        claseFila={(s) => (s.activa ? '' : 'inactivo')}
        columnas={[
          { titulo: 'Nombre', render: (s) => <strong>{s.nombre}</strong> },
          { titulo: 'Dirección', render: (s) => s.direccion },
          { titulo: 'Responsable', render: (s) => s.responsableNombre || '—' },
          { titulo: 'Estado', render: (s) => <Badge tipo={s.activa ? 'ok' : 'neutro'}>{s.activa ? 'Activa' : 'Inactiva'}</Badge> },
          {
            titulo: '', acciones: true,
            render: (s) => (
              <>
                <button className="btn chico" onClick={() => setEdit({ id: s.id, nombre: s.nombre, direccion: s.direccion, responsableId: s.responsableId || '' })}>Editar</button>{' '}
                {s.activa ? (
                  <button className="btn chico peligro" onClick={() => window.confirm(`¿Dar de baja "${s.nombre}"?`) && accion(() => api.del(`/api/sucursales/${s.id}`), 'Sucursal dada de baja')}>Dar de baja</button>
                ) : (
                  <button className="btn chico" onClick={() => accion(() => api.post(`/api/sucursales/${s.id}/reactivar`), 'Sucursal reactivada')}>Reactivar</button>
                )}
              </>
            ),
          },
        ]}
      />
      {edit && (
        <FormSucursal
          inicial={edit}
          usuarios={(datos?.usuarios || []).filter((u) => u.activo)}
          onClose={() => setEdit(null)}
          onGuardado={() => { setEdit(null); setMsg({ tipo: 'exito', texto: 'Sucursal guardada' }); recargar(); }}
        />
      )}
    </>
  );
}

function FormSucursal({ inicial, usuarios, onClose, onGuardado }) {
  const [f, setF] = useState(inicial);
  const [error, setError] = useState('');
  const [guardando, setGuardando] = useState(false);

  const guardar = async () => {
    setError('');
    setGuardando(true);
    const body = { nombre: f.nombre, direccion: f.direccion, responsableId: f.responsableId || null };
    try {
      if (f.id) await api.put(`/api/sucursales/${f.id}`, body);
      else await api.post('/api/sucursales', body);
      onGuardado();
    } catch (e) {
      setError(e.message);
    } finally {
      setGuardando(false);
    }
  };

  return (
    <Modal
      titulo={f.id ? 'Editar sucursal' : 'Nueva sucursal'}
      onClose={onClose}
      pie={
        <>
          <button className="btn" onClick={onClose}>Cancelar</button>
          <button className="btn primario" onClick={guardar} disabled={guardando || !f.nombre.trim() || !f.direccion.trim()}>Guardar</button>
        </>
      }
    >
      <Mensaje>{error}</Mensaje>
      <div className="form-grid">
        <Campo etiqueta="Nombre"><input value={f.nombre} onChange={(e) => setF({ ...f, nombre: e.target.value })} autoFocus /></Campo>
        <Campo etiqueta="Dirección"><input value={f.direccion} onChange={(e) => setF({ ...f, direccion: e.target.value })} /></Campo>
        <Campo etiqueta="Responsable" completo>
          <select value={f.responsableId} onChange={(e) => setF({ ...f, responsableId: e.target.value })}>
            <option value="">Sin responsable</option>
            {usuarios.map((u) => <option key={u.id} value={u.id}>{u.nombre} ({u.email})</option>)}
          </select>
        </Campo>
      </div>
    </Modal>
  );
}
