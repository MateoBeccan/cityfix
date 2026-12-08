import assert from "node:assert/strict";
import { execFileSync } from "node:child_process";
import { appendFileSync, mkdirSync, writeFileSync } from "node:fs";
import { randomBytes } from "node:crypto";
import { performance } from "node:perf_hooks";
import { setTimeout as sleep } from "node:timers/promises";
import { fileURLToPath } from "node:url";

assert.equal(process.platform, "linux", "Run on Linux with Docker and cgroup v2");
const root = fileURLToPath(new URL("../../", import.meta.url));
const project = `cityfix-capacity-${Date.now()}`;
const output = `${root}target/${project}`;
const port = process.env.CITYFIX_CAPACITY_PORT || "18080";
const duration = Number(process.env.CITYFIX_CAPACITY_SECONDS || 1800);
const starts = Number(process.env.CITYFIX_CAPACITY_STARTS || 10);
assert.ok(Number.isInteger(duration) && duration > 0 && Number.isInteger(starts) && starts > 0);
const nmt = process.env.CITYFIX_CAPACITY_NMT !== "false";
const env = {
  ...process.env,
  CITYFIX_COMPOSE_PORT: port,
  CITYFIX_COMPOSE_PROFILES: "prod,demo",
  CITYFIX_COMPOSE_DB_PASSWORD: randomBytes(32).toString("hex"),
  CITYFIX_DEMO_JWT_SECRET: randomBytes(48).toString("base64"),
  CITYFIX_CORS_ALLOWED_ORIGINS: "https://frontend.cityfix.test",
  CITYFIX_DEMO_CREATION_ENABLED: "true",
  CITYFIX_BACKEND_CPUS: "0.1",
  CITYFIX_BACKEND_MEMORY: "512m",
  CITYFIX_BACKEND_SWAP_LIMIT: "512m",
  CITYFIX_DEMO_SESSION_TTL: "75s",
  CITYFIX_DEMO_TOKEN_TTL: "25s",
  CITYFIX_DEMO_CLEANUP_INTERVAL: "2s",
  CITYFIX_CAPACITY_METRICS: "true",
  CITYFIX_JAVA_TOOL_OPTIONS: "-Xms64m -Xmx192m -XX:+UseSerialGC -XX:ActiveProcessorCount=1"
    + (nmt ? " -XX:NativeMemoryTracking=summary -XX:+UnlockDiagnosticVMOptions -XX:+PrintNMTStatistics" : ""),
};
const base = `http://127.0.0.1:${port}`;
const compose = (...args) => execFileSync("docker", ["compose", "-p", project, ...args],
  { cwd: root, env, encoding: "utf8", timeout: 600000, stdio: ["ignore", "pipe", "pipe"] }).trim();
const docker = (...args) => execFileSync("docker", args,
  { cwd: root, encoding: "utf8", timeout: 30000 }).trim();
const latencies = [];
let recordLatency = false;
const summary = { project, nmt, starts, duration, startMs: [], containers: [], samples: 0 };
mkdirSync(output, { recursive: true });

async function http(path, { method = "GET", ticket, body, timeout = 20000 } = {}) {
  const start = performance.now();
  const response = await fetch(base + path, {
    method,
    signal: AbortSignal.timeout(timeout),
    headers: {
      ...(ticket && { Authorization: `Bearer ${ticket.token}` }),
      ...(body && { "Content-Type": "application/json" }),
    },
    body: body && JSON.stringify(body),
  });
  const payload = await response.json().catch(() => null);
  if (recordLatency && response.ok && path.startsWith("/api/")) latencies.push(performance.now() - start);
  return { status: response.status, payload, retryAfter: response.headers.get("Retry-After") };
}

async function waitHealth(path, expected, timeout = 240000) {
  const deadline = performance.now() + timeout;
  while (performance.now() < deadline) {
    const response = await http(path, { timeout: 10000 }).catch(() => null);
    if (response?.status === expected) return;
    await sleep(500);
  }
  throw new Error(`${path} did not return ${expected}`);
}

async function api(method, path, expected, ticket, body) {
  const result = await http(`/api/demo${path}`, { method, ticket, body });
  assert.equal(result.status, expected, `${method} ${path} (code: ${result.payload?.code || "none"})`);
  if (expected === 429) assert.ok(Number(result.retryAfter) > 0);
  return result.payload;
}

