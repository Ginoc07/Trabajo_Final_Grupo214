import { useState } from 'react';
import { api } from '../services/api.js';
import Modal from '../components/Modal.jsx';
import { Badge, Campo, Encabezado, Mensaje, Tabla, useCarga } from '../components/ui.jsx';

const VACIO = { nombre: '', cuit: '', contacto: '', email: '', telefono: '', activo: true };

export default function Proveedores() {
  const { datos, cargando, error, recargar } = useCarga(() => api.get('/api/proveedores', { incluirInactivos: true }));
  const [edit, setEdit] = useState(null);
  const [msg, setMsg] = useState({ tipo: 'error', texto: '' });

  const baja = async (p) => {
    if (!window.confirm(`¿Dar de baja a "${p.nombre}"?`)) return;
    try {
      await api.del(`/api/proveedores/${p.id}`);
      setMsg({ tipo: 'exito', texto: 'Proveedor dado de baja' });
      recargar();
    } catch (e) {
      setMsg({ tipo: 'error', texto: e.message });
    }
  };

  return (
    <>
      <Encabezado titulo="Proveedores" subtitulo="Datos de contacto de los proveedores de la cadena">
        <button className="btn primario" onClick={() => setEdit({ ...VACIO })}>+ Nuevo proveedor</button>
      </Encabezado>
      <Mensaje>{error}</Mensaje>
      <Mensaje tipo={msg.tipo} onClose={() => setMsg({ ...msg, texto: '' })}>{msg.texto}</Mensaje>
      <Tabla
        cargando={cargando}
        filas={datos || []}
        claseFila={(p) => (p.activo ? '' : 'inactivo')}
        columnas={[
          { titulo: 'Nombre', render: (p) => <strong>{p.nombre}</strong> },
          { titulo: 'CUIT', render: (p) => p.cuit },
          { titulo: 'Contacto', render: (p) => p.contacto || '—' },
          { titulo: 'Email', render: (p) => p.email || '—' },
          { titulo: 'Teléfono', render: (p) => p.telefono || '—' },
          { titulo: 'Estado', render: (p) => <Badge tipo={p.activo ? 'ok' : 'neutro'}>{p.activo ? 'Activo' : 'Inactivo'}</Badge> },
          {
            titulo: '', acciones: true,
            render: (p) => (
              <>
                <button className="btn chico" onClick={() => setEdit({ ...VACIO, ...p })}>Editar</button>{' '}
                {p.activo && <button className="btn chico peligro" onClick={() => baja(p)}>Dar de baja</button>}
              </>
            ),
          },
        ]}
      />
      {edit && <FormProveedor inicial={edit} onClose={() => setEdit(null)} onGuardado={() => { setEdit(null); setMsg({ tipo: 'exito', texto: 'Proveedor guardado' }); recargar(); }} />}
    </>
  );
}

function FormProveedor({ inicial, onClose, onGuardado }) {
  const [f, setF] = useState(inicial);
  const [error, setError] = useState('');
  const [guardando, setGuardando] = useState(false);

  const guardar = async () => {
    setError('');
    setGuardando(true);
    const body = { nombre: f.nombre, cuit: f.cuit, contacto: f.contacto, email: f.email || null, telefono: f.telefono, activo: f.activo };
    try {
      if (f.id) await api.put(`/api/proveedores/${f.id}`, body);
      else await api.post('/api/proveedores', body);
      onGuardado();
    } catch (e) {
      setError(e.message);
    } finally {
      setGuardando(false);
    }
  };

  const set = (k) => (e) => setF({ ...f, [k]: e.target.value });
  return (
    <Modal
      titulo={f.id ? 'Editar proveedor' : 'Nuevo proveedor'}
      onClose={onClose}
      pie={
        <>
          <button className="btn" onClick={onClose}>Cancelar</button>
          <button className="btn primario" onClick={guardar} disabled={guardando || !f.nombre.trim() || !f.cuit.trim()}>Guardar</button>
        </>
      }
    >
      <Mensaje>{error}</Mensaje>
      <div className="form-grid">
        <Campo etiqueta="Razón social"><input value={f.nombre} onChange={set('nombre')} autoFocus /></Campo>
        <Campo etiqueta="CUIT"><input value={f.cuit} onChange={set('cuit')} placeholder="30-12345678-9" /></Campo>
        <Campo etiqueta="Persona de contacto"><input value={f.contacto || ''} onChange={set('contacto')} /></Campo>
        <Campo etiqueta="Teléfono"><input value={f.telefono || ''} onChange={set('telefono')} /></Campo>
        <Campo etiqueta="Email" completo><input type="email" value={f.email || ''} onChange={set('email')} /></Campo>
      </div>
    </Modal>
  );
}
