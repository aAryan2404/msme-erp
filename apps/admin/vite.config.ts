import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import { VitePWA } from "vite-plugin-pwa";

// Admin/HR dashboard build. This is deliberately the "heavier" of the two
// frontend apps (Ant Design, routing) - it runs on laptops/phones with
// admin/HR/supervisor roles, not on shop-floor kiosk tablets. See
// apps/kiosk/vite.config.ts for the intentionally lean sibling build.
export default defineConfig({
  plugins: [
    react(),
    VitePWA({
      registerType: "autoUpdate",
      manifest: {
        name: "MSME ERP Admin",
        short_name: "ERP Admin",
        description: "MSME ERP - admin and HR dashboard",
        theme_color: "#1677ff",
        background_color: "#ffffff",
        display: "standalone",
        // NOTE: no icons[] entries yet - this manifest will not produce a
        // working "Add to Home Screen" prompt until real 192x192/512x512
        // icon assets are added under public/ and referenced here. Flagging
        // rather than faking a placeholder that looks done but isn't.
        icons: [],
      },
    }),
  ],
  server: {
    proxy: {
      // Talk to the backend directly during dev - avoids CORS config for
      // the local-dev case. Revisit if the backend's dev port changes.
      "/api": {
        target: "http://localhost:8080",
        changeOrigin: true,
      },
    },
  },
});
