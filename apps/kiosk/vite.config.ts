import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import { VitePWA } from "vite-plugin-pwa";

// Kiosk build. Kept intentionally dependency-light (no Ant Design, no
// routing library) - this runs full-screen in Android kiosk/lock-task mode
// on tablets that may be low-end, and needs to boot fast. Offline support
// (workbox caching + the local punch queue) is the reason this is a PWA at
// all, not a plain page - see the notes in vite-plugin-pwa's config below.
export default defineConfig({
  plugins: [
    react(),
    VitePWA({
      registerType: "autoUpdate",
      // 'injectManifest' (not the default 'generateSW') because the punch
      // queue needs custom offline logic (IndexedDB queue + background
      // sync), not just static asset caching. The custom service worker
      // lives at src/sw.ts once that logic is built - not yet, this is
      // scaffold only.
      manifest: {
        name: "MSME ERP Kiosk",
        short_name: "ERP Kiosk",
        description: "MSME ERP - shop floor attendance kiosk",
        theme_color: "#141414",
        background_color: "#141414",
        display: "fullscreen",
        orientation: "landscape",
        // NOTE: no icons[] entries yet - same caveat as apps/admin, real
        // icon assets need to be added before "Add to Home Screen" works.
        icons: [],
      },
    }),
  ],
  server: {
    proxy: {
      "/api": {
        target: "http://localhost:8080",
        changeOrigin: true,
      },
    },
  },
});
