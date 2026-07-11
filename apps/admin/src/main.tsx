import React from "react";
import ReactDOM from "react-dom/client";
import { ConfigProvider } from "antd";
import App from "./App";

// ConfigProvider is where tenant-specific theming (once the kernel supports
// per-tenant branding) will eventually plug in - kept as the root wrapper
// now so that doesn't require restructuring later.
ReactDOM.createRoot(document.getElementById("root")!).render(
  <React.StrictMode>
    <ConfigProvider>
      <App />
    </ConfigProvider>
  </React.StrictMode>,
);