const startSession = () => api("POST", "/sessions", 201, undefined, { perspective: "CIUDADANO" });
const claimInput = { template: "LUMINARIA", location: "SUR" };
const changePerspective = (ticket, perspective) =>
  api("PUT", "/session/perspective", 200, ticket, { perspective });
const jwtTime = (ticket) => Date.parse(ticket.tokenExpiresAt);
const sessionTime = (ticket) => Date.parse(ticket.expiresAt);
const postgres = (sql) => compose("exec", "-T", "db", "psql", "-U", "cityfix_owner",
  "-d", "cityfix_demo_compose", "-v", "ON_ERROR_STOP=1", "-Atc", sql);

async function businessChecks(tickets) {
  const isolatedClaim = await api("POST", "/claims", 201, tickets[0], claimInput);
  const path = `/claims/${isolatedClaim.id}`;
  await api("GET", path, 404, tickets[1]);
  tickets[0] = await changePerspective(tickets[0], "OPERADOR");
  const payload = { version: isolatedClaim.version, status: "EN_PROCESO", observation: "REVISION" };
  const updates = await Promise.all([1, 2].map(() => http(`/api/demo${path}/status`, {
    method: "PUT", ticket: tickets[0], body: payload,
  })));
  assert.deepEqual(updates.map(({ status }) => status).sort(), [200, 409]);
  const detail = await api("GET", path, 200, tickets[0]);
  assert.equal(detail.history.filter(({ status }) => status === "EN_PROCESO").length, 1);
  tickets[0] = await changePerspective(tickets[0], "CIUDADANO");
  const workspace = await api("GET", "/workspace", 200, tickets[0]);
  const notifications = workspace.notifications.filter(({ claimId }) => claimId === isolatedClaim.id);
  assert.equal(notifications.length, 1);
  await api("PUT", `/notifications/${notifications[0].id}/read`, 204, tickets[0]);
  for (let index = 1; index < 10; index += 1) {
    await api("POST", "/claims", 201, tickets[0], claimInput);
  }
  await api("POST", "/claims", 429, tickets[0], claimInput);
  summary.business = "concurrent admission, isolation, optimistic locking, notifications and claim quota passed";
}

async function sustain() {
  recordLatency = true;
  const end = performance.now() + duration * 1000;
  let tickets = await Promise.all(Array.from({ length: 5 }, startSession));
  await api("POST", "/sessions", 429, undefined, { perspective: "CIUDADANO" });
  await businessChecks(tickets);
  let renewed = false;
  let expired = false;
  let replaceAfter = 0;
  while (performance.now() < end) {
    tickets = await Promise.all(tickets.map(async (ticket, index) => {
      if (!ticket) return Date.now() > replaceAfter ? startSession() : null;
      if (index === 4 && !expired && Date.now() > jwtTime(ticket) + 1000) {
        await api("GET", "/workspace", 401, ticket);
        expired = true;
        replaceAfter = sessionTime(ticket) + 1000;
        return null;
      }
      if (index === 4 && !expired && jwtTime(ticket) - Date.now() < 10000) return ticket;
      if (sessionTime(ticket) - Date.now() < 7000) {
        await api("DELETE", "/session", 204, ticket);
        return startSession();
      }
      if (jwtTime(ticket) - Date.now() < 10000) {
        const next = await api("POST", "/session/refresh", 200, ticket);
        if (!renewed) await api("GET", "/workspace", 401, ticket);
        renewed = true;
        ticket = next;
      }
      await api("GET", "/workspace", 200, ticket);
      return ticket;
    }));
    await sleep(6000);
  }
  recordLatency = false;
  assert.ok(renewed && expired, "Missing JWT rotation or expiry coverage");
  summary.jwt = { renewed, expired };
  const cleanupDeadline = performance.now() + 60000;
  while (performance.now() < cleanupDeadline) {
    if (postgres(`SELECT (SELECT count(*) FROM cityfix_demo.sessions) +
      (SELECT count(*) FROM cityfix_demo.claims) + (SELECT count(*) FROM cityfix_demo.notifications) +
      (SELECT count(*) FROM cityfix_demo.history)`) === "0") {
      summary.cleanup = "passed";
      return;
    }
    await sleep(2000);
  }
  throw new Error("Sessions or child rows remained after expiry and cleanup");
}

