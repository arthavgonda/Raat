// The map on a page of its own, for the Android app's map view: the app calls raat.show(state).
import { createMap } from "./map.js";

// Phones are 3 pixels to the point or more. Mapbox reads this to size its canvas, and at 2 a moving 3D map looks
// as sharp and draws about half the pixels. Only on this page, which holds nothing but the map.
if (devicePixelRatio > 2) window.devicePixelRatio = 2;

// The app shows its blanket instead when the map cannot be drawn.
const view = createMap(document.getElementById("map"), () => window.RaatApp?.failed());
if (!view) window.RaatApp?.failed();  // no token
window.raat = { show: state => {
  // The page behind the map, before its tiles arrive, in the app's look.
  document.documentElement.style.background = document.body.style.background = state?.light ? "#FAF6EE" : "#0B3A2E";
  view?.show(state);
} };
addEventListener("resize", () => view?.resize());
