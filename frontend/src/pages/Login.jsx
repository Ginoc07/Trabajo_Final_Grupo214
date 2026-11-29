import { useState } from 'react';
import { useAuth } from '../context/AuthContext.jsx';
import { Campo, Mensaje } from '../components/ui.jsx';

export default function Login() {
  const { login } = useAuth();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [enviando, setEnviando] = useState(false);

  const enviar = async (e) => {
    e.preventDefault();
    setError('');
    setEnviando(true);
    try {
      await login(email, password);
    } catch (err) {
      setError(err.message);
    } finally {
      setEnviando(false);
    }
  };

  return (
    <div className="login-fondo">
      <div className="login-card">
        <div className="logo-grande">📦</div>
        <h1>Gestión de Inventario</h1>
        <p className="sub">Cadena de almacenes · Grupo 214</p>
        <form onSubmit={enviar}>
          <Mensaje>{error}</Mensaje>
          <Campo etiqueta="Email">
            <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} required autoFocus autoComplete="username" />
          </Campo>
          <Campo etiqueta="Contraseña">
            <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} required autoComplete="current-password" />
          </Campo>
          <button className="btn primario" disabled={enviando}>{enviando ? 'Ingresando…' : 'Ingresar'}</button>
        </form>
      </div>
    </div>
  );
}
