/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */
import { useSignal, useSignalEffect } from "@preact/signals";
import { useEffect, useRef } from "preact/hooks";
import { importFiles } from "./lib/library";
import { current } from "./player/player";
import { accent, effectiveMotion, forYouBubble, themeMode } from "./state/settings";
import { Icon, type IconName } from "./ui/common";
import { ForYouBubble } from "./ui/ForYou";
import { Home } from "./ui/Home";
import { Library } from "./ui/Library";
import { Mods } from "./ui/Mods";
import { NowPlaying } from "./ui/NowPlaying";
import { MiniPlayer } from "./ui/Playbar";
import { Settings } from "./ui/Settings";

type Tab = "home" | "library" | "mods" | "settings";
const TABS: [Tab, string, IconName][] = [["home", "Home", "home"], ["library", "Library", "library"], ["mods", "Mods", "mods"], ["settings", "Settings", "settings"]];
const tabFromHash = (): Tab => (TABS.find(([t]) => `#${t}` === location.hash)?.[0] ?? "home");

/** Applies theme, accent and motion level to <html> so CSS can follow them. */
function useDocumentTheme() {
  useSignalEffect(() => {
    const root = document.documentElement;
    const mode = themeMode.value;
    const dark = mode === "dark" || mode === "black" || (mode === "system" && matchMedia("(prefers-color-scheme: dark)").matches);
    root.dataset.theme = mode === "black" ? "black" : dark ? "dark" : "light";
    root.dataset.motion = effectiveMotion.value;
    root.style.setProperty("--accent", accent.value);
    document.querySelector('meta[name="theme-color"]')?.setAttribute("content", dark ? "#121016" : "#faf8ff");
  });
  useEffect(() => {
    const q = matchMedia("(prefers-color-scheme: dark)");
    const onChange = () => { if (themeMode.peek() === "system") themeMode.value = "system"; document.documentElement.dataset.theme = q.matches ? "dark" : "light"; };
    q.addEventListener("change", onChange);
    return () => q.removeEventListener("change", onChange);
  }, []);
}

export function App() {
  const tab = useSignal<Tab>(tabFromHash());
  const playerOpen = useSignal(false);
  const dragging = useSignal(false);
  const fileInput = useRef<HTMLInputElement>(null);
  useDocumentTheme();

  useEffect(() => {
    const onHash = () => { tab.value = tabFromHash(); };
    window.addEventListener("hashchange", onHash);
    // Drag and drop anywhere imports music.
    let depth = 0;
    const hasFiles = (e: DragEvent) => e.dataTransfer?.types.includes("Files") ?? false;
    const enter = (e: DragEvent) => { if (hasFiles(e)) { depth++; dragging.value = true; e.preventDefault(); } };
    const over = (e: DragEvent) => { if (hasFiles(e)) e.preventDefault(); };
    const leave = () => { depth = Math.max(0, depth - 1); if (depth === 0) dragging.value = false; };
    const drop = (e: DragEvent) => {
      if (!hasFiles(e)) return;
      e.preventDefault(); depth = 0; dragging.value = false;
      void importFiles([...(e.dataTransfer?.files ?? [])]);
    };
    window.addEventListener("dragenter", enter); window.addEventListener("dragover", over);
    window.addEventListener("dragleave", leave); window.addEventListener("drop", drop);
    return () => {
      window.removeEventListener("hashchange", onHash);
      window.removeEventListener("dragenter", enter); window.removeEventListener("dragover", over);
      window.removeEventListener("dragleave", leave); window.removeEventListener("drop", drop);
    };
  }, []);

  const openImport = () => fileInput.current?.click();
  const go = (t: Tab) => { location.hash = t; window.scrollTo({ top: 0 }); };

  return (
    <div class={`app ${current.value ? "has-player" : ""}`}>
      <header class="top-bar">
        <span class="brand">Yuma<span>Player</span></span>
      </header>
      <main class="content" inert={playerOpen.value}>
        {tab.value === "home" && <Home onImport={openImport} />}
        {tab.value === "library" && <Library onImport={openImport} />}
        {tab.value === "mods" && <Mods />}
        {tab.value === "settings" && <Settings />}
      </main>
      {forYouBubble.value && tab.value === "home" && !playerOpen.value && <ForYouBubble />}
      <div class="bottom-dock" inert={playerOpen.value}>
        <MiniPlayer onOpen={() => { playerOpen.value = true; }} />
        <nav class="nav-bar" aria-label="Main">
          {TABS.map(([t, label, icon]) => (
            <button key={t} type="button" class={tab.value === t ? "is-active" : ""} aria-current={tab.value === t ? "page" : undefined} onClick={() => go(t)}>
              <span class="nav-pill"><Icon name={icon} size={22} /></span><span>{label}</span>
            </button>
          ))}
        </nav>
      </div>
      <NowPlaying open={playerOpen.value} onClose={() => { playerOpen.value = false; }} />
      <input ref={fileInput} type="file" multiple hidden accept="audio/*,.mp3,.m4a,.aac,.flac,.ogg,.opus,.wav,.lrc"
        onChange={(e) => { const el = e.target as HTMLInputElement; void importFiles([...(el.files ?? [])]); el.value = ""; }} />
      {dragging.value && <div class="drop-overlay"><Icon name="add" size={40} /><p>Drop songs (and .lrc files) to add them</p></div>}
    </div>
  );
}
