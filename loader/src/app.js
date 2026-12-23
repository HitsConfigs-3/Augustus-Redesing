const INTRO_HOLD_MS = 1900;
const SLIDE_HEIGHT = 292;
const POLL_INTERVAL_MS = 90;

const params = new URLSearchParams(window.location.search);

const rootEl = document.getElementById("loader-root");
const trackEl = document.getElementById("slide-track");
const statusTextEl = document.getElementById("status-text");
const statusPercentEl = document.getElementById("status-percent");
const statusDetailEl = document.getElementById("status-detail");
const progressTrackEl = document.getElementById("progress-track");
const progressFillEl = document.getElementById("progress-fill");
const closeHintEl = document.getElementById("close-hint");
const dotEls = Array.from(document.querySelectorAll("#dot-progress .dot"));

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

const state = {
  closing: false,
  creditsStarted: false,
  done: false,
  error: null,
  startedAt: 0,
  pollTimer: null,
  creditsTimer: null,
  statusTimer: null,
  demoRaf: null,
  tag: null,
};

let statusView = {
  text: "Iniciando interfaz...",
  done: false,
  error: false,
};

function getTauriCore() {
  const core = window.__TAURI__?.core;
  if (!core || params.has("demo")) return null;
  return core;
}

function getTauriWindow() {
  const current = window.__TAURI__?.window?.getCurrentWindow;
  if (!current) return null;
  try {
    return current();
  } catch (_) {
    return null;
  }
}

function clamp(value, min, max) {
  return Math.min(max, Math.max(min, value));
}

async function closeLoader() {
  if (state.closing) return;
  state.closing = true;
  clearTimeout(state.pollTimer);
  clearTimeout(state.creditsTimer);
  clearTimeout(state.statusTimer);
  if (state.demoRaf) cancelAnimationFrame(state.demoRaf);
  rootEl.classList.add("is-closing");

  await sleep(220);

  const tauriWindow = getTauriWindow();
  if (tauriWindow) {
    try {
      await tauriWindow.close();
      return;
    } catch (_) {
      // Fallback below.
    }
  }

  const core = getTauriCore();
  if (core) {
    try {
      await core.invoke("close_loader");
      return;
    } catch (_) {
      // Fallback below.
    }
  }

  window.close();
}

function goToSlide(index) {
  trackEl.style.top = `-${index * SLIDE_HEIGHT}px`;
  rootEl.classList.toggle("slide-1", index === 1);
  rootEl.classList.toggle("slide-2", index === 2);
}

async function runCreditsSequence() {
  if (state.creditsStarted || state.closing) return;
  state.creditsStarted = true;
  clearTimeout(state.pollTimer);

  await sleep(750);
  if (state.closing) return;

  goToSlide(1);
  await sleep(2300);
  if (state.closing) return;

  goToSlide(2);
  await sleep(3500);
  if (state.closing) return;

  await closeLoader();
}

function setDots(step, allCompleted = false) {
  const activeIndex = clamp(step, 0, dotEls.length - 1);
  dotEls.forEach((dot, index) => {
    dot.classList.toggle("completed", allCompleted || index < activeIndex);
    dot.classList.toggle("active", !allCompleted && index === activeIndex);
  });
}

function setStatusText(text, { done = false, error = false } = {}) {
  if (!text) return;
  if (text === statusView.text && done === statusView.done && error === statusView.error) {
    return;
  }
  statusView = { text, done, error };
  statusTextEl.classList.add("is-swapping");
  clearTimeout(state.statusTimer);
  state.statusTimer = setTimeout(() => {
    statusTextEl.textContent = text;
    statusTextEl.classList.toggle("is-done", done);
    statusTextEl.classList.toggle("is-error", error);
    statusTextEl.classList.remove("is-swapping");
  }, 140);
}

