import { Navigate, Route, Routes } from 'react-router-dom';
import { useAuth } from './context/AuthContext.jsx';
import Layout from './components/Layout.jsx';
import Login from './pages/Login.jsx';
import Dashboard from './pages/Dashboard.jsx';
import Productos from './pages/Productos.jsx';
import Categorias from './pages/Categorias.jsx';
import Sucursales from './pages/Sucursales.jsx';
import Stock from './pages/Stock.jsx';
import Movimientos from './pages/Movimientos.jsx';
import Alertas from './pages/Alertas.jsx';
import Proveedores from './pages/Proveedores.jsx';
import OrdenesCompra from './pages/OrdenesCompra.jsx';
import Reportes from './pages/Reportes.jsx';
import Usuarios from './pages/Usuarios.jsx';

function Protegida({ children, soloAdmin }) {
  const { usuario, cargando, esAdmin } = useAuth();
  if (cargando) return <div className="pantalla-carga">Cargando…</div>;
  if (!usuario) return <Navigate to="/login" replace />;
  if (soloAdmin && !esAdmin) return <Navigate to="/" replace />;
  return children;
}

export default function App() {
  const { usuario, cargando } = useAuth();
  return (
    <Routes>
      <Route
        path="/login"
        element={cargando ? <div className="pantalla-carga">Cargando…</div> : usuario ? <Navigate to="/" replace /> : <Login />}
      />
      <Route
        element={
          <Protegida>
            <Layout />
          </Protegida>
        }
      >
        <Route index element={<Dashboard />} />
        <Route path="productos" element={<Productos />} />
        <Route path="stock" element={<Stock />} />
        <Route path="movimientos" element={<Movimientos />} />
        <Route path="alertas" element={<Alertas />} />
        <Route path="ordenes-compra" element={<OrdenesCompra />} />
        <Route path="reportes" element={<Reportes />} />
        <Route path="categorias" element={<Protegida soloAdmin><Categorias /></Protegida>} />
        <Route path="sucursales" element={<Protegida soloAdmin><Sucursales /></Protegida>} />
        <Route path="proveedores" element={<Protegida soloAdmin><Proveedores /></Protegida>} />
        <Route path="usuarios" element={<Protegida soloAdmin><Usuarios /></Protegida>} />
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}
