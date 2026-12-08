const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const { chromium } = require(process.env.CITYFIX_PLAYWRIGHT_MODULE || "playwright");

const ui = process.env.CITYFIX_BROWSER_UI || "http://localhost:5173";
const api = process.env.CITYFIX_BROWSER_API || "http://localhost:8080";
const output = process.env.CITYFIX_BROWSER_OUTPUT || path.resolve(__dirname, "../../target/demo-browser");
const wait = { timeout: 12000 };
const claimTitle = "Sumidero obstruido";

async function checkWidth(page) {
  assert.equal(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth), true);
}

async function checkRecovery(browser) {
  const page = await browser.newPage();
  try {
    let reads = 0;
    await page.route("**/api/demo/config", (route) => {
      reads += 1;
      return reads === 1 ? route.abort("connectionfailed") : route.continue();
    });
    await page.goto(ui);
    const start = page.getByRole("button", { name: /^Ciudadano/ });
    await start.waitFor(wait);
    assert.equal(reads, 2, "A failed safe read is retried once");

    let admissions = 0;
    await page.route("**/api/demo/sessions", (route) => {
      admissions += 1;
      if (admissions === 1) return route.abort("connectionfailed");
      return route.fulfill({
        status: 429,
        json: { code: "RATE_LIMITED", error: "Límite de prueba" },
        headers: { "Access-Control-Allow-Origin": ui, "Access-Control-Expose-Headers": "Retry-After", "Retry-After": "8" },
      });
    });
    await start.click();
    await page.getByText("Verificá el resultado antes de repetir la acción.", { exact: false }).waitFor(wait);
    await start.click();
    await page.getByText("Tiempo de espera indicado: 8 s.", { exact: false }).waitFor(wait);
    assert.equal(admissions, 2, "Both admission requests require a click");
  } finally {
    await page.close();
  }
}

