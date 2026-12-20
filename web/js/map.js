// The map behind the report, duty, request and job screens, in the web app and (through a page of its own)
// in the Android app. Mapbox draws it, at night, tilted, with buildings in 3D. The streets of a volunteer's
// route come from Amazon Location, through Raat's API; without them a dashed straight line stands in.
//
// It tells the night's story: it opens on India from space and comes down to your street; rings go out and
// the camera circles while volunteers are asked; a volunteer's route is knitted along the streets as yarn
// from their ball; and when help is there, warmth spreads from the spot. Night or day follows the theme.

const VERSION = "3.17.0", CDN = `https://api.mapbox.com/mapbox-gl-js/v${VERSION}/`;
// Put in when the page is packed for AWS, or served by the local server. Empty: no map, the blanket stays.
export const TOKEN = "__MAPBOX_TOKEN__";
export const hasMap = () => TOKEN.startsWith("pk.");

const C = { pine: "#0B3A2E", rani: "#FF86B4", haldi: "#F9C846", wool: "#F6EEDF", kohl: "#33071C", blush: "#FFC7DC" };
const calm = () => matchMedia("(prefers-reduced-motion: reduce)").matches;
const INDIA = { center: [80, 20], zoom: 1.25, pitch: 0, bearing: 0 };  // the whole globe, India in the middle

let lib = null;
function load() {
  lib ??= new Promise((done, fail) => {
    document.head.append(Object.assign(document.createElement("link"), { rel: "stylesheet", href: CDN + "mapbox-gl.css" }));
    const s = Object.assign(document.createElement("script"), { src: CDN + "mapbox-gl.js" });
    s.onload = () => done(window.mapboxgl);
    s.onerror = () => { lib = null; fail(new Error("map library did not load")); };
    document.head.append(s);
  });
  return lib;
}

// A ball of yarn: the volunteer, whose route unrolls from it to the person.
const BALL = `<svg width="34" height="34" viewBox="0 0 34 34" aria-hidden="true"><circle cx="17" cy="17" r="14.5" fill="${C.rani}" stroke="${C.kohl}" stroke-width="2.5"/>
<g fill="none" stroke="${C.kohl}" stroke-width="1.5" stroke-linecap="round" opacity=".6"><path d="M5 13c7 3 16 3 24-2"/><path d="M4 19c8 4 18 4 26-1"/>
<path d="M9 28c6-7 9-16 8-25"/><path d="M17 31c4-8 5-17 2-27"/></g><path d="M8 9c4-3 9-4 13-3" fill="none" stroke="${C.blush}" stroke-width="2" stroke-linecap="round"/></svg>`;

