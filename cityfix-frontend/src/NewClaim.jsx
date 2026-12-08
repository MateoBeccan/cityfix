import { useState, useEffect } from "react";
import { useNavigate } from "react-router-dom";
import api from "./axios";
import Button from "./Button";
import FormInput from "./FormInput";
import { PageHeading } from "./components/Workspace";
import { useToast } from "./ToastProvider";

const NewClaim = () => {
  const navigate = useNavigate();
  const { showToast } = useToast();
  const [categoryState, setCategoryState] = useState("loading");

  const [formData, setFormData] = useState({
    titulo: "",
    descripcion: "",
    ubicacion: "",
    categoriaId: "",
    imagenUrl: "",
  });

  const [categories, setCategories] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [errors, setErrors] = useState({});

  useEffect(() => {
    fetchCategories();
  }, []);

  const fetchCategories = async () => {
    setCategoryState("loading");
    try {
      const response = await api.get("/api/categories");
      setCategories(response.data);
      setCategoryState("ready");
    } catch {
      setCategoryState("error");
    }
  };

  const validateForm = () => {
    const newErrors = {};

    if (!formData.titulo.trim()) {
      newErrors.titulo = "El título es obligatorio";
    } else if (formData.titulo.length < 5) {
      newErrors.titulo = "Debe tener al menos 5 caracteres";
    }

    if (!formData.descripcion.trim()) {
      newErrors.descripcion = "La descripción es obligatoria";
    }

    if (!formData.categoriaId) {
      newErrors.categoriaId = "Debe seleccionar una categoría";
    }

    if (
      formData.imagenUrl &&
      !/^https?:\/\/.+\.(jpg|jpeg|png|gif|webp)$/i.test(formData.imagenUrl)
    ) {
      newErrors.imagenUrl = "URL de imagen inválida";
    }

    setErrors(newErrors);
    return Object.keys(newErrors).length === 0;
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!validateForm()) return;

    setLoading(true);
    setError("");

    try {
      await api.post("/api/claims", {
        titulo: formData.titulo.trim(),
        descripcion: formData.descripcion.trim(),
        ubicacion: formData.ubicacion.trim() || null,
        imagenUrl: formData.imagenUrl.trim() || null,
        categoriaId: parseInt(formData.categoriaId),
      });

      showToast("Reclamo creado.", "success");
      navigate("/claims");
    } catch {
      setError("Hubo un error al crear el reclamo");
    } finally {
      setLoading(false);
    }
  };

  const handleChange = (e) =>
    setFormData({ ...formData, [e.target.name]: e.target.value });

  return (
    <div className="cf-form">
      <PageHeading title="Nuevo reclamo" description="Describí el problema y elegí la categoría que mejor lo identifique." />
      <div className="cf-panel p-4 sm:p-7">
        <form className="space-y-5" onSubmit={handleSubmit} noValidate>
          {/* TÍTULO */}
          <FormInput
            label="Título del reclamo" required
            name="titulo"
            value={formData.titulo}
            onChange={handleChange}
            placeholder="Ej: Farola rota frente a mi casa"
            error={errors.titulo}
          />

          {/* DESCRIPCIÓN */}
          <div>
            <label htmlFor="claim-description" className="block text-sm font-medium text-gray-700 mb-2">
              Descripción *
            </label>
            <textarea
              name="descripcion" id="claim-description" required aria-invalid={Boolean(errors.descripcion)} aria-describedby={errors.descripcion ? "description-error" : undefined}
              rows={5}
              value={formData.descripcion}
              onChange={handleChange}
              placeholder="Describe el problema de forma clara y detallada..."
              className="w-full border border-gray-300 rounded-lg px-4 py-2 text-sm shadow-sm focus:ring-2 focus:ring-blue-400 focus:outline-none"
            ></textarea>
            {errors.descripcion && (
              <p id="description-error" className="text-red-800 text-sm mt-1">{errors.descripcion}</p>
            )}
          </div>

          {/* UBICACIÓN */}
          <FormInput
            label="Ubicación (opcional)"
            name="ubicacion"
            value={formData.ubicacion}
            onChange={handleChange}
            placeholder="Ej: Av. Pellegrini 2000"
          />

          {/* CATEGORÍA */}
          <div>
            <label htmlFor="claim-category" className="block text-sm font-medium text-gray-700 mb-2">
              Categoría *
            </label>
            <select
              name="categoriaId" id="claim-category" required disabled={categoryState !== "ready"} aria-invalid={Boolean(errors.categoriaId)} aria-describedby={errors.categoriaId ? "category-error" : undefined}
              value={formData.categoriaId}
              onChange={handleChange}
              className="w-full border border-gray-300 rounded-lg px-4 py-2 text-sm shadow-sm focus:ring-2 focus:ring-blue-400 focus:outline-none"
            >
              <option value="">{categoryState === "loading" ? "Cargando categorías…" : "Seleccioná una categoría"}</option>
              {categories.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.nombre}
                </option>
              ))}
            </select>
            {categoryState === "error" && (
              <div role="alert" className="cf-error mt-2"><p>No pudimos cargar las categorías.</p><Button variant="secondary" onClick={fetchCategories}>Reintentar</Button></div>
            )}
            {errors.categoriaId && (
              <p id="category-error" className="text-red-800 text-sm mt-1">
                {errors.categoriaId}
              </p>
            )}
          </div>

          {/* URL IMAGEN */}
          <FormInput
            label="URL de imagen (opcional)"
            name="imagenUrl"
            value={formData.imagenUrl}
            onChange={handleChange}
            placeholder="https://ejemplo.com/foto.png"
            error={errors.imagenUrl}
          />

          {/* PREVIEW */}
          {formData.imagenUrl && (
            <div className="mt-3">
              <img
                key={formData.imagenUrl} src={formData.imagenUrl}
                alt="Vista previa"
                className="w-40 h-40 rounded-xl object-cover border shadow-sm"
                onError={(e) => (e.target.style.display = "none")}
              />
            </div>
          )}

          {/* ERROR GENERAL */}
          {error && (
            <div role="alert" className="cf-error">
              <p className="text-red-700 text-sm">{error}</p>
            </div>
          )}

          {/* BOTONES */}
          <div className="flex flex-wrap gap-3 items-center justify-between pt-5 border-t border-gray-200">
            <Button
              type="button"
              variant="secondary"
              onClick={() => navigate("/claims")}
            >
              Cancelar
            </Button>
            <Button type="submit" loading={loading} disabled={categoryState !== "ready"}>
              {loading ? "Guardando…" : "Enviar reclamo"}
            </Button>
          </div>
        </form>
      </div>
    </div>
  );
};

export default NewClaim;
