import React from "react";
import ReactDOM from "react-dom/client";
import App from "./App";
import "./index.css";

// Design preview in a normal browser: npm run dev, then http://localhost:1420/?mock (see dev/mock.ts).
if (import.meta.env.DEV && window.location.search.includes("mock")) (await import("./dev/mock")).install();

ReactDOM.createRoot(document.getElementById("root") as HTMLElement).render(
  <React.StrictMode>
    <App />
  </React.StrictMode>,
);