const STYLE = `
.rm { font: 700 13px/1.2 Anek, system-ui, sans-serif; pointer-events: none; }
.rm-label { position: absolute; left: 50%; bottom: calc(100% + 6px); transform: translateX(-50%); white-space: nowrap;
  padding: 5px 10px; border-radius: 10px; background: ${C.pine}; color: ${C.wool}; box-shadow: 0 4px 14px rgb(0 0 0 / .45);
  outline: 1.5px dashed color-mix(in srgb, ${C.rani} 70%, transparent); outline-offset: -4px; }
.rm-me { width: 18px; height: 18px; border-radius: 50%; background: ${C.wool}; border: 4px solid ${C.pine}; box-shadow: 0 0 0 2px ${C.wool}; }
.rm-ball-wrap { filter: drop-shadow(0 6px 10px rgb(0 0 0 / .5)); }
.rm-ball { width: 34px; height: 34px; animation: rm-roll 6s linear infinite; will-change: transform; }
@keyframes rm-roll { to { transform: rotate(360deg); } }
.rm-ball-wrap .rm-label { bottom: calc(100% + 4px); }
.rm-spot { width: 26px; height: 26px; border-radius: 50% 50% 50% 0; transform: rotate(-45deg); background: ${C.rani}; border: 3px solid ${C.kohl};
  box-shadow: 0 6px 16px rgb(0 0 0 / .5); }
.rm-spot-wrap { position: relative; width: 26px; height: 26px; margin-bottom: 14px; animation: rm-drop .7s cubic-bezier(.2, 1.4, .4, 1) backwards; }
@keyframes rm-drop { from { transform: translateY(-60px); opacity: 0; } }
.rm-spot-wrap .rm-label { bottom: calc(100% + 10px); }
.rm-shelter { width: 24px; height: 24px; border-radius: 7px; background: ${C.haldi}; border: 3px solid ${C.kohl}; box-shadow: 0 0 18px ${C.haldi}; }
/* Rings going out from the person while volunteers are asked. */
.rm-rings { position: relative; width: 0; height: 0; }
.rm-rings i { position: absolute; left: -14px; top: -14px; width: 28px; height: 28px; border-radius: 50%; border: 2.5px solid ${C.rani};
  box-shadow: 0 0 12px ${C.rani}, inset 0 0 10px color-mix(in srgb, ${C.rani} 50%, transparent); animation: rm-ring 3.6s cubic-bezier(.1, .6, .3, 1) infinite; opacity: 0; will-change: transform, opacity; }
.rm-rings i:nth-child(2) { animation-delay: 1.2s; } .rm-rings i:nth-child(3) { animation-delay: 2.4s; }
@keyframes rm-ring { 0% { transform: scale(.6); opacity: .95; } 100% { transform: scale(13); opacity: 0; } }
@media (prefers-reduced-motion: reduce) { .rm-rings i, .rm-ball, .rm-spot-wrap { animation: none; } .rm-rings i:first-child { opacity: .5; transform: scale(5); } }
/* A label steps to another side of its pin when something is in its way. */
.rm .rm-label[data-side=below] { bottom: auto; top: calc(100% + 6px); }
.rm .rm-label[data-side=right] { left: calc(100% + 6px); bottom: auto; top: 50%; transform: translateY(-50%); }
.rm .rm-label[data-side=left] { left: auto; right: calc(100% + 6px); bottom: auto; top: 50%; transform: translateY(-50%); }
.rm .rm-label[data-side=aboveleft] { left: auto; right: 0; transform: none; }
.rm .rm-label[data-side=aboveright] { left: 0; transform: none; }
/* Above whatever covers the map's lower edge, so Mapbox's logo and credits stay in sight. */
.rm-host .mapboxgl-ctrl-bottom-left, .rm-host .mapboxgl-ctrl-bottom-right { bottom: var(--rm-bottom, 0px); }
`;

/** A circle of [m] metres around a point, as a polygon. */
export function circle(lat, lng, m) {
  const pts = [];
  for (let i = 0; i <= 64; i++) {
    const a = i / 64 * 2 * Math.PI;
    pts.push([lng + m / (111320 * Math.cos(lat * Math.PI / 180)) * Math.cos(a), lat + m / 110540 * Math.sin(a)]);
  }
  return { type: "Feature", geometry: { type: "Polygon", coordinates: [pts] }, properties: {} };
}
const empty = { type: "FeatureCollection", features: [] };
const line = (coords, dashed) => ({ type: "Feature", geometry: { type: "LineString", coordinates: coords }, properties: { dashed } });
const point = p => ({ type: "Feature", geometry: { type: "Point", coordinates: [p.lng, p.lat] }, properties: {} });

function marker(kind, label) {
  const el = document.createElement("div");
  el.className = "rm";
  if (kind === "spot") el.innerHTML = `<div class="rm-spot-wrap"><div class="rm-spot"></div><span class="rm-label"></span></div>`;
  else if (kind === "ball") el.innerHTML = `<div class="rm-ball-wrap" style="position:relative"><div class="rm-ball">${BALL}</div><span class="rm-label"></span></div>`;
  else if (kind === "rings") el.innerHTML = `<div class="rm-rings"><i></i><i></i><i></i><span class="rm-label" hidden></span></div>`;
  else el.innerHTML = `<div style="position:relative"><div class="rm-${kind}"></div><span class="rm-label"></span></div>`;
  el.querySelector(".rm-label").textContent = label ?? "";
  el.querySelector(".rm-label").hidden = !label;
  return el;
}

