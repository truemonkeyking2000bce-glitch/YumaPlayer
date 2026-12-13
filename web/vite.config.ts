import { defineConfig } from "vite";
import preact from "@preact/preset-vite";

// Relative base so the build works on GitHub Pages (/<repo>/) or any static host.
export default defineConfig({
  base: "./",
  plugins: [preact()],
  build: { target: "es2020", sourcemap: false },
});
