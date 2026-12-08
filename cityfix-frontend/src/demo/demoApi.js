import axios from "axios";

export const demoApi = axios.create({
  baseURL: (import.meta.env.VITE_API_BASE_URL || "http://localhost:8080").replace(/\/+$/, "") + "/api/demo",
  timeout: 15000,
});

demoApi.interceptors.response.use(undefined, async (failure) => {
  const request = failure.config;
  const status = failure.response?.status;
  const retryable = status === undefined || [502, 503, 504].includes(status);
  if (request?.method !== "get" || request.cityfixRetried || request.signal?.aborted
    || axios.isCancel(failure) || !retryable || failure.response?.headers?.["retry-after"]) {
    throw failure;
  }
  await new Promise((resolve) => setTimeout(resolve, 1200));
  return demoApi.request({ ...request, cityfixRetried: true });
});

export function demoErrorMessage(failure, fallback) {
  const status = failure.response?.status;
  const retryAfter = Number(failure.response?.headers?.["retry-after"]);
  const message = failure.response?.data?.error;
  if (status === 429) {
    const reason = message || "La demostración alcanzó un límite de uso";
    return retryAfter > 0 ? `${reason}. Tiempo de espera indicado: ${retryAfter} s.` : reason;
  }
  if (status === 503 && message) return message;
  if ([502, 503, 504].includes(status) || (!status && failure.isAxiosError)) {
    return failure.config?.method === "get"
      ? "CityFix puede estar iniciando o temporalmente inaccesible. Esperá unos segundos y volvé a intentar."
      : "Se interrumpió la conexión con CityFix. Verificá el resultado antes de repetir la acción.";
  }
  return message || fallback;
}

export const perspectives = {
  CIUDADANO: { name: "Ciudadano", description: "Creá un reclamo ficticio y seguí su estado." },
  OPERADOR: { name: "Operador", description: "Filtrá la cola y registrá un cambio de estado." },
  ADMIN: { name: "Administrador", description: "Explorá métricas, usuarios y categorías de práctica." },
};
