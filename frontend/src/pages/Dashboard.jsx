import { Link } from 'react-router-dom';
import { api } from '../services/api.js';
import { useAuth } from '../context/AuthContext.jsx';
import { Badge, Encabezado, Mensaje, useCarga } from '../components/ui.jsx';
import { fmtFechaHora, labelTipoAlerta } from '../utils/format.js';

function Kpi({ valor, etiqueta, clase, to }) {
  const contenido = (
    <div className={`kpi ${clase || ''}`}>
      <div className="valor">{valor ?? '—'}</div>
      <div className="etiqueta">{etiqueta}</div>
    </div>
  );
  return to ? <Link to={to} style={{ textDecoration: 'none', color: 'inherit' }}>{contenido}</Link> : contenido;
}

export default function Dashboard() {
  const { usuario, esAdmin } = useAuth();
  const { datos, error } = useCarga(async () => {
    const [resumen, alertas] = await Promise.all([
      api.get('/api/dashboard'),
      api.get('/api/alertas', { resuelta: false }),
    ]);
    return { resumen, alertas };
  });
  const r = datos?.resumen;

  return (
    <>
      <Encabezado
        titulo={`Hola, ${usuario.nombre.split(' ')[0]}`}
        subtitulo={esAdmin ? 'Visión consolidada de toda la cadena' : `Sucursal: ${usuario.sucursalNombre || '—'}`}
      />
      <Mensaje>{error}</Mensaje>
      <div className="grid-kpi">
        <Kpi valor={r?.totalProductos} etiqueta="Productos activos" to="/productos" />
        <Kpi valor={r?.totalSucursales} etiqueta={esAdmin ? 'Sucursales activas' : 'Tu sucursal'} to={esAdmin ? '/sucursales' : undefined} />
        <Kpi valor={r?.alertasActivas} etiqueta="Alertas activas" clase={r?.alertasActivas > 0 ? 'alerta' : ''} to="/alertas" />
        <Kpi valor={r?.productosBajoMinimo} etiqueta="Productos bajo el mínimo" clase={r?.productosBajoMinimo > 0 ? 'alerta' : ''} to="/stock" />
        <Kpi valor={r?.proximosAVencer} etiqueta="Próximos a vencer" clase={r?.proximosAVencer > 0 ? 'aviso' : ''} to="/reportes" />
        <Kpi valor={r?.movimientosUltimos7Dias} etiqueta="Movimientos (7 días)" to="/movimientos" />
        {esAdmin && (
          <Kpi valor={r?.ordenesPendientesAprobacion} etiqueta="Órdenes por aprobar" clase={r?.ordenesPendientesAprobacion > 0 ? 'aviso' : ''} to="/ordenes-compra" />
        )}
      </div>

      <div className="card">
        <h2>Alertas activas recientes</h2>
        {datos?.alertas?.length === 0 && <p className="vacio">No hay alertas activas. ¡Todo en orden!</p>}
        <ul className="lista-alertas">
          {(datos?.alertas || []).slice(0, 6).map((a) => (
            <li key={a.id}>
              <Badge tipo={a.tipo === 'STOCK_MINIMO' ? 'mal' : a.tipo === 'VENCIMIENTO_PROXIMO' ? 'aviso' : 'info'}>
                {labelTipoAlerta(a.tipo)}
              </Badge>
              <div className="texto">
                {a.mensaje}
                <br />
                <small>{fmtFechaHora(a.fechaGeneracion)}</small>
              </div>
            </li>
          ))}
        </ul>
        {datos?.alertas?.length > 6 && <Link to="/alertas">Ver todas las alertas →</Link>}
      </div>
    </>
  );
}
