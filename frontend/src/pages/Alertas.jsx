import { useState } from 'react';
import { api } from '../services/api.js';
import { useAuth } from '../context/AuthContext.jsx';
import { Badge, Encabezado, Mensaje, Tabla, useCarga } from '../components/ui.jsx';
import { fmtFechaHora, labelTipoAlerta } from '../utils/format.js';

export default function Alertas() {
  const { esAdmin } = useAuth();
  const [estado, setEstado] = useState('false'); // 'false' activas | 'true' resueltas | '' todas
  const [tipo, setTipo] = useState('');
  const { datos, cargando, error, recargar } = useCarga(
    () => api.get('/api/alertas', { resuelta: estado, tipo }),
    [estado, tipo]
  );
  const [msg, setMsg] = useState({ tipo: 'exito', texto: '' });
  const [verificando, setVerificando] = useState(false);

  const resolver = async (a) => {
    try {
      await api.patch(`/api/alertas/${a.id}/resolver`);
      recargar();
    } catch (e) {
      setMsg({ tipo: 'error', texto: e.message });
    }
  };

  const verificar = async () => {
    setVerificando(true);
    try {
      const r = await api.post('/api/alertas/verificar');
      setMsg({ tipo: 'exito', texto: `Verificación completa: ${r.alertasVencimientoGeneradas} alerta(s) de vencimiento nueva(s), ${r.emailsEnviados} email(s) enviado(s).` });
      recargar();
    } catch (e) {
      setMsg({ tipo: 'error', texto: e.message });
    } finally {
      setVerificando(false);
    }
  };

  const colorTipo = (t) => (t === 'STOCK_MINIMO' ? 'mal' : t === 'VENCIMIENTO_PROXIMO' ? 'aviso' : 'info');

  return (
    <>
      <Encabezado titulo="Alertas" subtitulo="Stock mínimo, vencimientos próximos y aprobaciones de monto">
        {esAdmin && <button className="btn" onClick={verificar} disabled={verificando}>{verificando ? 'Verificando…' : 'Verificar vencimientos y reenviar emails'}</button>}
      </Encabezado>
      <div className="filtros">
        <label>Estado
          <select value={estado} onChange={(e) => setEstado(e.target.value)}>
            <option value="false">Activas</option>
            <option value="true">Resueltas</option>
            <option value="">Todas</option>
          </select>
        </label>
        <label>Tipo
          <select value={tipo} onChange={(e) => setTipo(e.target.value)}>
            <option value="">Todos</option>
            <option value="STOCK_MINIMO">Stock mínimo</option>
            <option value="VENCIMIENTO_PROXIMO">Vencimiento próximo</option>
            {esAdmin && <option value="APROBACION_MONTO">Aprobación de monto</option>}
          </select>
        </label>
      </div>
      <Mensaje>{error}</Mensaje>
      <Mensaje tipo={msg.tipo} onClose={() => setMsg({ ...msg, texto: '' })}>{msg.texto}</Mensaje>
      <Tabla
        cargando={cargando}
        filas={datos || []}
        vacio="No hay alertas para los filtros seleccionados"
        columnas={[
          { titulo: 'Tipo', render: (a) => <Badge tipo={colorTipo(a.tipo)}>{labelTipoAlerta(a.tipo)}</Badge> },
          { titulo: 'Detalle', render: (a) => a.mensaje },
          { titulo: 'Sucursal', render: (a) => a.sucursalNombre || '—' },
          { titulo: 'Generada', render: (a) => fmtFechaHora(a.fechaGeneracion) },
          { titulo: 'Email', render: (a) => (a.notificada ? <Badge tipo="ok">Enviado</Badge> : <Badge tipo="neutro">Pendiente</Badge>) },
          { titulo: 'Estado', render: (a) => (a.resuelta ? <Badge tipo="ok">Resuelta</Badge> : <Badge tipo="mal">Activa</Badge>) },
          { titulo: '', acciones: true, render: (a) => (!a.resuelta ? <button className="btn chico" onClick={() => resolver(a)}>Marcar resuelta</button> : null) },
        ]}
      />
    </>
  );
}
