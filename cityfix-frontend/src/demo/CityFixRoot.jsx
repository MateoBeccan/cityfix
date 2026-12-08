import { lazy, Suspense, useEffect, useState } from "react";
import App from "../App";
import { AuthProvider } from "../AuthContext";
import { LoadingState, PageHeading } from "../components/Workspace";
import Button from "../Button";
import { demoApi, demoErrorMessage } from "./demoApi";

const DemoApp = lazy(() => import("./DemoApp"));

export default function CityFixRoot() {
  const [mode, setMode] = useState(null);
  const [error, setError] = useState("");
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    demoApi.get("/config", { signal: controller.signal })
      .then(({ data }) => setMode(data))
      .catch((failure) => {
        if (!controller.signal.aborted) setError(demoErrorMessage(failure, "Esperá unos segundos y volvé a intentar."));
      });
    return () => controller.abort();
  }, [attempt]);

  if (error) {
    return (
      <main className="cf-container cf-main">
        <PageHeading title="No pudimos conectar con CityFix" description={error} />
        <Button onClick={() => { setError(""); setAttempt((value) => value + 1); }}>Volver a intentar</Button>
      </main>
    );
  }
  if (!mode) return <LoadingState label="Conectando con CityFix. El primer inicio puede demorar…" />;
  if (!mode.enabled) return <AuthProvider><App /></AuthProvider>;
  return <Suspense fallback={<LoadingState />}><DemoApp creationEnabled={mode.creationEnabled} /></Suspense>;
}