function collect(id) {
  const snapshot = docker("exec", id, "sh", "-ec",
    "cat /sys/fs/cgroup/memory.current /sys/fs/cgroup/memory.peak; "
    + "cat /sys/fs/cgroup/memory.events /sys/fs/cgroup/cpu.stat; grep -E '^Vm(RSS|HWM):' /proc/1/status");
  const lines = snapshot.split("\n");
  const sample = Object.fromEntries(lines.slice(2).map((line) => {
    const [key, value] = line.trim().split(/\s+/);
    return [key.replace(/:$/, ""), Number(value)];
  }));
  sample.memoryCurrent = Number(lines[0]);
  sample.memoryPeak = Number(lines[1]);
  summary.samples += 1;
  appendFileSync(`${output}/resources.ndjson`, JSON.stringify({ at: new Date(), id, ...sample }) + "\n");
  return sample;
}

const liveness = "/actuator/health/liveness";
const readiness = "/actuator/health/readiness";

try {
  compose("build", "--pull", "backend");
  compose("up", "-d", "--wait", "db");
  for (let run = 1; run <= starts; run += 1) {
    const beginning = performance.now();
    compose("up", "-d", "--no-deps", "--force-recreate", "backend");
    const id = compose("ps", "-a", "-q", "backend");
    let finalSample;
    let sampleFailure;
    let sampler;
    try {
      await waitHealth(readiness, 200);
      summary.startMs.push(Math.round(performance.now() - beginning));
      finalSample = collect(id);
      if (run === starts) {
        sampler = setInterval(() => {
          try { finalSample = collect(id); } catch { sampleFailure = true; }
        }, 5000);
        await sustain();
        compose("stop", "db");
        await waitHealth(readiness, 503, 60000);
        await waitHealth(liveness, 200, 15000);
        compose("start", "db");
        await waitHealth(readiness, 200, 90000);
        const recovered = await startSession();
        await api("GET", "/workspace", 200, recovered);
        await api("DELETE", "/session", 204, recovered);
        summary.recovery = "readiness down, liveness up, readiness and API recovered without restart";
      }
    } finally {
      clearInterval(sampler);
      try { finalSample = collect(id); } catch { sampleFailure = true; }
      compose("stop", "backend");
      const [state] = JSON.parse(docker("inspect", id));
      writeFileSync(`${output}/backend-${run}.log`, compose("logs", "--no-color", "backend") + "\n");
      summary.containers.push({
        run, oom: state.State.OOMKilled, restarts: state.RestartCount, exit: state.State.ExitCode,
        memoryLimit: state.HostConfig.Memory, cpuLimit: state.HostConfig.NanoCpus,
        resourceSampleFailed: Boolean(sampleFailure), ...finalSample,
      });
    }
  }
  latencies.sort((first, second) => first - second);
  summary.apiP95Ms = latencies[Math.ceil(latencies.length * 0.95) - 1];
  summary.successfulApiSamples = latencies.length;
  summary.peakMiB = Math.max(...summary.containers.map(({ memoryPeak }) => memoryPeak)) / 1048576;
  assert.ok(summary.peakMiB < 430, "Peak cgroup memory exceeded 430 MiB");
  assert.ok(summary.apiP95Ms <= 2000, "Warm API p95 exceeded 2 seconds");
  assert.ok(summary.containers.every((item) => item.memoryLimit === 536870912 && item.cpuLimit === 100000000
    && !item.oom && item.oom_kill === 0 && item.restarts === 0 && !item.resourceSampleFailed
    && [0, 143].includes(item.exit)), "Incorrect limits, OOM, unexpected restart or missing sample");
  summary.result = "passed";
} catch (error) {
  summary.result = "failed";
  summary.error = error.message;
  process.exitCode = 1;
} finally {
  // Keep the dedicated volume for inspection.
  try { compose("down"); } finally {
    writeFileSync(`${output}/summary.json`, JSON.stringify(summary, null, 2) + "\n");
    console.log(`${summary.result}: ${output}/summary.json`);
  }
}
