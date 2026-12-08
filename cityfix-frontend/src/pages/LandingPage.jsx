import { createElement } from "react";
import { ArrowDownRight, ArrowRight, CheckCircle2, ClipboardPenLine, Search, Waypoints } from "lucide-react";
import { Link } from "react-router-dom";
import { useAuth } from "../AuthContext";
import Navbar from "../Navbar";
import Footer from "../Footer";

const steps = [
  { title: "Reportá el problema", text: "Indicá qué pasó, elegí una categoría y agregá la ubicación si la conocés.", icon: ClipboardPenLine },
  { title: "Consultá el estado", text: "Revisá las novedades del reclamo desde tu panel.", icon: Waypoints },
  { title: "Revisá la resolución", text: "Volvé a tu panel para conocer el resultado.", icon: CheckCircle2 },
];

export default function LandingPage() {
  const { user } = useAuth();

  return (
    <div className="cf-shell">
      <Navbar />
      <main id="contenido" tabIndex={-1} className="cf-landing">
        <div className="cf-container cf-hero">
          <div className="cf-hero-copy">
            <h1>Reportá problemas.<br /><span>Seguí su resolución.</span></h1>
            <p>Registrá un reclamo urbano y consultá cómo avanza desde tu panel de CityFix.</p>
            <div className="cf-actions">
              <Link className="cf-button" to={user ? "/dashboard" : "/register"}>
                {user ? "Ir a mi panel" : "Crear una cuenta"}
                <ArrowRight size={18} aria-hidden="true" />
              </Link>
              <Link className="cf-button cf-button--outline" to="/feed">Ver reclamos públicos</Link>
            </div>
          </div>
          <section className="cf-journey" aria-labelledby="recorrido">
            <div className="cf-journey-heading">
              <h2 id="recorrido">Del reporte<br />a la resolución</h2>
              <ArrowDownRight size={32} strokeWidth={1.4} aria-hidden="true" />
            </div>
            <ol>
              {steps.map(({ title, text, icon }, index) => (
                <li key={title}>
                  <span className="cf-journey-icon">{createElement(icon, { size: 22, strokeWidth: 1.7, "aria-hidden": true })}</span>
                  <div><h3>{title}</h3><p>{text}</p></div>
                  <span className="cf-step-number" aria-hidden="true">{index + 1}</span>
                </li>
              ))}
            </ol>
          </section>
        </div>

        <section className="cf-public-strip">
          <div className="cf-container cf-public-inner">
            <span className="cf-section-icon"><Search size={24} aria-hidden="true" /></span>
            <div>
              <h2>Reclamos de la comunidad</h2>
              <p>Explorá reportes y usá los filtros para encontrar reclamos por estado o categoría.</p>
            </div>
            <Link className="cf-text-link" to="/feed">Explorar reclamos <ArrowRight size={18} aria-hidden="true" /></Link>
          </div>
        </section>
      </main>
      <Footer />
    </div>
  );
}
