/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */
import type { ComponentChildren } from "preact";
import {
  accent, animationLevel, blurInactiveLyrics, DEFAULT_ACCENT, forYouBubble, homeLayout, systemReducedMotion, themeMode,
  type AnimationLevel, type HomeSectionId, type ThemeMode,
} from "../state/settings";
import { IconButton } from "./common";

const SECTION_NAMES: Record<HomeSectionId, string> = {
  continue: "Continue listening", forYou: "For you", recent: "Recently added", albums: "Albums", artists: "Artists", mostPlayed: "On repeat",
};

function Segmented<T extends string>({ label, value, options, onChange }: { label: string; value: T; options: [T, string][]; onChange: (v: T) => void }) {
  return (
    <div class="segmented" role="radiogroup" aria-label={label}>
      {options.map(([v, text]) => (
        <button key={v} type="button" role="radio" aria-checked={value === v} class={value === v ? "is-selected" : ""} onClick={() => onChange(v)}>{text}</button>
      ))}
    </div>
  );
}

function Toggle({ label, desc, checked, onChange }: { label: string; desc?: string; checked: boolean; onChange: (v: boolean) => void }) {
  return (
    <label class="pref">
      <span class="pref-text"><span class="pref-title">{label}</span>{desc && <span class="pref-desc">{desc}</span>}</span>
      <input type="checkbox" role="switch" class="switch" checked={checked} onChange={(e) => onChange((e.target as HTMLInputElement).checked)} />
    </label>
  );
}

function Group({ title, children }: { title: string; children: ComponentChildren }) {
  return <section class="pref-group"><h2 class="group-title">{title}</h2><div class="pref-card">{children}</div></section>;
}

function moveSection(i: number, delta: number) {
  const list = [...homeLayout.value];
  const j = i + delta;
  if (j < 0 || j >= list.length) return;
  [list[i], list[j]] = [list[j], list[i]];
  homeLayout.value = list;
}

export function Settings() {
  return (
    <div class="page">
      <h1>Settings</h1>

      <Group title="Look">
        <div class="pref is-stacked">
          <span class="pref-title">Theme</span>
          <Segmented<ThemeMode> label="Theme" value={themeMode.value} onChange={(v) => { themeMode.value = v; }}
            options={[["system", "System"], ["light", "Light"], ["dark", "Dark"], ["black", "Black"]]} />
        </div>
        <label class="pref">
          <span class="pref-text"><span class="pref-title">Accent colour</span><span class="pref-desc">{accent.value.toUpperCase()}</span></span>
          <span class="accent-pick">
            {accent.value !== DEFAULT_ACCENT && <button type="button" class="link-btn" onClick={() => { accent.value = DEFAULT_ACCENT; }}>Reset</button>}
            <input type="color" value={accent.value} onInput={(e) => { accent.value = (e.target as HTMLInputElement).value; }} aria-label="Accent colour" />
          </span>
        </label>
      </Group>

      <Group title="Motion">
        <div class="pref is-stacked">
          <span class="pref-title">Animations</span>
          <Segmented<AnimationLevel> label="Animations" value={animationLevel.value} onChange={(v) => { animationLevel.value = v; }}
            options={[["off", "Off"], ["subtle", "Subtle"], ["full", "Full"]]} />
          {systemReducedMotion.value && <span class="pref-desc">Your device asks for reduced motion, so animations are off.</span>}
        </div>
        <Toggle label="Blur inactive lyrics" desc="Only with Full animations. Mod styles can override this." checked={blurInactiveLyrics.value} onChange={(v) => { blurInactiveLyrics.value = v; }} />
      </Group>

      <Group title="Home">
        <Toggle label="Floating For you bubble" desc="Off shows For you as a row on Home instead." checked={forYouBubble.value} onChange={(v) => { forYouBubble.value = v; }} />
        <ul class="layout-list" aria-label="Home sections">
          {homeLayout.value.map((s, i) => (
            <li key={s.id}>
              <input type="checkbox" checked={s.visible} aria-label={`Show ${SECTION_NAMES[s.id]}`}
                onChange={(e) => { homeLayout.value = homeLayout.value.map((x) => (x.id === s.id ? { ...x, visible: (e.target as HTMLInputElement).checked } : x)); }} />
              <span class={s.visible ? "" : "is-muted"}>{SECTION_NAMES[s.id]}</span>
              <IconButton icon="up" label={`Move ${SECTION_NAMES[s.id]} up`} size={20} disabled={i === 0} onClick={() => moveSection(i, -1)} />
              <IconButton icon="down" label={`Move ${SECTION_NAMES[s.id]} down`} size={20} disabled={i === homeLayout.value.length - 1} onClick={() => moveSection(i, 1)} />
            </li>
          ))}
        </ul>
      </Group>

      <p class="hint about">YumaPlayer for the web. Your library, settings and mods are kept in this browser only.</p>
    </div>
  );
}
