import { useCallback, useEffect, useState } from 'react';

export function Mensaje({ tipo = 'error', children, onClose }) {
  if (!children) return null;
  return (
    <div className={`mensaje ${tipo}`} role={tipo === 'error' ? 'alert' : 'status'}>
      {children}
      {onClose && (
        <button className="cerrar" style={{ float: 'right', fontSize: '1.1rem' }} onClick={onClose} aria-label="Cerrar mensaje">×</button>
      )}
    </div>
  );
}

export function Campo({ etiqueta, children, completo, ayuda }) {
  return (
    <div className={`campo ${completo ? 'completo' : ''}`}>
      <label>{etiqueta}</label>
      {children}
      {ayuda && <small>{ayuda}</small>}
    </div>
  );
}

export function Badge({ tipo = 'neutro', children }) {
  return <span className={`badge ${tipo}`}>{children}</span>;
}

export function Encabezado({ titulo, subtitulo, children }) {
  return (
    <div className="encabezado">
      <div>
        <h1>{titulo}</h1>
        {subtitulo && <p className="sub">{subtitulo}</p>}
      </div>
      <div className="acciones">{children}</div>
    </div>
  );
}

export function Tabla({ columnas, filas, vacio = 'No hay datos para mostrar', cargando, claseFila, children }) {
  return (
    <div className="card sin-padding">
      <div className="tabla-wrap">
        <table>
          <thead>
            <tr>
              {columnas.map((c) => (
                <th key={c.titulo} className={c.num ? 'num' : ''}>{c.titulo}</th>
              ))}
            </tr>
          </thead>
          <tbody>
            {cargando && (
              <tr><td colSpan={columnas.length} className="vacio">Cargando…</td></tr>
            )}
            {!cargando && filas.length === 0 && (
              <tr><td colSpan={columnas.length} className="vacio">{vacio}</td></tr>
            )}
            {!cargando &&
              filas.map((f, i) => (
                <tr key={f.id || i} className={claseFila ? claseFila(f) : ''}>
                  {columnas.map((c) => (
                    <td key={c.titulo} className={`${c.num ? 'num' : ''} ${c.acciones ? 'acciones-celda' : ''}`}>
                      {c.render(f)}
                    </td>
                  ))}
                </tr>
              ))}
            {children}
          </tbody>
        </table>
      </div>
    </div>
  );
}

// Hook de carga de datos con estado de error y recarga manual
export function useCarga(fn, deps = []) {
  const [datos, setDatos] = useState(null);
  const [cargando, setCargando] = useState(true);
  const [error, setError] = useState('');

  const cargar = useCallback(async () => {
    setCargando(true);
    setError('');
    try {
      setDatos(await fn());
    } catch (e) {
      setError(e.message);
    } finally {
      setCargando(false);
    }
  }, deps);

  useEffect(() => {
    cargar();
  }, [cargar]);

  return { datos, cargando, error, recargar: cargar, setDatos };
}
