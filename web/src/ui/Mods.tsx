/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 *
 * Built-in styles and installed .yumamod packs. Packs made in the Android app work here as-is.
 */
import { useSignal } from "@preact/signals";
import { useRef } from "preact/hooks";
import { ModException, type ModError } from "../mods/pack";
import { activateBuiltIn, activatePack, activeMod, BUILT_IN_STYLES, deletePack, exportPack, installedPacks, installPack } from "../mods/store";
import { parseColor, type ModStyle } from "../mods/style";
import { Icon, IconButton } from "./common";

const ERROR_TEXT: Record<ModError | "TOO_MANY_PACKS", string> = {
  FILE_TOO_LARGE: "A file in the pack is too large (8 MB max).",
  UNSUPPORTED_FILE_TYPE: "The pack contains an unsupported file type.",
  IMAGE_INVALID: "An image in the pack can't be read or is larger than 4096 px.",
  PACK_TOO_MANY_FILES: "The pack has too many files (64 max).",
  PACK_UNSAFE_PATH: "The pack contains an unsafe file path.",
  PACK_DUPLICATE_FILES: "The pack contains duplicate files.",
  PACK_TOO_LARGE: "The pack is too large (20 MB max).",
  PACK_BAD_STYLE: "The pack's style.json is invalid.",
  PACK_BAD_MANIFEST: "The pack's manifest.json is invalid.",
  PACK_NO_MANIFEST: "This isn't a mod pack (no manifest.json).",
  PACK_NEEDS_NEWER_APP: "This pack needs a newer version of YumaPlayer.",
  PACK_BAD_ID: "The pack's id is invalid.",
  PACK_NO_STYLE: "The pack has no style.json.",
  PACK_NOT_A_ZIP: "This file isn't a .yumamod pack.",
  TOO_MANY_PACKS: "You have 40 packs installed. Delete one first.",
};

function messageFor(e: unknown): string {
  if (e instanceof ModException) return ERROR_TEXT[e.error];
  if (e instanceof Error && e.message === "TOO_MANY_PACKS") return ERROR_TEXT.TOO_MANY_PACKS;
  return "Couldn't install the pack.";
}

function Swatch({ style }: { style: ModStyle }) {
  const bg = style.lyrics.background;
  const colors = bg.colors.map((c) => parseColor(c)).filter(Boolean) as string[];
  const background = colors.length > 1 ? `linear-gradient(135deg, ${colors.join(", ")})` : colors[0] ?? "var(--surface-high)";
  return (
    <span class="swatch" style={{ background }}>
      <span style={{ color: parseColor(style.lyrics.activeColor) ?? "var(--on-surface)", textShadow: style.lyrics.glowColor ? `0 0 8px ${parseColor(style.lyrics.glowColor)}` : undefined }}>Aa</span>
    </span>
  );
}

async function download(id: string, name: string) {
  const blob = await exportPack(id);
  if (!blob) return;
  const a = document.createElement("a");
  a.href = URL.createObjectURL(blob);
  a.download = `${name || id}.yumamod`;
  a.click();
  setTimeout(() => URL.revokeObjectURL(a.href), 1000);
}

export function Mods() {
  const input = useRef<HTMLInputElement>(null);
  const message = useSignal<{ text: string; error: boolean } | null>(null);
  const mod = activeMod.value;

  const onPick = async (e: Event) => {
    const file = (e.target as HTMLInputElement).files?.[0];
    (e.target as HTMLInputElement).value = "";
    if (!file) return;
    try {
      const pack = await installPack(file);
      message.value = { text: `Installed "${pack.manifest.name}".${pack.script ? " Its script is kept but not run." : ""}`, error: false };
    } catch (err) {
      message.value = { text: messageFor(err), error: true };
    }
  };

  return (
    <div class="page">
      <h1>Mods</h1>
      <p class="lead">Restyle lyrics and the playbar. <code>.yumamod</code> packs from the Android app work here too.</p>
      {message.value && <p class={`notice ${message.value.error ? "is-error" : ""}`} role="status">{message.value.text}</p>}

      <h2 class="group-title">Styles</h2>
      <div class="style-grid">
        {BUILT_IN_STYLES.map((s) => {
          const selected = s.name === "Default" ? mod.kind === "none" : mod.kind === "builtin" && mod.name === s.name;
          return (
            <button key={s.name} type="button" class={`style-tile ${selected ? "is-selected" : ""}`} aria-pressed={selected} onClick={() => activateBuiltIn(s.name)}>
              <Swatch style={s} /><span>{s.name}</span>
            </button>
          );
        })}
      </div>

      <div class="group-head">
        <h2 class="group-title">Installed packs</h2>
        <button type="button" class="btn-tonal" onClick={() => input.current?.click()}><Icon name="add" size={18} /> Import pack</button>
        <input ref={input} type="file" accept=".yumamod,application/zip" hidden onChange={onPick} />
      </div>
      {installedPacks.value.length === 0 ? <p class="hint">No packs yet.</p> : (
        <ul class="pack-list">
          {installedPacks.value.map((p) => {
            const selected = mod.kind === "pack" && mod.id === p.manifest.id;
            return (
              <li key={p.manifest.id} class={selected ? "is-selected" : ""}>
                <button type="button" class="list-row" aria-pressed={selected} onClick={() => activatePack(p.manifest.id)}>
                  <Swatch style={p.style} />
                  <span class="list-text">
                    <span class="list-title">{p.manifest.name} <small>v{p.manifest.version}</small></span>
                    <span class="list-sub">{[p.manifest.author && `by ${p.manifest.author}`, p.manifest.description].filter(Boolean).join(" · ")}</span>
                  </span>
                </button>
                <IconButton icon="download" label={`Export ${p.manifest.name}`} size={20} onClick={() => void download(p.manifest.id, p.manifest.name)} />
                <IconButton icon="trash" label={`Delete ${p.manifest.name}`} size={20} onClick={() => { if (confirm(`Delete "${p.manifest.name}"?`)) void deletePack(p.manifest.id); }} />
              </li>
            );
          })}
        </ul>
      )}
    </div>
  );
}
