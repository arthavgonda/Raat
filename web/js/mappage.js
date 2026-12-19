// The map on a page of its own, for the Android app's map view: the app calls raat.show(state).
import { createMap } from "./map.js";

// The app shows its blanket instead when the map cannot be drawn.
const view = createMap(document.getElementById("map"), () => window.RaatApp?.failed());
if (!view) window.RaatApp?.failed();  // no token
window.raat = { show: state => {
  // The page behind the map, before its tiles arrive, in the app's look.
  document.documentElement.style.background = document.body.style.background = state?.light ? "#F1E8D8" : "#0B3A2E";
  view?.show(state);
} };
addEventListener("resize", () => view?.resize());