const preset = () => document.documentElement.dataset.theme === "light" ? "day" : "night";
// The dashboard's map in Raat's own colours: pine and wool at night, wool and pine by day. Few labels.
const KNIT = {
  // The night light dims land and buildings to about a fifth, so these are lighter than what is seen.
  // The night light takes most of a colour away, green the most, so these are far brighter than what is seen.
  night: { colorLand: "#5FDC86", colorGreenspace: "#7BF09A", colorWater: "#3C8FA8", colorRoads: "#2F6B58", colorTrunks: "#3F7A66",
    colorMotorways: "#5B8F7B", colorPlaceLabels: "#F6EEDF", colorRoadLabels: "#B7D3C6", colorBuildings: "#8CF5B0" },
  day: { colorLand: "#F4ECDD", colorGreenspace: "#D9E7CF", colorWater: "#BFD9DD", colorRoads: "#FFFFFF", colorTrunks: "#F3D9A6",
    colorMotorways: "#F1C98A", colorPlaceLabels: "#0B3A2E", colorRoadLabels: "#3F5F55", colorBuildings: "#E8DDCB" },
};
const knit = (look = preset()) => ({ lightPreset: look, ...KNIT[look], showPointOfInterestLabels: false, showTransitLabels: false });
const flat = () => ({ ...knit(), show3dObjects: false, showPedestrianRoads: false });

/**
 * A plain map, for the NGO dashboard and for placing a shelter: Raat's style and look, flat, with zoom buttons and
 * none of the night's story. Resolves to { gl, map }, or null without a token.
 */
export async function plainMap(el, view = {}) {
  if (!hasMap()) return null;
  const gl = await load();
  gl.accessToken = TOKEN;
  if (!document.getElementById("rm-style")) document.head.append(Object.assign(document.createElement("style"), { id: "rm-style", textContent: STYLE }));
  el.classList.add("rm-host");
  const map = new gl.Map({ container: el, style: "mapbox://styles/mapbox/standard", center: [78.96, 22.59], zoom: 3.6, ...view,
    config: { basemap: flat() }, attributionControl: false, dragRotate: false, pitchWithRotate: false, touchPitch: false });
  map.touchZoomRotate.disableRotation();
  map.addControl(new gl.AttributionControl({ compact: true }), "bottom-right");
  map.addControl(new gl.NavigationControl({ showCompass: false }), "top-right");
  new MutationObserver(() => Object.entries(flat()).forEach(([k, v]) => map.setConfigProperty("basemap", k, v)))
    .observe(document.documentElement, { attributes: true, attributeFilter: ["data-theme"] });
  new ResizeObserver(() => map.resize()).observe(el);
  return { gl, map };
}

/**
 * Draws Raat's state on a map in [el]. show() takes, each optional:
 *   me {lat, lng, label, ball}, spot {lat, lng, label, asking}, area {lat, lng, radiusM, label},
 *   shelter {lat, lng, label}, route [[lng, lat], ...], reach {lat, lng, km}, showLine (a dashed line to the spot when
 *   there is no route), warm {lat, lng} (help is there), light (the light theme: a day map), and top and bottom (pixels of the map hidden under
 *   the header and under the screen below it)
 * Returns null without a token. onFail is called if the map cannot be drawn, so the page can fall back.
 */
