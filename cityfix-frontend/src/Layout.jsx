import { Outlet } from "react-router-dom";
import Navbar from "./Navbar";
import Footer from "./Footer";

export default function Layout() {
  return (
    <div className="cf-shell">
      <Navbar />
      <main id="contenido" tabIndex={-1} className="cf-container cf-main">
        <Outlet />
      </main>
      <Footer />
    </div>
  );
}
