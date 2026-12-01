import { useState } from 'react';
import { api } from '../services/api.js';
import Modal from '../components/Modal.jsx';
import { Campo, Encabezado, Mensaje, Tabla, useCarga } from '../components/ui.jsx';

export default function Categorias() {
  const { datos, cargando, error, recargar } = useCarga(() => api.get('/api/categorias'));
  const [edit, setEdit] = useState(null);
  const [msg, setMsg] = useState({ tipo: 'error', texto: '' });

  const eliminar = async (c) => {
    if (!window.confirm(`¿Eliminar la categoría "${c.nombre}"?`)) return;
    try {
      await api.del(`/api/categorias/${c.id}`);
      setMsg({ tipo: 'exito', texto: 'Categoría eliminada' });
      recargar();
    } catch (e) {
      setMsg({ tipo: 'error', texto: e.message });
    }
  };

  return (
    <>
      <Encabezado titulo="Categorías" subtitulo="Definen los atributos variables que debe tener cada producto">
        <button className="btn primario" onClick={() => setEdit({ nombre: '', atributos: '' })}>+ Nueva categoría</button>
      </Encabezado>
      <Mensaje>{error}</Mensaje>
      <Mensaje tipo={msg.tipo} onClose={() => setMsg({ ...msg, texto: '' })}>{msg.texto}</Mensaje>
      <Tabla
        cargando={cargando}
        filas={datos || []}
        columnas={[
          { titulo: 'Nombre', render: (c) => <strong>{c.nombre}</strong> },
          { titulo: 'Atributos esperados', render: (c) => (c.atributosEsperados?.length ? c.atributosEsperados.join(', ') : '—') },
          {
            titulo: '', acciones: true,
            render: (c) => (
              <>
                <button className="btn chico" onClick={() => setEdit({ id: c.id, nombre: c.nombre, atributos: (c.atributosEsperados || []).join(', ') })}>Editar</button>{' '}
                <button className="btn chico peligro" onClick={() => eliminar(c)}>Eliminar</button>
              </>
            ),
          },
        ]}
      />
      {edit && <FormCategoria inicial={edit} onClose={() => setEdit(null)} onGuardado={() => { setEdit(null); setMsg({ tipo: 'exito', texto: 'Categoría guardada' }); recargar(); }} />}
    </>
  );
}

function FormCategoria({ inicial, onClose, onGuardado }) {
  const [f, setF] = useState(inicial);
  const [error, setError] = useState('');
  const [guardando, setGuardando] = useState(false);

  const guardar = async () => {
    setError('');
    setGuardando(true);
    const body = {
      nombre: f.nombre,
      atributosEsperados: f.atributos.split(',').map((a) => a.trim()).filter(Boolean),
    };
    try {
      if (f.id) await api.put(`/api/categorias/${f.id}`, body);
      else await api.post('/api/categorias', body);
      onGuardado();
    } catch (e) {
      setError(e.message);
    } finally {
      setGuardando(false);
    }
  };

  return (
    <Modal
      titulo={f.id ? 'Editar categoría' : 'Nueva categoría'}
      onClose={onClose}
      pie={
        <>
          <button className="btn" onClick={onClose}>Cancelar</button>
          <button className="btn primario" onClick={guardar} disabled={guardando || !f.nombre.trim()}>Guardar</button>
        </>
      }
    >
      <Mensaje>{error}</Mensaje>
      <div className="form-grid">
        <Campo etiqueta="Nombre" completo>
          <input value={f.nombre} onChange={(e) => setF({ ...f, nombre: e.target.value })} autoFocus />
        </Campo>
        <Campo etiqueta="Atributos esperados" completo ayuda="Separados por coma. Ej: marca, lote, garantiaMeses. Cada producto de la categoría deberá completarlos.">
          <input value={f.atributos} onChange={(e) => setF({ ...f, atributos: e.target.value })} placeholder="marca, lote" />
        </Campo>
      </div>
    </Modal>
  );
}