async function main() {
  fs.mkdirSync(output, { recursive: true });
  const browser = await chromium.launch({ headless: true, channel: process.env.CITYFIX_CHROMIUM_CHANNEL });
  const desktop = await browser.newContext({ viewport: { width: 1440, height: 900 } });
  const mobile = await browser.newContext({ viewport: { width: 390, height: 844 }, isMobile: true, hasTouch: true, deviceScaleFactor: 1 });
  const first = await desktop.newPage();
  const second = await mobile.newPage();
  const errors = [];
  const responses = [];
  for (const page of [first, second]) {
    page.on("pageerror", (error) => errors.push(error.message));
    page.on("response", (response) => {
      if (response.url().startsWith(api + "/api/")) {
        responses.push(`${response.request().method()} ${new URL(response.url()).pathname} ${response.status()}`);
      }
    });
    page.on("console", (message) => {
      if (message.type() === "error" && !message.text().includes("503")) errors.push(message.text());
    });
  }
  let refreshCount = 0;
  let latestSecondToken;
  second.on("response", async (response) => {
    if (response.ok() && /\/api\/demo\/(sessions|session\/refresh)$/.test(response.url())) {
      const body = await response.json();
      latestSecondToken = body.token;
      if (response.url().endsWith("refresh")) refreshCount += 1;
    }
  });
  try {
    await checkRecovery(browser);
    await Promise.all([first.goto(ui), second.goto(ui)]);
    await first.getByRole("heading", { name: "Probá CityFix. Seguí un reclamo." }).waitFor(wait);
    await second.getByRole("button", { name: /^Operador/ }).waitFor(wait);
    await first.screenshot({ path: path.join(output, "bienvenida-escritorio.png") });
    await second.screenshot({ path: path.join(output, "bienvenida-movil.png"), fullPage: true });
    await checkWidth(second);

    await first.getByRole("link", { name: "Explorar la comunidad" }).click();
    await first.getByRole("heading", { name: "Reclamos de la comunidad" }).waitFor(wait);
    await first.getByRole("heading", { name: "Bache en la calzada" }).waitFor(wait);
    await first.getByRole("link", { name: "Probar la demo" }).click();
    let release;
    const delayed = new Promise((resolve) => { release = resolve; });
    await first.route("**/api/demo/sessions", async (route) => {
      await delayed;
      await route.fulfill({ status: 503, json: { code: "DEMO_UNAVAILABLE", error: "Ingreso temporalmente pausado" },
        headers: { "Access-Control-Allow-Origin": ui } });
    }, { times: 1 });
    await first.getByRole("button", { name: /^Ciudadano/ }).click();
    await first.getByText("Preparando tu escenario…").waitFor(wait);
    release();
    await first.getByRole("alert").getByText("Ingreso temporalmente pausado").waitFor(wait);

    const [mobileAdmission] = await Promise.all([
      second.waitForResponse((response) => response.url().endsWith("/api/demo/sessions") && response.status() === 201),
      second.getByRole("button", { name: /^Operador/ }).click(),
    ]);
    const mobileInitialToken = (await mobileAdmission.json()).token;
    await second.getByRole("heading", { name: "Panel de operación" }).waitFor(wait);
    await first.getByRole("button", { name: /^Ciudadano/ }).click();
    await first.getByRole("heading", { name: "Panel ciudadano" }).waitFor(wait);
    await first.getByRole("button", { name: "Nuevo reclamo" }).click();
    const form = first.getByRole("heading", { name: "Nuevo reclamo de práctica" }).locator("..");
    assert.equal(await form.locator("input, textarea").count(), 0);
    await form.getByLabel("Tipo de problema").selectOption("SUMIDERO");
    await form.getByLabel("Ubicación de práctica").selectOption("SUR");
    const [created] = await Promise.all([
      first.waitForResponse((response) => response.url().endsWith("/api/demo/claims") && response.status() === 201),
      form.getByRole("button", { name: "Crear reclamo" }).click(),
    ]);
    const claim = await created.json();
    await first.getByRole("heading", { name: claimTitle }).waitFor(wait);
    assert.equal(await second.getByRole("heading", { name: claimTitle }).count(), 0);
    const foreign = await fetch(`${api}/api/demo/claims/${claim.id}`, {
      headers: { Authorization: `Bearer ${latestSecondToken || mobileInitialToken}` },
    });
    assert.equal(foreign.status, 404);

    await first.getByLabel("Perspectiva").selectOption("OPERADOR");
    await first.getByRole("heading", { name: "Panel de operación" }).waitFor(wait);
    await first.getByLabel("Categoría", { exact: true }).selectOption("Otros");
    await first.getByRole("button", { name: `Ver detalle de ${claimTitle}` }).click();
    let detail = first.getByRole("dialog", { name: claimTitle });
    await detail.getByLabel("Nuevo estado").selectOption("EN_PROCESO");
    await detail.getByLabel("Observación").selectOption("REVISION");
    await detail.getByRole("button", { name: "Guardar estado" }).click();
    await detail.getByText("Pendiente → En Proceso").waitFor(wait);
    await detail.getByRole("button", { name: "Cerrar", exact: true }).click();
    await first.getByLabel("Perspectiva").selectOption("CIUDADANO");
    await first.getByRole("heading", { name: "Panel ciudadano" }).waitFor(wait);
    await first.getByRole("button", { name: /^Notificaciones/ }).click();
    const notification = first.getByRole("listitem").filter({ hasText: claimTitle });
    await notification.getByText("Nuevo estado: En Proceso").waitFor(wait);
    await notification.getByRole("button", { name: "Ver reclamo" }).click();
    detail = first.getByRole("dialog", { name: claimTitle });
    await detail.getByRole("heading", { name: "Historial" }).waitFor(wait);
    await detail.getByText("Se programó una revisión del caso.", { exact: false }).waitFor(wait);
    await detail.getByLabel("Comentario predefinido").selectOption("GRACIAS");
    await detail.getByRole("button", { name: "Comentar" }).click();
    await detail.getByRole("paragraph").filter({ hasText: "Gracias por avisar." }).waitFor(wait);
    await detail.getByRole("button", { name: "Cerrar", exact: true }).click();
    await first.screenshot({ path: path.join(output, "notificaciones-escritorio.png") });

    const [adminResponse] = await Promise.all([
      first.waitForResponse((response) => response.url().endsWith("/session/perspective") && response.status() === 200),
      first.getByLabel("Perspectiva").selectOption("ADMIN"),
    ]);
    const adminToken = (await adminResponse.json()).token;
    await first.getByRole("heading", { name: "Panel de administración" }).waitFor(wait);
    await first.getByRole("button", { name: "Usuarios", exact: true }).click();
    await first.getByText("Luz Demo").waitFor(wait);
    await first.getByRole("button", { name: "Categorías", exact: true }).click();
    await first.getByRole("button", { name: "Pausar Otros" }).click();
    await first.getByRole("button", { name: "Activar Otros" }).waitFor(wait);
    const forbidden = await fetch(`${api}/api/users`, { headers: { Authorization: `Bearer ${adminToken}` } });
    assert.equal(forbidden.status, 403);
    assert.deepEqual(await first.evaluate(() => [localStorage.getItem("token"), sessionStorage.length]), [null, 0]);
    assert.deepEqual(await desktop.cookies(), []);

    await first.getByRole("button", { name: "Reiniciar", exact: true }).click();
    await first.getByRole("button", { name: "Reiniciar escenario" }).click();
    await first.getByText("Recuperaste el escenario inicial.").waitFor(wait);
    await first.getByRole("heading", { name: "Panel de administración" }).waitFor(wait);
    assert.equal(await first.getByRole("heading", { name: claimTitle }).count(), 0);
    await first.getByRole("button", { name: "Categorías", exact: true }).click();
    await first.getByRole("button", { name: "Pausar Otros" }).waitFor(wait);
    await first.getByRole("button", { name: "Finalizar", exact: true }).click();
    await first.getByRole("button", { name: "Finalizar sesión" }).click();
    await first.getByText("Finalizaste la sesión de demostración.").waitFor(wait);
    await first.goto(ui + "/admin/users");
    await first.getByRole("button", { name: /^Administrador/ }).waitFor(wait);
    assert.equal(await first.getByRole("heading", { name: "Usuarios ficticios" }).count(), 0);
    assert.equal(await first.getByRole("link", { name: "Iniciar sesión" }).count(), 0);

    await second.getByRole("heading", { name: "Panel de operación" }).waitFor(wait);
    await checkWidth(second);
    await second.screenshot({ path: path.join(output, "operacion-movil.png"), fullPage: true });
    await second.getByText("La sesión de demostración venció.", { exact: false }).waitFor({ timeout: 65000 });
    const expired = await fetch(`${api}/api/demo/workspace`, {
      headers: { Authorization: `Bearer ${latestSecondToken || mobileInitialToken}` },
    });
    assert.equal(expired.status, 401);
    assert.ok(refreshCount > 0, "La sesión del navegador debe renovar el JWT antes del vencimiento");
    assert.deepEqual(errors, []);
    console.log("Chromium: roles, reclamo, transición, historial, notificación, comentarios, administración, aislamiento, reset, cierre, renovación, vencimiento, carga y error verificados.");
  } catch (error) {
    console.error(responses.slice(-22).join("\n"));
    await first.screenshot({ path: path.join(output, "fallo-escritorio.png") }).catch(() => {});
    throw error;
  } finally {
    await browser.close();
  }
}

main().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});
