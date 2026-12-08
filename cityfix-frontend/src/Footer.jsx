import { Link } from "react-router-dom";

export default function Footer() {
  return (
    <footer className="cf-footer">
      <div className="cf-container cf-footer-inner">
        <span><strong>CityFix</strong> <span>· Gestión de reclamos urbanos</span></span>
        <Link to="/feed">Reclamos públicos</Link>
        <span>Desarrollado por Mateo Beccan</span>
      </div>
    </footer>
  );
}
