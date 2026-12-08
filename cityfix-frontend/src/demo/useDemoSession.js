import { useCallback, useEffect, useRef, useState } from "react";
import { demoApi, demoErrorMessage } from "./demoApi";

const clock = (ticket) => Date.parse(ticket.serverTime) + performance.now() - ticket.receivedAt;

class SessionChanged extends Error {}

export default function useDemoSession() {
  const current = useRef(null);
  const locked = useRef(false);
  const [ticket, setTicket] = useState(null);
  const [workspace, setWorkspace] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [remaining, setRemaining] = useState(0);

  const clear = useCallback((message) => {
    current.current = null;
    setTicket(null);
    setWorkspace(null);
    setError("");
    setNotice(message);
  }, []);

  const run = useCallback(async (work, fallback = "No pudimos completar la acción.", background = false) => {
    if (locked.current) return;
    locked.current = true;
    setBusy(true);
    if (!background) {
      setError("");
    }

    async function request(method, url, data, anonymous = false) {
      const previous = current.current;
      if (!anonymous && !previous) throw new SessionChanged();
      if (previous && clock(previous) >= Date.parse(previous.expiresAt)) {
        clear("La sesión de demostración venció. Podés iniciar una nueva.");
        throw new SessionChanged();
      }
      const headers = anonymous ? undefined : { Authorization: `Bearer ${previous.token}` };
      const response = await demoApi.request({ method, url, data, headers });
      if (previous !== current.current) throw new SessionChanged();
      return response.data;
    }

    function accept(payload, reload = true) {
      const next = { ...payload, receivedAt: performance.now() };
      current.current = next;
      setTicket(next);
      setRemaining(Math.max(0, Math.ceil((Date.parse(next.expiresAt) - clock(next)) / 1000)));
      if (reload) setWorkspace(null);
    }

    try {
      return await work({
        request, accept, clear, announce: setNotice,
        loadWorkspace: async () => {
          const data = await request("get", "/workspace");
          setWorkspace(data);
          return data;
        },
      });
    } catch (failure) {
      if (failure instanceof SessionChanged) return;
      if (failure.response?.status === 401 && current.current) {
        setError("");
        clear("La sesión de demostración venció o dejó de estar activa. Podés iniciar una nueva.");
      } else if (background) {
        setNotice("No pudimos confirmar la renovación. Si la sesión vence, iniciá una nueva.");
      } else {
        setError(demoErrorMessage(failure, fallback));
      }
    } finally {
      locked.current = false;
      setBusy(false);
    }
  }, [clear]);

  useEffect(() => {
    if (!ticket) return;
    const nextRefresh = Date.parse(ticket.tokenExpiresAt) - Math.min(60000,
      (Date.parse(ticket.tokenExpiresAt) - Date.parse(ticket.serverTime)) / 2);
    let refreshAttempted = false;
    const end = Date.parse(ticket.expiresAt);
    const tick = () => {
      if (current.current !== ticket) return;
      const now = clock(ticket);
      setRemaining(Math.max(0, Math.ceil((end - now) / 1000)));
      if (now >= end) {
        clear("La sesión de demostración venció. Podés iniciar una nueva.");
      } else if (now >= nextRefresh && Date.parse(ticket.tokenExpiresAt) < end - 1000
        && !locked.current && !refreshAttempted) {
        refreshAttempted = true;
        void run(async ({ request, accept }) => accept(await request("post", "/session/refresh"), false),
          undefined, true);
      }
    };
    const timer = window.setInterval(tick, 250);
    document.addEventListener("visibilitychange", tick);
    return () => {
      window.clearInterval(timer);
      document.removeEventListener("visibilitychange", tick);
    };
  }, [ticket, run, clear]);

  return { ticket, workspace, busy, error, notice, remaining, run };
}
