export const fmtFecha = (iso) => (iso ? new Date(iso).toLocaleDateString('es-AR') : '—');

export const fmtFechaHora = (iso) =>
  iso ? new Date(iso).toLocaleString('es-AR', { dateStyle: 'short', timeStyle: 'short' }) : '—';

// Las fechas sin hora (yyyy-MM-dd) se formatean sin conversión de zona para no correrse un día
export const fmtDia = (yyyyMMdd) => {
  if (!yyyyMMdd) return '—';
  const [y, m, d] = String(yyyyMMdd).split('-');
  return `${d}/${m}/${y}`;
};

export const fmtMoneda = (n) =>
  n === null || n === undefined
    ? '—'
    : Number(n).toLocaleString('es-AR', { style: 'currency', currency: 'ARS', maximumFractionDigits: 2 });

export const hoyISO = () => {
  const d = new Date();
  const mes = String(d.getMonth() + 1).padStart(2, '0');
  const dia = String(d.getDate()).padStart(2, '0');
  return `${d.getFullYear()}-${mes}-${dia}`;
};

export const labelRol = (rol) =>
  ({ ADMIN_CENTRAL: 'Administrador central', ENCARGADO_SUCURSAL: 'Encargado de sucursal' }[rol] || rol);

export const labelSubtipo = (s) =>
  ({
    COMPRA: 'Compra',
    TRANSFERENCIA: 'Transferencia',
    DEVOLUCION: 'Devolución',
    VENTA: 'Venta',
    MERMA: 'Merma',
    VENCIMIENTO: 'Vencimiento',
    AJUSTE: 'Ajuste',
  }[s] || s);

export const labelTipoAlerta = (t) =>
  ({
    STOCK_MINIMO: 'Stock mínimo',
    VENCIMIENTO_PROXIMO: 'Vencimiento próximo',
    APROBACION_MONTO: 'Aprobación de monto',
  }[t] || t);

export const SUBTIPOS_ENTRADA = ['COMPRA', 'DEVOLUCION', 'AJUSTE'];
export const SUBTIPOS_SALIDA = ['VENTA', 'MERMA', 'VENCIMIENTO', 'AJUSTE'];

// Descarga una lista de objetos como CSV (compatible con Excel, separador ;)
export function descargarCsv(nombre, columnas, filas) {
  const esc = (v) => {
    const s = v === null || v === undefined ? '' : String(v);
    return /[";\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
  };
  const lineas = [columnas.map((c) => esc(c.titulo)).join(';')];
  filas.forEach((f) => lineas.push(columnas.map((c) => esc(c.valor(f))).join(';')));
  const blob = new Blob(['﻿' + lineas.join('\n')], { type: 'text/csv;charset=utf-8;' });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = nombre;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  URL.revokeObjectURL(url);
}
