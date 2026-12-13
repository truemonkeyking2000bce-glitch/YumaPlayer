/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 *
 * Scroll reveal, same policy as ScrollReveal.kt: nothing animates until the user scrolls, items
 * already on screen (or shown while loading) appear without animation, and each item reveals at
 * most once. Only transform and opacity change, so it stays on the compositor.
 */
import { useLayoutEffect, useRef } from "preact/hooks";
import { effectiveMotion } from "../state/settings";

let armed = false;
const revealed = new Set<string>();
const pending = new Map<Element, string>();
let observer: IntersectionObserver | null = null;
let staggerSlot = 0;
let staggerReset = 0;

function arm() {
  if (armed) return;
  armed = true;
  window.removeEventListener("wheel", arm);
  window.removeEventListener("touchmove", arm);
  window.removeEventListener("keydown", arm);
}
if (typeof window !== "undefined") {
  window.addEventListener("wheel", arm, { passive: true });
  window.addEventListener("touchmove", arm, { passive: true });
  window.addEventListener("keydown", arm, { passive: true });
}

function show(el: HTMLElement, animate: boolean) {
  if (!animate) { el.classList.remove("reveal-pending"); return; }
  // A small stagger for items entering together; capped so long lists never wait.
  const slot = Math.min(staggerSlot++, 4);
  clearTimeout(staggerReset);
  staggerReset = window.setTimeout(() => { staggerSlot = 0; }, 120);
  el.style.setProperty("--reveal-delay", `${slot * 40}ms`);
  el.classList.add("reveal-run");
  el.classList.remove("reveal-pending");
}

function getObserver(): IntersectionObserver {
  observer ??= new IntersectionObserver(
    (entries) => {
      for (const entry of entries) {
        if (!entry.isIntersecting) continue;
        const key = pending.get(entry.target);
        observer!.unobserve(entry.target);
        pending.delete(entry.target);
        if (key == null || revealed.has(key)) continue;
        revealed.add(key);
        show(entry.target as HTMLElement, armed && effectiveMotion.value !== "off");
      }
    },
    { rootMargin: "0px 0px -8% 0px", threshold: 0.01 },
  );
  return observer;
}

/** Attach to an element; [key] must be stable for the item (e.g. section id + item id). */
export function useReveal<T extends HTMLElement>(key: string) {
  const ref = useRef<T>(null);
  useLayoutEffect(() => {
    const el = ref.current;
    if (!el || revealed.has(key) || effectiveMotion.value === "off") return;
    // Not armed yet: whatever is on screen right now appears as-is and is never replayed.
    if (!armed) {
      const rect = el.getBoundingClientRect();
      if (rect.top < window.innerHeight && rect.bottom > 0 && rect.left < window.innerWidth && rect.right > 0) { revealed.add(key); return; }
    }
    el.classList.add("reveal-pending");
    pending.set(el, key);
    getObserver().observe(el);
    return () => {
      if (pending.delete(el)) observer?.unobserve(el);
      el.classList.remove("reveal-pending");
    };
  }, [key]);
  return ref;
}

/** For tests. */
export function resetRevealState(isArmed = false) {
  armed = isArmed;
  revealed.clear();
  pending.clear();
}
