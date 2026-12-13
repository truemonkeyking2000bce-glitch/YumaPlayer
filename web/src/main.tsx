/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */
import { render } from "preact";
import { App } from "./app";
import { loadLibrary } from "./lib/library";
import { loadMods } from "./mods/store";
import "./styles.css";

void Promise.all([loadLibrary(), loadMods()]).catch((e) => console.error("Startup failed", e));
render(<App />, document.getElementById("app")!);

if ("serviceWorker" in navigator && import.meta.env.PROD) {
  window.addEventListener("load", () => { void navigator.serviceWorker.register("./sw.js").catch(() => undefined); });
}