function setProgress(progress) {
  const value = clamp(Number(progress) || 0, 0, 1);
  const percent = Math.round(value * 100);
  progressFillEl.style.width = `${value * 100}%`;
  progressTrackEl.setAttribute("aria-valuenow", String(percent));
  statusPercentEl.textContent = `${percent}%`;
}

function finishAndRunCredits() {
  if (state.done) return;
  state.done = true;
  state.error = null;
  const elapsed = performance.now() - state.startedAt;
  const hold = clamp(1600 - elapsed, 650, 1600);
  clearTimeout(state.creditsTimer);
  state.creditsTimer = setTimeout(() => {
    if (!state.closing) runCreditsSequence();
  }, hold);
}

function handleError(next) {
  state.error = next.error || next.detail || "Error desconocido";
  state.done = false;
  clearTimeout(state.pollTimer);
  clearTimeout(state.creditsTimer);
  if (state.demoRaf) {
    cancelAnimationFrame(state.demoRaf);
    state.demoRaf = null;
  }

  rootEl.classList.add("is-error");
  rootEl.classList.remove("is-done");
  setStatusText(next.title || "No se pudo iniciar", { done: false, error: true });
  statusDetailEl.textContent = next.detail || state.error;
  statusPercentEl.textContent = "!";
  progressFillEl.style.width = "100%";
  progressTrackEl.setAttribute("aria-valuenow", "100");
  setDots(Number(next.step) || 0, false);
  closeHintEl.textContent = "Click para reintentar · ESC para cerrar";
}

function applyState(next) {
  if (!next || state.closing) return;
  if (next.tag) state.tag = next.tag;
  if (next.error) {
    handleError(next);
    return;
  }
  if (state.error) return;

  const progress = clamp(Number(next.progress) || 0, 0, 1);
  rootEl.classList.remove("is-error");
  rootEl.classList.toggle("is-done", Boolean(next.done));

  setProgress(progress);
  if (next.title) {
    setStatusText(next.title, { done: Boolean(next.done), error: false });
  }
  if (typeof next.detail === "string" && next.detail) {
    statusDetailEl.textContent = next.detail;
  }

  if (next.done) {
    setDots(4, true);
    finishAndRunCredits();
  } else {
    setDots(Number(next.step) || 0, false);
  }
}

function schedulePoll() {
  clearTimeout(state.pollTimer);
  state.pollTimer = setTimeout(async () => {
    if (state.closing || state.done || state.error) return;
    const core = getTauriCore();
    if (!core) return;
    try {
      const next = await core.invoke("get_loader_state");
      if (next) applyState(next);
    } catch (_) {
      // A transient polling error should not abort the loader.
    }
    if (!state.closing && !state.done && !state.error) schedulePoll();
  }, POLL_INTERVAL_MS);
}

async function startLoader() {
  state.startedAt = performance.now();
  state.done = false;
  state.error = null;

  const core = getTauriCore();
  if (!core) {
    runDemo();
    return;
  }

  try {
    await core.invoke("start_loader");
    if (!state.done && !state.error) schedulePoll();
  } catch (error) {
    applyState({
      phase: "error",
      step: 0,
      title: "No se pudo iniciar",
      detail: "No se pudo conectar con el loader. Vuelve a intentarlo.",
      progress: 0,
      done: false,
      error: String(error || "invoke failed"),
    });
  }
}

async function retryLoader() {
  if (state.closing) return;
  clearTimeout(state.pollTimer);
  clearTimeout(state.creditsTimer);
  clearTimeout(state.statusTimer);
  if (state.demoRaf) {
    cancelAnimationFrame(state.demoRaf);
    state.demoRaf = null;
  }

  state.error = null;
  state.done = false;
  state.creditsStarted = false;

  rootEl.classList.remove("is-error", "is-done");
  closeHintEl.textContent = "Click o ESC para cerrar";
  setProgress(0.02);
  setDots(0, false);
  setStatusText("Reintentando...", { done: false, error: false });
  statusDetailEl.textContent = "Preparando el entorno";

  await sleep(220);
  if (!state.closing) startLoader();
}

