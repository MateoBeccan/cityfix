import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import api, { apiErrorMessage } from './axios';
import Button from './Button';
import FormInput from './FormInput';
import Navbar from './Navbar';
import Footer from './Footer';
import { CheckCircle2 } from 'lucide-react';


const RegisterPage = () => {
  const [formData, setFormData] = useState({
    nombre: '',
    email: '',
    password: '',
    confirmPassword: ''
  });
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState(false);
  const navigate = useNavigate();

  const handleChange = (e) => {
    setFormData({
      ...formData,
      [e.target.name]: e.target.value
    });
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    setError('');

    if (formData.password !== formData.confirmPassword) {
      setError('Las contraseñas no coinciden');
      setLoading(false);
      return;
    }

    try {
      await api.post('/api/auth/register', {
        nombre: formData.nombre,
        email: formData.email,
        password: formData.password
      });
      setSuccess(true);
      setTimeout(() => navigate('/login'), 1500);
    } catch (error) {
      setError(apiErrorMessage(error, 'No pudimos crear la cuenta.'));
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="cf-shell">
      <Navbar />
      <main className="cf-auth" id="contenido" tabIndex={-1}>
        <div className="cf-panel">
          {success ? (
            <div className="cf-empty" role="status">
              <CheckCircle2 size={32} className="text-green-800" aria-hidden="true" />
              <h1 className="text-2xl font-bold">Cuenta creada</h1>
              <p>Ya podés iniciar sesión en CityFix.</p>
              <Link to="/login" className="cf-button">Iniciar sesión</Link>
            </div>
          ) : (
            <>
              <header className="cf-auth-heading">
                <h1>Crear una cuenta</h1>
                <p>Registrate para enviar y seguir tus reclamos.</p>
              </header>
              <form onSubmit={handleSubmit} className="space-y-4">
                <FormInput label="Nombre completo" name="nombre" autoComplete="name" value={formData.nombre} onChange={handleChange} required />
                <FormInput label="Correo electrónico" type="email" name="email" autoComplete="email" value={formData.email} onChange={handleChange} required />
                <FormInput label="Contraseña" type="password" name="password" autoComplete="new-password" value={formData.password} onChange={handleChange} required />
                <FormInput label="Confirmá la contraseña" type="password" name="confirmPassword" autoComplete="new-password" value={formData.confirmPassword} onChange={handleChange} required />
                {error && <p className="cf-error" role="alert">{error}</p>}
                <Button type="submit" loading={loading} className="w-full" size="lg">
                  {loading ? "Creando cuenta…" : "Crear cuenta"}
                </Button>
              </form>
              <p className="mt-5 text-sm text-gray-600">
                ¿Ya tenés cuenta? <Link to="/login" className="cf-text-link">Iniciá sesión</Link>
              </p>
            </>
          )}
        </div>
      </main>
      <Footer />
    </div>
  );
};

export default RegisterPage;
