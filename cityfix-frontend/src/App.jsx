import { lazy, Suspense } from "react";
import { Routes, Route, Navigate } from "react-router-dom";
import { useAuth } from "./AuthContext";
import { ToastProvider } from "./ToastProvider";
import Layout from "./Layout";
import { LoadingState } from "./components/Workspace";

// Páginas públicas
import LandingPage from "./pages/LandingPage";
import LoginPage from "./LoginPage";
import RegisterPage from "./RegisterPage";
import Feed from "./pages/Feed";

// Dashboards
import DashboardCitizen from "./DashboardCitizen";
import DashboardAdmin from "./DashboardAdmin";

// Admin
import AdminUsers from "./AdminUsers";
import AdminCategories from "./AdminCategories";
import AdminStatuses from "./AdminStatuses";
import AdminClaims from "./AdminClaims";

// Reclamos
import Claims from "./Claims";
import NewClaim from "./NewClaim";

// Perfil
import ProfileEdit from "./ProfileEdit";

// Notificaciones
import NotificationsPage from "./pages/NotificationsPage";

const DashboardOperator = lazy(() => import("./DashboardOperator"));

function App() {
  const { user, loading } = useAuth();

  // ⏳ Mientras se valida la sesión
  if (loading) {
    return <LoadingState label="Validando sesión…" />;
  }

  // Selecciona dashboard según rol
  const getDashboardComponent = () => {
    switch (user?.role) {
      case "OPERADOR":
        return (<Suspense fallback={<LoadingState label="Cargando panel de operación…" />}><DashboardOperator /></Suspense>);
      case "ADMIN":
        return <DashboardAdmin />;
      case "CIUDADANO":
        return <DashboardCitizen />;
      default:
        return <Navigate to="/feed" replace />;
    }
  };

  return (
    <ToastProvider>
      <Routes>
        {/* 🌐 RUTAS PÚBLICAS (sin navbar) */}
        <Route path="/" element={<LandingPage />} />
        <Route path="/login" element={user ? <Navigate to="/dashboard" /> : <LoginPage />} />
        <Route path="/register" element={user ? <Navigate to="/dashboard" /> : <RegisterPage />} />

        {/* 🌇 RUTAS CON NAVBAR (Layout) */}
        <Route element={<Layout />}>
          {/* Feed público */}
          <Route path="/feed" element={<Feed />} />

          {/* Notificaciones (requiere user) */}
          {user && (
            <Route path="/notifications" element={<NotificationsPage />} />
          )}

          {/* 🔒 RUTAS PRIVADAS */}
          {user ? (
            <>
              {/* Dashboard según rol */}
              <Route path="/dashboard" element={getDashboardComponent()} />

              {/* Perfil */}
              <Route path="/profile" element={<ProfileEdit />} />
              <Route path="/profile/edit" element={<ProfileEdit />} />

              {/* Reclamos */}
              {user.role === "CIUDADANO" && <>
                <Route path="/claims" element={<Claims />} />
                <Route path="/claims/new" element={<NewClaim />} />
              </>}

              {/* Admin */}
              {user.role === "ADMIN" && <>
              <Route path="/admin/claims" element={<AdminClaims />} />
              <Route path="/admin/users" element={<AdminUsers />} />
              <Route path="/admin/categories" element={<AdminCategories />} />
              <Route path="/admin/statuses" element={<AdminStatuses />} />
              </>}

              {/* Ruta catch-all para usuarios logueados */}
              <Route path="*" element={<Navigate to="/dashboard" />} />
            </>
          ) : (
            // Si no está logueado → login
            <Route path="*" element={<Navigate to="/login" />} />
          )}
        </Route>
      </Routes>
    </ToastProvider>
  );
}

export default App;
