import { useState } from 'react';
import { useAuth } from './AuthContext';
import { Link, useNavigate } from 'react-router-dom';
import Button from './Button';
import FormInput from './FormInput';
import Navbar from './Navbar';
import Footer from './Footer';

const LoginPage = () => {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const { login } = useAuth();
  const navigate = useNavigate();

  // 🔹 Validación de email
  const isValidEmail = (email) =>
    /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim());

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');

    // — Validaciones locales
    if (!email || !password) {
      setError('Por favor completa todos los campos.');
      return;
    }
    if (!isValidEmail(email)) {
      setError('Por favor ingresa un correo electrónico válido.');
      return;
    }
    if (password.trim().length < 6) {
      setError('La contraseña debe tener al menos 6 caracteres.');
      return;
    }

    setLoading(true);

    try {
      const result = await login(email, password);

      if (result.success) {
        // Redirigir al dashboard después del login exitoso
        setTimeout(() => {
          navigate('/dashboard');
        }, 100);
        return;
      }

      setError(result.message);
    } catch {
      setError('Error inesperado al iniciar sesión.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="cf-shell">
      <Navbar />
      <main className="cf-auth" id="contenido" tabIndex={-1}>
        <div className="cf-panel">
          <header className="cf-auth-heading">
            <h1>Iniciar sesión</h1>
            <p>Entrá a tu cuenta para consultar tus reclamos.</p>
          </header>
          <form onSubmit={handleSubmit} className="space-y-5">
            <FormInput label="Correo electrónico" type="email" autoComplete="username" value={email} onChange={(event) => setEmail(event.target.value)} required />
            <FormInput label="Contraseña" type="password" autoComplete="current-password" value={password} onChange={(event) => setPassword(event.target.value)} required />
            {error && <p className="cf-error" role="alert">{error}</p>}
            <Button type="submit" loading={loading} className="w-full" size="lg">
              {loading ? "Ingresando…" : "Iniciar sesión"}
            </Button>
          </form>
          <p className="mt-5 text-sm text-gray-600">
            ¿Todavía no tenés cuenta? <Link to="/register" className="cf-text-link">Creá una cuenta</Link>
          </p>
        </div>
      </main>
      <Footer />
    </div>
  );
};

export default LoginPage;