function runDemo() {
  const started = performance.now();
  const total = 7000;

  const tick = (now) => {
    if (state.closing || state.error) return;
    const t = Math.min(now - started, total);
    let phase;

    if (t < 360) {
      phase = {
        step: 0,
        phase: "checking",
        title: "Buscando actualizaciones",
        detail: "Conectando con GitHub",
        progress: 0.03 + (t / 360) * 0.01,
      };
    } else if (t < 3000) {
      const k = (t - 360) / 2640;
      phase = {
        step: 1,
        phase: "download",
        title: "Descargando cliente v3.1.0",
        detail: `${(302.4 * k).toFixed(1)} / 302.4 MB · 8.4 MB/s`,
        progress: 0.06 + 0.6 * k,
      };
    } else if (t < 3500) {
      const k = (t - 3000) / 500;
      phase = {
        step: 1,
        phase: "verifying",
        title: "Verificando integridad",
        detail: "SHA-256 del cliente",
        progress: 0.67 + 0.07 * k,
      };
    } else if (t < 3850) {
      phase = {
        step: 1,
        phase: "client",
        title: "Cliente actualizado",
        detail: "v3.1.0 · listo",
        progress: 0.74,
      };
    } else if (t < 5000) {
      const k = (t - 3850) / 1150;
      phase = {
        step: 2,
        phase: "java",
        title: "Instalando Java 8",
        detail: `${(38.3 * k).toFixed(1)} / 38.3 MB · 6.1 MB/s`,
        progress: 0.78 + 0.12 * k,
      };
    } else if (t < 5550) {
      phase = {
        step: 2,
        phase: "java",
        title: "Instalando Java 8",
        detail: "Extrayendo Temurin 8",
        progress: 0.92,
      };
    } else if (t < 5750) {
      phase = {
        step: 2,
        phase: "java",
        title: "Java 8 listo",
        detail: "OpenJDK8U-jre_x64_windows_hotspot_8u514b01.zip · 64-bit",
        progress: 0.93,
      };
    } else if (t < 6300) {
      phase = {
        step: 3,
        phase: "natives",
        title: "Extrayendo nativos",
        detail: "LWJGL · OpenAL · JInput",
        progress: 0.96,
      };
    } else if (t < total) {
      phase = {
        step: 4,
        phase: "launching",
        title: "Iniciando Augustus Redesing",
        detail: "Minecraft 1.8.9 · Java 8",
        progress: 0.99,
      };
    } else {
      phase = {
        step: 4,
        phase: "done",
        title: "Listo",
        detail: "v3.1.0 · Minecraft 1.8.9",
        progress: 1,
        done: true,
      };
    }

    applyState({
      phase: phase.phase,
      step: phase.step,
      title: phase.title,
      detail: phase.detail,
      progress: phase.progress,
      done: Boolean(phase.done),
      error: null,
      tag: "v3.1.0",
    });

    if (!phase.done) {
      state.demoRaf = requestAnimationFrame(tick);
    } else {
      state.demoRaf = null;
    }
  };

  state.demoRaf = requestAnimationFrame(tick);
}

function startSequence() {
  setTimeout(() => {
    if (state.closing) return;
    rootEl.classList.add("is-ready");
    setTimeout(() => {
      if (!state.closing) startLoader();
    }, 240);
  }, INTRO_HOLD_MS);
}

rootEl.addEventListener("click", () => {
  if (state.error) {
    retryLoader();
    return;
  }
  closeLoader();
});

window.addEventListener("keydown", (event) => {
  if (event.key === "Escape") {
    closeLoader();
  }
});

document.addEventListener("contextmenu", (event) => event.preventDefault());

window.addEventListener("load", () => {
  rootEl.focus({ preventScroll: true });
});

startSequence();
