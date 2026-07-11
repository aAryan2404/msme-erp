// Placeholder shell - proves the build/PWA wiring works end to end.
// Real punch UI (biometric bridge call, QR camera scan, PIN keypad +
// photo capture) lands once the backend has attendance endpoints and the
// native kiosk-mode/biometric-bridge wrapper exists for this to run inside.
export default function App() {
  return (
    <div
      style={{
        height: "100vh",
        display: "flex",
        flexDirection: "column",
        alignItems: "center",
        justifyContent: "center",
        background: "#141414",
        color: "white",
        fontFamily: "system-ui, sans-serif",
      }}
    >
      <h1>MSME ERP - Kiosk</h1>
      <p>Scaffold running. Nothing is wired to the backend yet.</p>
    </div>
  );
}
