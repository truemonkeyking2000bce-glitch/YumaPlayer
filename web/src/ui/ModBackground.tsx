/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 *
 * Draws a style's BackgroundSpec: solid, gradient, image or GIF with a readability scrim.
 * GIFs only animate while animations are allowed and the page is visible.
 */
import { useComputed, useSignal, useSignalEffect } from "@preact/signals";
import { activeAssets } from "../mods/store";
import { parseColor, type BackgroundSpec } from "../mods/style";
import { effectiveMotion } from "../state/settings";
import { ModImage } from "./common";

export function useAnimationAllowed() {
  const visible = useSignal(typeof document === "undefined" || document.visibilityState === "visible");
  useSignalEffect(() => {
    const onChange = () => { visible.value = document.visibilityState === "visible"; };
    document.addEventListener("visibilitychange", onChange);
    return () => document.removeEventListener("visibilitychange", onChange);
  });
  return useComputed(() => visible.value && effectiveMotion.value !== "off");
}

export function ModBackground({ spec }: { spec: BackgroundSpec }) {
  const animate = useAnimationAllowed();
  if (spec.type === "none") return null;
  if (spec.type === "solid") return <div class="mod-bg" style={{ background: parseColor(spec.colors[0]) ?? undefined }} />;
  if (spec.type === "gradient") {
    const stops = spec.colors.map((c) => parseColor(c)).filter(Boolean).join(", ");
    return <div class="mod-bg" style={{ background: `linear-gradient(160deg, ${stops})` }} />;
  }
  const src = activeAssets.value(spec.asset);
  if (!src) return null;
  return (
    <div class="mod-bg">
      <ModImage src={src} animate={spec.type === "gif" && animate.value} class="mod-bg-media" />
      <div class="mod-bg-scrim" style={{ opacity: spec.dim }} />
    </div>
  );
}
