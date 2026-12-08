import { useEffect, useId, useRef, useState } from "react";
import { Link, NavLink, useLocation } from "react-router-dom";
import { Bell, ChevronDown, LogOut, Menu, UserRound, X } from "lucide-react";
import { useAuth } from "./AuthContext";
import api from "./axios";
import logo from "./assets/logo_cityfix.png";

export default function Navbar() {
  const { user, logout } = useAuth();
  const { pathname } = useLocation();
  const [disclosure, setDisclosure] = useState(null);
  const [unreadCount, setUnreadCount] = useState(0);
  const header = useRef(null);
  const mobileToggle = useRef(null);
  const accountToggle = useRef(null);
  const mobileId = useId();
  const accountId = useId();
  const openMenu = disclosure?.pathname === pathname ? disclosure?.menu : null;
  const role = { CIUDADANO: "Ciudadanía", OPERADOR: "Operación", ADMIN: "Administración" }[user?.role];

  useEffect(() => {
    if (!user) return;
    const request = new AbortController();
    api.get("/api/notifications/unread-count", { signal: request.signal })
      .then(({ data }) => setUnreadCount(data))
      .catch(() => {});
    return () => request.abort();
  }, [user, pathname]);

  useEffect(() => {
    if (!openMenu) return;
    const onPointerDown = (event) => {
      if (!header.current?.contains(event.target)) setDisclosure(null);
    };
    const onKeyDown = (event) => {
      if (event.key !== "Escape") return;
      setDisclosure(null);
      (openMenu === "mobile" ? mobileToggle : accountToggle).current?.focus();
    };
    document.addEventListener("pointerdown", onPointerDown);
    document.addEventListener("keydown", onKeyDown);
    return () => {
      document.removeEventListener("pointerdown", onPointerDown);
      document.removeEventListener("keydown", onKeyDown);
    };
  }, [openMenu]);

  const close = () => setDisclosure(null);
  const toggle = (menu) => setDisclosure(openMenu === menu ? null : { menu, pathname });
  const signOut = () => {
    close();
    logout("/");
  };

  const links = (
    <>
      <NavLink to="/feed" onClick={close}>Reclamos públicos</NavLink>
      {user && <NavLink to="/dashboard" onClick={close}>Mi panel</NavLink>}
      {user?.role === "CIUDADANO" && <NavLink to="/claims" end onClick={close}>Mis reclamos</NavLink>}
    </>
  );
  const authLinks = (
    <>
      <Link to="/login" className="cf-button cf-button--plain" onClick={close}>Iniciar sesión</Link>
      <Link to="/register" className="cf-button" onClick={close}>Crear cuenta</Link>
    </>
  );

  return (
    <header className="cf-header" ref={header}>
      <a className="cf-skip" href="#contenido">Saltar al contenido</a>
      <div className="cf-container cf-header-inner">
        <Link className="cf-brand" to="/" onClick={close}>
          <img src={logo} alt="" width="34" height="34" />
          CityFix
        </Link>
        <nav aria-label="Navegación principal" className="cf-nav">{links}</nav>
        <div className="cf-account">
          {user ? (
            <>
              <Link className="cf-icon-button cf-notification" to="/notifications" aria-label={unreadCount > 0 ? `Notificaciones, ${unreadCount} sin leer` : "Notificaciones"}>
                <Bell size={20} aria-hidden="true" />
                {unreadCount > 0 && <span aria-hidden="true">{unreadCount > 99 ? "99+" : unreadCount}</span>}
              </Link>
              <div className="relative">
                <button type="button" className="cf-account-toggle" ref={accountToggle} aria-label="Menú de cuenta" aria-expanded={openMenu === "account"} aria-controls={accountId} onClick={() => toggle("account")}>
                  <span className="cf-avatar" aria-hidden="true">{user.nombre?.[0]?.toUpperCase() || <UserRound size={16} />}</span>
                  <span className="cf-account-role">{role}</span>
                  <ChevronDown size={15} aria-hidden="true" />
                </button>
                <div id={accountId} className="cf-account-menu" hidden={openMenu !== "account"}>
                  <p>{user.nombre}</p>
                  <Link to="/profile" onClick={close}><UserRound size={17} aria-hidden="true" /> Mi perfil</Link>
                  <button type="button" onClick={signOut}><LogOut size={17} aria-hidden="true" /> Cerrar sesión</button>
                </div>
              </div>
            </>
          ) : authLinks}
        </div>
        <button type="button" className="cf-icon-button cf-mobile-toggle" ref={mobileToggle} aria-label="Menú de navegación" aria-expanded={openMenu === "mobile"} aria-controls={mobileId} onClick={() => toggle("mobile")}>
          {openMenu === "mobile" ? <X size={22} aria-hidden="true" /> : <Menu size={22} aria-hidden="true" />}
        </button>
      </div>
      <nav id={mobileId} className="cf-mobile-nav" aria-label="Navegación móvil" hidden={openMenu !== "mobile"}>
        {links}
        {user ? (
          <>
            <NavLink to="/notifications" onClick={close}>Notificaciones{unreadCount > 0 && ` (${unreadCount} sin leer)`}</NavLink>
            <NavLink to="/profile" onClick={close}>Mi perfil</NavLink>
            <button type="button" onClick={signOut}>Cerrar sesión</button>
          </>
        ) : authLinks}
      </nav>
    </header>
  );
}
