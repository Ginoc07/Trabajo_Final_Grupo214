import { useState } from 'react';
import { NavLink, Outlet, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext.jsx';
import { labelRol } from '../utils/format.js';

const MENU = [
  { to: '/', texto: 'Panel', icono: '🏠', fin: true },
  { to: '/stock', texto: 'Stock', icono: '📦' },
  { to: '/movimientos', texto: 'Movimientos', icono: '🔄' },
  { to: '/alertas', texto: 'Alertas', icono: '🔔' },
  { to: '/productos', texto: 'Productos', icono: '🏷️' },
  { to: '/categorias', texto: 'Categorías', icono: '🗂️', admin: true },
  { to: '/sucursales', texto: 'Sucursales', icono: '🏬', admin: true },
  { to: '/proveedores', texto: 'Proveedores', icono: '🚚', admin: true },
  { to: '/ordenes-compra', texto: 'Órdenes de compra', icono: '🧾' },
  { to: '/reportes', texto: 'Reportes', icono: '📊' },
  { to: '/usuarios', texto: 'Usuarios', icono: '👥', admin: true },
];

export default function Layout() {
  const { usuario, esAdmin, logout } = useAuth();
  const [abierto, setAbierto] = useState(false);
  const location = useLocation();

  // Cierra el menú móvil al cambiar de ruta
  const [rutaPrevia, setRutaPrevia] = useState(location.pathname);
  if (rutaPrevia !== location.pathname) {
    setRutaPrevia(location.pathname);
    if (abierto) setAbierto(false);
  }

  return (
    <div className="app">
      <div className={`overlay-nav ${abierto ? 'visible' : ''}`} onClick={() => setAbierto(false)} />
      <aside className={`sidebar ${abierto ? 'abierto' : ''}`}>
        <div className="marca">
          <span className="logo">📦</span> Inventario G214
        </div>
        <nav>
          {MENU.filter((m) => !m.admin || esAdmin).map((m) => (
            <NavLink key={m.to} to={m.to} end={m.fin} className={({ isActive }) => (isActive ? 'active' : '')}>
              <span>{m.icono}</span> {m.texto}
            </NavLink>
          ))}
        </nav>
        <div className="usuario">
          <strong>{usuario.nombre}</strong>
          <small>
            {labelRol(usuario.rol)}
            {usuario.sucursalNombre ? ` · ${usuario.sucursalNombre}` : ''}
          </small>
          <button className="btn chico" onClick={logout}>Cerrar sesión</button>
        </div>
      </aside>
      <div className="main">
        <div className="topbar">
          <button className="btn chico" onClick={() => setAbierto(true)} aria-label="Abrir menú">☰ Menú</button>
          <strong>Inventario G214</strong>
        </div>
        <main className="contenido">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
