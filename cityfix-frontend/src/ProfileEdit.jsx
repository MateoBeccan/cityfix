import { useState } from "react";
import { PageHeading } from "./components/Workspace";
import FormInput from "./FormInput";
import Alert from "./Alert";
import Button from "./Button";
import { useAuth } from "./AuthContext";
import api, { apiErrorMessage } from "./axios";
import { useNavigate } from "react-router-dom";

const ProfileEdit = () => {
  const { user, updateUserData } = useAuth();
  const navigate = useNavigate();

  const [formData, setFormData] = useState({
    nombre: user?.nombre || "",
    email: user?.email || "",
    password: "",
  });

  const [errors, setErrors] = useState({});
  const [alert, setAlert] = useState(null);
  const [saving, setSaving] = useState(false);

  // ---------------------------
  // VALIDACIONES
  // ---------------------------
  const validate = () => {
    const newErrors = {};

    // Nombre
    if (!formData.nombre.trim()) {
      newErrors.nombre = "El nombre es obligatorio.";
    } else if (formData.nombre.length < 2) {
      newErrors.nombre = "Debe tener al menos 2 caracteres.";
    } else if (formData.nombre.length > 40) {
      newErrors.nombre = "Máximo permitido: 40 caracteres.";
    } else if (!/^[A-Za-zÀ-ÿ\s]+$/.test(formData.nombre)) {
      newErrors.nombre = "Sólo se permiten letras y espacios.";
    }

    // Email
    if (!formData.email.trim()) {
      newErrors.email = "El email es obligatorio.";
    } else if (
      !/^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/.test(formData.email)
    ) {
      newErrors.email = "Formato de email inválido.";
    }

    // Contraseña (solo si se quiere cambiar)
    if (formData.password.trim() !== "") {
      if (formData.password.length < 6) {
        newErrors.password = "La contraseña debe tener mínimo 6 caracteres.";
      } else if (!/[0-9]/.test(formData.password)) {
        newErrors.password = "Debe incluir al menos un número.";
      } else if (!/[A-Za-z]/.test(formData.password)) {
        newErrors.password = "Debe incluir al menos una letra.";
      }
    }

    setErrors(newErrors);

    // Si no hay errores → true
    return Object.keys(newErrors).length === 0;
  };

  // SUBMIT
  const handleSubmit = async (e) => {
    e.preventDefault();

    if (!validate()) return; // ⛔ NO enviar si hay errores

    setSaving(true);
    try {
      const res = await api.put("/api/users/update-profile", { ...formData, password: formData.password || null });

      updateUserData({
        ...user,
        nombre: res.data.nombre,
        email: res.data.email,
      });

      setAlert({
        type: "success",
        message: "Perfil actualizado.",
      });

      setTimeout(() => navigate("/dashboard"), 1200);

    } catch (error) {
      setAlert({
        type: "error",
        message:
          apiErrorMessage(error, "No pudimos actualizar el perfil."),
      });
      setSaving(false);
    }
  };

  // ---------------------------
  // RENDER
  // ---------------------------
  return (
    <div className="cf-form">
      <PageHeading title="Mi perfil" description="Actualizá tus datos de acceso y contacto." />
      <div className="cf-panel p-4 sm:p-7">
        {alert && <Alert type={alert.type} message={alert.message} className="mb-5" />}
        <form onSubmit={handleSubmit} className="space-y-5" noValidate>
          <FormInput label="Nombre" required autoComplete="name" value={formData.nombre} error={errors.nombre}
            onChange={(event) => setFormData({ ...formData, nombre: event.target.value })} />
          <FormInput label="Correo electrónico" required type="email" autoComplete="email" value={formData.email} error={errors.email}
            onChange={(event) => setFormData({ ...formData, email: event.target.value })} />
          <FormInput label="Nueva contraseña (opcional)" type="password" autoComplete="new-password" value={formData.password} error={errors.password}
            onChange={(event) => setFormData({ ...formData, password: event.target.value })} />
          <Button type="submit" loading={saving} className="mt-2">{saving ? "Guardando…" : "Guardar cambios"}</Button>
        </form>
      </div>
    </div>
  );
};

export default ProfileEdit;
