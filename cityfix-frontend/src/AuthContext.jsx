import { createContext, useCallback, useContext, useEffect, useState } from "react";
import api, { apiErrorMessage } from "./axios";

const AuthContext = createContext(null);

// The hook and provider intentionally share this context.
// eslint-disable-next-line react-refresh/only-export-components
export const useAuth = () => useContext(AuthContext);

const accountView = (account) => ({ ...account, role: account.role?.nombre });

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [token, setToken] = useState(() => localStorage.getItem("token"));
  const [loading, setLoading] = useState(Boolean(token));

  const clearSession = useCallback(() => {
    localStorage.removeItem("token");
    localStorage.removeItem("user");
    setToken(null);
    setUser(null);
  }, []);

  const logout = useCallback((redirectTo = "/") => {
    clearSession();
    window.location.assign(redirectTo);
  }, [clearSession]);

  useEffect(() => {
    let active = true;
    let pending;

    function refreshSession() {
      const currentToken = localStorage.getItem("token");
      if (!currentToken || pending) return pending;

      pending = api.get("/api/users/me").then(({ data }) => {
        if (active && localStorage.getItem("token") === currentToken) {
          setUser(accountView(data));
          setToken(currentToken);
        }
      }).catch((error) => {
        if (active && localStorage.getItem("token") === currentToken && error.response?.status === 401) {
          clearSession();
        }
      }).finally(() => {
        pending = undefined;
        if (active) setLoading(false);
      });
      return pending;
    }

    function syncSession() {
      const current = localStorage.getItem("token");
      if (!current) {
        setToken(null);
        setUser(null);
        setLoading(false);
      } else if (current !== token) {
        setToken(current);
        setUser(null);
        setLoading(true);
      }
    }

    if (token) refreshSession();
    window.addEventListener("cityfix:session-change", syncSession);
    window.addEventListener("cityfix:refresh-session", refreshSession);
    window.addEventListener("focus", refreshSession);
    window.addEventListener("storage", syncSession);
    return () => {
      active = false;
      window.removeEventListener("cityfix:session-change", syncSession);
      window.removeEventListener("cityfix:refresh-session", refreshSession);
      window.removeEventListener("focus", refreshSession);
      window.removeEventListener("storage", syncSession);
    };
  }, [clearSession, token]);

  async function login(email, password) {
    try {
      const { data } = await api.post("/api/auth/login", { email, password });
      localStorage.setItem("token", data.token);
      const { data: account } = await api.get("/api/users/me");
      setToken(data.token);
      setUser(accountView(account));
      return { success: true };
    } catch (error) {
      clearSession();
      return {
        success: false,
        message: error.response?.status === 401
          ? "Credenciales incorrectas. Verificá tu correo y contraseña."
          : apiErrorMessage(error, "No pudimos iniciar sesión. Volvé a intentarlo."),
      };
    }
  }

  return (
    <AuthContext.Provider value={{
      user, token, login, logout, updateUserData: setUser, loading, isAuthenticated: Boolean(user),
    }}>
      {children}
    </AuthContext.Provider>
  );
}
