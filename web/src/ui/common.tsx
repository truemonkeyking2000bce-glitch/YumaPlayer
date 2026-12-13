/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */
import type { ButtonHTMLAttributes } from "preact";
import { useEffect, useRef, useState } from "preact/hooks";
import { coverUrl, type Track } from "../lib/library";

const PATHS = {
  play: "M8 5.14v13.72a1 1 0 0 0 1.5.86l11-6.86a1 1 0 0 0 0-1.72l-11-6.86A1 1 0 0 0 8 5.14Z",
  pause: "M7 4h3.5v16H7zM13.5 4H17v16h-3.5z",
  next: "M5 5.5v13l9-6.5zM16 5h2.5v14H16z",
  prev: "M19 5.5v13l-9-6.5zM5.5 5H8v14H5.5z",
  home: "M12 3 3 10.2V21h6.5v-6h5v6H21V10.2Z",
  library: "M4 4h3v16H4zM9 4h3v16H9zM14.6 4.6l2.9-.8 4.2 15.5-2.9.8z",
  mods: "M12 2 9.5 8.5 3 9.3l4.9 4.4L6.5 20 12 16.8 17.5 20l-1.4-6.3L21 9.3l-6.5-.8Z",
  settings: "M19.4 13a7.5 7.5 0 0 0 0-2l2.1-1.6-2-3.5-2.5 1a7.4 7.4 0 0 0-1.7-1L15 3h-4l-.4 2.9a7.4 7.4 0 0 0-1.7 1l-2.5-1-2 3.5L6.6 11a7.5 7.5 0 0 0 0 2l-2.1 1.6 2 3.5 2.5-1a7.4 7.4 0 0 0 1.7 1L11 21h4l.4-2.9a7.4 7.4 0 0 0 1.7-1l2.5 1 2-3.5ZM13 15.5a3.5 3.5 0 1 1 0-7 3.5 3.5 0 0 1 0 7Z",
  shuffle: "M16 3h5v5l-1.8-1.8-4.3 4.3-1.4-1.4 4.3-4.3ZM3 5.4 4.4 4l15.8 15.8 1.8-1.8v5h-5l1.8-1.8Zm7.1 8.1 1.4 1.4-6.1 6.1L4 19.6Z",
  repeat: "M7 7h10v3l4-4-4-4v3H5v6h2zm10 10H7v-3l-4 4 4 4v-3h12v-6h-2z",
  repeatOne: "M7 7h10v3l4-4-4-4v3H5v6h2zm10 10H7v-3l-4 4 4 4v-3h12v-6h-2zM13 15V9h-1.2L10 10v1h1.5v4z",
  down: "M7.4 8.6 12 13.2l4.6-4.6L18 10l-6 6-6-6Z",
  add: "M11 5h2v6h6v2h-6v6h-2v-6H5v-2h6z",
  sparkle: "M12 2l2.1 5.9L20 10l-5.9 2.1L12 18l-2.1-5.9L4 10l5.9-2.1ZM19 15l1 2.5 2.5 1-2.5 1L19 22l-1-2.5-2.5-1 2.5-1Z",
  close: "M6.4 5 12 10.6 17.6 5 19 6.4 13.4 12l5.6 5.6-1.4 1.4-5.6-5.6L6.4 19 5 17.6l5.6-5.6L5 6.4z",
  up: "M7.4 15.4 12 10.8l4.6 4.6L18 14l-6-6-6 6Z",
  trash: "M9 3h6l1 1h4v2H4V4h4zM6 8h12l-1 13H7z",
  lyrics: "M4 5h16v2H4zm0 4h10v2H4zm0 4h16v2H4zm0 4h10v2H4z",
  music: "M12 3v10.6A4 4 0 1 0 14 17V7h4V3z",
  download: "M11 4h2v8.2l3.3-3.3 1.4 1.4L12 16l-5.7-5.7 1.4-1.4 3.3 3.3zM5 18h14v2H5z",
} as const;
export type IconName = keyof typeof PATHS;

export function Icon({ name, size = 24 }: { name: IconName; size?: number }) {
  return (
    <svg width={size} height={size} viewBox="0 0 24 24" aria-hidden="true" fill="currentColor">
      <path d={PATHS[name]} />
    </svg>
  );
}

export function IconButton({ icon, label, onClick, size = 24, active, class: cls, ...rest }: { icon: IconName; label: string; onClick?: () => void; size?: number; active?: boolean; class?: string } & Omit<ButtonHTMLAttributes<HTMLButtonElement>, "icon" | "size" | "class">) {
  return (
    <button type="button" class={`icon-btn ${active ? "is-active" : ""} ${cls ?? ""}`} aria-label={label} title={label} aria-pressed={active} onClick={onClick} {...rest}>
      <Icon name={icon} size={size} />
    </button>
  );
}

export function Cover({ track, size, class: cls }: { track: Track | null; size?: number; class?: string }) {
  const [url, setUrl] = useState<string | null>(null);
  useEffect(() => {
    let alive = true;
    setUrl(null);
    if (track) void coverUrl(track).then((u) => { if (alive) setUrl(u); });
    return () => { alive = false; };
  }, [track?.id]);
  const style = size ? { width: `${size}px`, height: `${size}px` } : undefined;
  return (
    <div class={`cover ${cls ?? ""}`} style={style}>
      {url ? <img src={url} alt="" loading="lazy" decoding="async" draggable={false} /> : <Icon name="music" size={size ? Math.max(18, size / 3) : 32} />}
    </div>
  );
}

/**
 * An image that may be animated (GIF/WebP). When [animate] is false it shows a still first
 * frame on a canvas, so a GIF costs nothing while animations are off or it isn't visible.
 */
export function ModImage({ src, animate, class: cls, fit = "cover" }: { src: string; animate: boolean; class?: string; fit?: "cover" | "contain" }) {
  const canvas = useRef<HTMLCanvasElement>(null);
  useEffect(() => {
    if (animate) return;
    const img = new Image();
    img.decoding = "async";
    img.onload = () => {
      const c = canvas.current;
      if (!c) return;
      c.width = img.naturalWidth; c.height = img.naturalHeight;
      c.getContext("2d")?.drawImage(img, 0, 0);
    };
    img.src = src;
    return () => { img.onload = null; };
  }, [src, animate]);
  return animate
    ? <img class={cls} src={src} alt="" decoding="async" draggable={false} style={{ objectFit: fit }} />
    : <canvas class={cls} ref={canvas} style={{ objectFit: fit }} />;
}

export function formatTime(ms: number): string {
  if (!Number.isFinite(ms) || ms < 0) ms = 0;
  const total = Math.floor(ms / 1000);
  const h = Math.floor(total / 3600), m = Math.floor((total % 3600) / 60), s = total % 60;
  const ss = String(s).padStart(2, "0");
  return h > 0 ? `${h}:${String(m).padStart(2, "0")}:${ss}` : `${m}:${ss}`;
}
