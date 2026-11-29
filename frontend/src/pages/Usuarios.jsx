import { useState } from 'react';
import { api } from '../services/api.js';
import { useAuth } from '../context/AuthContext.jsx';
import Modal from '../components/Modal.jsx';
import { Badge, Campo, Encabezado, Mensaje, Tabla, useCarga } from '../components/ui.jsx';
import { fmtFechaHora, labelRol } from '../utils/format.js';

export default function Usuarios() {
  const { usuario: yo } = useAuth();
  const { datos, cargando, error, recargar } = useCarga(async () => {
    const [usuarios, sucursales] = await Promise.all([
      api.get('/api/usuarios'),
      api.get('/api/sucursales', { incluirInactivas: false }),
    ]);
    return { usuarios, sucursales };
  });
  const [edit, setEdit] = useState(null);
  const [msg, setMsg] = useState({ tipo: 'error', texto: '' });

  const desactivar = async (u) => {
    if (!window.confirm(`¿Dar de baja a ${u.nombre}?`)) return;
    try {
      await api.del(`/api/usuarios/${u.id}`);
      setMsg({ tipo: 'exito', texto: 'Usuario dado de baja' });
      recargar();
    } catch (e) {
      setMsg({ tipo: 'error', texto: e.message });
    }
  };

  return (
    <>
      <Encabezado titulo="Usuarios" subtitulo="Alta de usuarios, asignación de rol y de sucursal">
        <button className="btn primario" onClick={() => setEdit({ nombre: '', email: '', password: '', rol: 'ENCARGADO_SUCURSAL', sucursalId: '', activo: true })}>+ Nuevo usuario</button>
      </Encabezado>
      <Mensaje>{error}</Mensaje>
      <Mensaje tipo={msg.tipo} onClose={() => setMsg({ ...msg, texto: '' })}>{msg.texto}</Mensaje>
      <Tabla
        cargando={cargando}
        filas={datos?.usuarios || []}
        claseFila={(u) => (u.activo ? '' : 'inactivo')}
        columnas={[
          { titulo: 'Nombre', render: (u) => <strong>{u.nombre}</strong> },
          { titulo: 'Email', render: (u) => u.email },
          { titulo: 'Rol', render: (u) => labelRol(u.rol) },
          { titulo: 'Sucursal', render: (u) => u.sucursalNombre || '—' },
          { titulo: 'Último acceso', render: (u) => fmtFechaHora(u.ultimoAcceso) },
          { titulo: 'Estado', render: (u) => <Badge tipo={u.activo ? 'ok' : 'neutro'}>{u.activo ? 'Activo' : 'Inactivo'}</Badge> },
          {
            titulo: '', acciones: true,
            render: (u) => (
              <>
                <button className="btn chico" onClick={() => setEdit({ id: u.id, nombre: u.nombre, email: u.email, password: '', rol: u.rol, sucursalId: u.sucursalId || '', activo: u.activo })}>Editar</button>{' '}
                {u.activo && u.id !== yo.id && <button className="btn chico peligro" onClick={() => desactivar(u)}>Dar de baja</button>}
              </>
            ),
          },
        ]}
      />
      {edit && (
        <FormUsuario
          inicial={edit}
          sucursales={datos?.sucursales || []}
          onClose={() => setEdit(null)}
          onGuardado={() => { setEdit(null); setMsg({ tipo: 'exito', texto: 'Usuario guardado' }); recargar(); }}
        />
      )}
    </>
  );
}

function FormUsuario({ inicial, sucursales, onClose, onGuardado }) {
  const [f, setF] = useState(inicial);
  const [error, setError] = useState('');
  const [guardando, setGuardando] = useState(false);
  const nuevo = !f.id;

  const guardar = async () => {
    setError('');
    setGuardando(true);
    const body = {
      nombre: f.nombre,
      email: f.email,
      password: f.password || null,
      rol: f.rol,
      sucursalId: f.rol === 'ENCARGADO_SUCURSAL' ? f.sucursalId || null : null,
      activo: f.activo,
    };
    try {
      if (nuevo) await api.post('/api/usuarios', body);
      else await api.put(`/api/usuarios/${f.id}`, body);
      onGuardado();
    } catch (e) {
      setError(e.message);
    } finally {
      setGuardando(false);
    }
  };

  return (
    <Modal
      titulo={nuevo ? 'Nuevo usuario' : 'Editar usuario'}
      onClose={onClose}
      pie={
        <>
          <button className="btn" onClick={onClose}>Cancelar</button>
          <button className="btn primario" onClick={guardar} disabled={guardando || !f.nombre.trim() || !f.email.trim() || (nuevo && f.password.length < 8)}>Guardar</button>
        </>
      }
    >
      <Mensaje>{error}</Mensaje>
      <div className="form-grid">
        <Campo etiqueta="Nombre completo"><input value={f.nombre} onChange={(e) => setF({ ...f, nombre: e.target.value })} autoFocus /></Campo>
        <Campo etiqueta="Email"><input type="email" value={f.email} onChange={(e) => setF({ ...f, email: e.target.value })} /></Campo>
        <Campo etiqueta={nuevo ? 'Contraseña' : 'Nueva contraseña'} ayuda={nuevo ? 'Mínimo 8 caracteres' : 'Dejar vacío para no cambiarla'}>
          <input type="password" value={f.password} onChange={(e) => setF({ ...f, password: e.target.value })} autoComplete="new-password" />
        </Campo>
        <Campo etiqueta="Rol">
          <select value={f.rol} onChange={(e) => setF({ ...f, rol: e.target.value })}>
            <option value="ENCARGADO_SUCURSAL">Encargado de sucursal</option>
            <option value="ADMIN_CENTRAL">Administrador central</option>
          </select>
        </Campo>
        {f.rol === 'ENCARGADO_SUCURSAL' && (
          <Campo etiqueta="Sucursal asignada">
            <select value={f.sucursalId} onChange={(e) => setF({ ...f, sucursalId: e.target.value })}>
              <option value="">Seleccionar…</option>
              {sucursales.map((s) => <option key={s.id} value={s.id}>{s.nombre}</option>)}
            </select>
          </Campo>
        )}
        {!nuevo && (
          <Campo etiqueta="Estado">
            <select value={f.activo ? '1' : '0'} onChange={(e) => setF({ ...f, activo: e.target.value === '1' })}>
              <option value="1">Activo</option>
              <option value="0">Inactivo</option>
            </select>
          </Campo>
        )}
      </div>
    </Modal>
  );
}