export function createMap(el, onFail = () => {}) {
  if (!hasMap()) return null;
  let map = null, ready = false, want = null, framed = "", marks = {}, first = true, drawn = "", orbiting = false, held = false;
  // What was last drawn, so a state shown again changes nothing: no resize, no shapes rebuilt, no marker dropped again.
  let size = "", bottom = null, warm = null, queued = false;
  const data = {};
  // Night under the dark theme, day under the light one.
  let light = document.documentElement.dataset.theme === "light" ? "day" : "night";
  el.classList.add("rm-host");
  if (!document.getElementById("rm-style")) document.head.append(Object.assign(document.createElement("style"), { id: "rm-style", textContent: STYLE }));
  load().then(mapboxgl => {
    mapboxgl.accessToken = TOKEN;
    try {
      map = new mapboxgl.Map({
        container: el, style: "mapbox://styles/mapbox/standard", ...INDIA,
        config: { basemap: knit(light) },
        attributionControl: false, logoPosition: "bottom-left", cooperativeGestures: false, dragRotate: false, pitchWithRotate: false,
      });
    } catch (e) {
      return onFail(e);
    }
    map.addControl(new mapboxgl.AttributionControl({ compact: true }), "bottom-right");
    map.on("error", e => { if (!ready) onFail(e.error); });
    // A finger on the map stops the camera's circling until the next change.
    for (const ev of ["dragstart", "zoomstart", "touchstart", "wheel"]) map.on(ev, e => { if (e.originalEvent) held = true; });
    map.on("style.load", () => {
      // The style can say it has loaded more than once; Raat's own layers are added only the first time.
      if (map.getSource("raat-route")) return;
      ["raat-reach", "raat-area", "raat-warm"].forEach(id => map.addSource(id, { type: "geojson", data: empty }));
      map.addSource("raat-route", { type: "geojson", data: empty, lineMetrics: true });
      const lit = { "fill-emissive-strength": 1 };
      // Warmth where help has reached: under everything else Raat draws.
      map.addLayer({ id: "raat-warm", type: "heatmap", source: "raat-warm", slot: "top", paint: {
        "heatmap-radius": ["interpolate", ["exponential", 2], ["zoom"], 10, 24, 14, 90, 17, 380],
        "heatmap-color": ["interpolate", ["linear"], ["heatmap-density"], 0, "rgba(255,134,180,0)", .2, "rgba(255,134,180,.3)",
          .55, "rgba(255,150,120,.6)", .85, "rgba(249,200,70,.85)", 1, "rgba(255,236,170,.95)"],
        "heatmap-opacity": 0, "heatmap-opacity-transition": { duration: 2600 } } });
      map.addLayer({ id: "raat-reach-fill", type: "fill", source: "raat-reach", slot: "top", paint: { "fill-color": C.rani, "fill-opacity": .07, ...lit } });
      map.addLayer({ id: "raat-reach-line", type: "line", source: "raat-reach", slot: "top",
        paint: { "line-color": C.rani, "line-width": 2, "line-dasharray": [2, 2], "line-opacity": .8, "line-emissive-strength": 1 } });
      map.addLayer({ id: "raat-area-fill", type: "fill", source: "raat-area", slot: "top", paint: { "fill-color": C.haldi, "fill-opacity": .18, ...lit } });
      map.addLayer({ id: "raat-area-line", type: "line", source: "raat-area", slot: "top", paint: { "line-color": C.haldi, "line-width": 2, "line-emissive-strength": 1 } });
      // The route as a strand of yarn: a dark edge, the pink strand, and the twist of its ply.
      const road = { type: "line", source: "raat-route", slot: "top", layout: { "line-cap": "round", "line-join": "round" } };
      map.addLayer({ ...road, id: "raat-route-glow", paint: { "line-color": C.rani, "line-width": 18, "line-blur": 12, "line-opacity": .45, "line-emissive-strength": 1 } });
      map.addLayer({ ...road, id: "raat-route-case", paint: { "line-color": C.kohl, "line-width": 11, "line-emissive-strength": 1 } });
      map.addLayer({ ...road, id: "raat-route", filter: ["!", ["get", "dashed"]], paint: { "line-color": C.rani, "line-width": 7, "line-emissive-strength": 1 } });
      map.addLayer({ ...road, id: "raat-route-ply", filter: ["!", ["get", "dashed"]], layout: { "line-cap": "butt", "line-join": "round" },
        paint: { "line-color": C.blush, "line-width": 2.2, "line-dasharray": [1.2, 1.6], "line-emissive-strength": 1 } });
      map.addLayer({ ...road, id: "raat-route-dash", filter: ["get", "dashed"],
        paint: { "line-color": C.rani, "line-width": 5, "line-dasharray": [1.2, 1.2], "line-emissive-strength": 1 } });
      let last = 0;
      map.on("move", () => { if (performance.now() - last > 250) { last = performance.now(); arrange(false); } });
      map.on("moveend", () => arrange(true));
      ready = true;
      if (want) draw(want);
    });
  }, onFail);

  const ROUTE_LAYERS = ["raat-route-glow", "raat-route-case", "raat-route", "raat-route-ply", "raat-route-dash"];
  /** Knits the route from the volunteer's end to the person's, over about two seconds. */
  function unroll() {
    if (calm()) return ROUTE_LAYERS.forEach(id => map.setPaintProperty(id, "line-trim-offset", [0, 0]));
    const began = performance.now();
    const step = now => {
      const p = Math.min(1, (now - began) / 2200), eased = 1 - (1 - p) ** 3;
      ROUTE_LAYERS.forEach(id => map.setPaintProperty(id, "line-trim-offset", eased >= 1 ? [0, 0] : [eased, 1]));
      if (p < 1) requestAnimationFrame(step);
    };
    requestAnimationFrame(step);
  }

  /** The camera slowly circles the person while volunteers are asked: about four degrees a second. */
  function orbit(on) {
    if (on === orbiting) return;
    orbiting = on;
    if (!on || calm()) return;
    let last = performance.now();
    const turn = now => {
      if (!orbiting) return;
      const dt = Math.min(64, now - last);
      last = now;
      if (!held && !map.isMoving()) map.setBearing(map.getBearing() + dt * .004);
      requestAnimationFrame(turn);
    };
    requestAnimationFrame(turn);
  }

  function put(kind, at, label, mapboxgl, anchor = "bottom") {
    if (!at) {
      marks[kind]?.remove();
      delete marks[kind];
      return;
    }
    if (!marks[kind]) marks[kind] = new mapboxgl.Marker({ element: marker(kind, label), anchor }).setLngLat([at.lng, at.lat]).addTo(map);
    else {
      // A new label (the minutes counting down) is written in place: the marker is not dropped in again.
      const tag = marks[kind].getElement().querySelector(".rm-label");
      if (tag.textContent !== (label ?? "")) { tag.textContent = label ?? ""; tag.hidden = !label; }
      const was = marks[kind].getLngLat();
      if (was.lng !== at.lng || was.lat !== at.lat) marks[kind].setLngLat([at.lng, at.lat]);
    }
    return marks[kind];
  }

  /**
   * Pins a few metres apart would write over each other. The person's label keeps its place above; the others take
   * the first free side of their own pin, or the one with least in the way. [still]: the camera has stopped.
   */
  function arrange(still) {
    const pins = ["spot", "ball", "me", "shelter"].filter(k => marks[k]).map(k => {
      const label = marks[k].getElement().querySelector(".rm-label");
      return { label, pin: label.parentElement.getBoundingClientRect() };
    });
    if (pins.length < 2) return pins.forEach(p => { p.label.dataset.side = ""; });
    const taken = [], frame = el.getBoundingClientRect();
    const over = (a, b) => Math.max(0, Math.min(a.x + a.w, b.x + b.w) - Math.max(a.x, b.x)) * Math.max(0, Math.min(a.y + a.h, b.y + b.h) - Math.max(a.y, b.y));
    for (const p of pins) {
      if (p.label.hidden) continue;
      const w = p.label.offsetWidth, h = p.label.offsetHeight, { left: x, top: y, right: r, bottom: b } = p.pin, cx = (x + r) / 2, cy = (y + b) / 2;
      const at = { "": { x: cx - w / 2, y: y - 10 - h }, below: { x: cx - w / 2, y: b + 6 }, right: { x: r + 6, y: cy - h / 2 }, left: { x: x - 6 - w, y: cy - h / 2 },
        aboveleft: { x: r - w, y: y - 10 - h }, aboveright: { x, y: y - 10 - h } };
      const others = pins.filter(o => o !== p).map(o => ({ x: o.pin.left, y: o.pin.top, w: o.pin.width, h: o.pin.height }));
      const cost = side => {
        const box = { ...at[side], w, h };
        return [...taken, ...others].reduce((sum, o) => sum + over(box, o), 0) + w * h - over(box, { x: frame.left, y: frame.top, w: frame.width, h: frame.height });
      };
      const now = p.label.dataset.side ?? "", all = ["", "below", "aboveleft", "aboveright", "right", "left"], sides = still ? all : [now, ...all];
      const best = sides.reduce((a, side) => cost(side) < cost(a) - 1 ? side : a);
      p.label.dataset.side = best;
      taken.push({ ...at[best], w, h });
    }
  }

  /** New shapes for a source only when they differ: each setData re-tiles it and redraws the map. */
  function shape(id, d) {
    const k = JSON.stringify(d);
    if (data[id] === k) return;
    data[id] = k;
    map.getSource(id).setData(d);
  }

  function draw(s) {
    const mapboxgl = window.mapboxgl;
    if (s.bottom !== bottom) { bottom = s.bottom; el.style.setProperty("--rm-bottom", (s.bottom ?? 0) + "px"); }
    const now = el.clientWidth + "x" + el.clientHeight;
    if (now !== size) { size = now; map.resize(); }
    put("rings", s.spot?.asking ? s.spot : null, "", mapboxgl, "center");
    put(s.me?.ball ? "ball" : "me", s.me, s.me?.label, mapboxgl, s.me?.ball ? "center" : "bottom");
    put(s.me?.ball ? "me" : "ball", null);
    put("spot", s.spot, s.spot?.label, mapboxgl);
    put("shelter", s.shelter, s.shelter?.label, mapboxgl);
    arrange(false);
    shape("raat-reach", s.reach ? circle(s.reach.lat, s.reach.lng, s.reach.km * 1000) : empty);
    shape("raat-area", s.area ? circle(s.area.lat, s.area.lng, s.area.radiusM) : empty);
    shape("raat-warm", s.warm ? point(s.warm) : empty);
    if (!!s.warm !== warm) { warm = !!s.warm; map.setPaintProperty("raat-warm", "heatmap-opacity", warm ? 1 : 0); }
    const preset = s.light ? "day" : "night";
    if (preset !== light) { light = preset; Object.entries(knit(light)).forEach(([k, v]) => map.setConfigProperty("basemap", k, v)); }
    const to = s.spot ?? s.area;
    const route = s.route?.length > 1 ? line(s.route, false) : s.me && to && s.showLine ? line([[s.me.lng, s.me.lat], [to.lng, to.lat]], true) : null;
    shape("raat-route", route ?? empty);
    const routeKey = route ? JSON.stringify([route.geometry.coordinates[0], route.geometry.coordinates.length]) : "";
    if (routeKey && routeKey !== drawn) unroll();
    drawn = routeKey;
    // The camera moves only when what is shown changes, not on every poll, so a finger panning is left alone.
    const pts = [s.me, s.spot, s.shelter].filter(Boolean).map(p => [p.lng, p.lat]);
    if (s.area) pts.push(...circle(s.area.lat, s.area.lng, s.area.radiusM).geometry.coordinates[0].filter((_, i) => i % 16 === 0));
    if (s.reach) pts.push(...circle(s.reach.lat, s.reach.lng, s.reach.km * 1000).geometry.coordinates[0].filter((_, i) => i % 16 === 0));
    if (route) pts.push(...route.geometry.coordinates);
    // Also when the space above changes, as when the blanket comes down over the city.
    const key = JSON.stringify([pts.length, Math.round((s.top ?? 0) / 8), ...pts.slice(0, 4).map(p => p.map(v => v.toFixed(3)))]);
    if (pts.length && key !== framed) {
      framed = key;
      held = false;
      // The first time, from India seen from space down to the street.
      const duration = calm() ? 0 : first ? 5200 : 1700;
      const pad = { top: (s.top ?? 0) + 70, bottom: (s.bottom ?? 0) + 50, left: 50, right: 50 };
      const curve = first ? 1.9 : 1.42;
      if (pts.length === 1) map.flyTo({ center: pts[0], zoom: 16.2, pitch: 58, bearing: -20, padding: pad, duration, curve, essential: true });
      else {
        const b = pts.reduce((b, p) => b.extend(p), new mapboxgl.LngLatBounds(pts[0], pts[0]));
        map.fitBounds(b, { padding: pad, pitch: 52, bearing: -14, maxZoom: 18, duration, curve, essential: true });
      }
      first = false;
    }
    orbit(!!s.spot?.asking);
  }

  return {
    // However often it is called, the map is drawn at most once a frame, with the newest state.
    show(s) {
      want = s;
      if (!ready || queued) return;
      queued = true;
      requestAnimationFrame(() => { queued = false; draw(want); });
    },
    resize() { map?.resize(); },
  };
}
