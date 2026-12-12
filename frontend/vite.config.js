import { defineConfig } from "vitest/config";
import react from "@vitejs/plugin-react";

export default defineConfig({
  plugins: [react()],
  server: { port: 5173 },
  // the 3D scene is its own lazy-loaded chunk, so its size does not slow the rest of the app
  build: { chunkSizeWarningLimit: 1000 },
  test: { environment: "jsdom" },
});