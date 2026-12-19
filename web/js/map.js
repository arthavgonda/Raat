// The map behind the report, duty, request and job screens, in the web app and (through a page of its own)
// in the Android app. Mapbox draws it, at night, tilted, with buildings in 3D. The streets of a volunteer's
// route come from Amazon Location, through Raat's API; without them a dashed straight line stands in.

const VERSION = "3.17.0", CDN = `https://api.mapbox.com/mapbox-gl-js/v${VERSION}/`;
// Put in when the page is packed for AWS, or served by the local server. Empty: no map, the blanket stays.
export const TOKEN = "__MAPBOX_TOKEN__";
export const hasMap = () => TOKEN.startsWith("pk.");

const C = { pine: "#0B3A2E", rani: "#FF86B4", haldi: "#F9C846", wool: "#F6EEDF", kohl: "#33071C" };
const calm = () => matchMedia("(prefers-reduced-motion: reduce)").matches;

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

const STYLE = `
.rm { font: 700 13px/1.2 Anek, system-ui, sans-serif; pointer-events: none; }
.rm-label { position: absolute; left: 50%; bottom: calc(100% + 6px); transform: translateX(-50%); white-space: nowrap;
  padding: 4px 9px; border-radius: 10px; background: ${C.pine}; color: ${C.wool}; box-shadow: 0 4px 14px rgb(0 0 0 / .45); }
.rm-me { width: 18px; height: 18px; border-radius: 50%; background: ${C.wool}; border: 4px solid ${C.pine}; box-shadow: 0 0 0 2px ${C.wool}; }
.rm-spot { width: 26px; height: 26px; border-radius: 50% 50% 50% 0; transform: rotate(-45deg); background: ${C.rani}; border: 3px solid ${C.kohl};
  box-shadow: 0 6px 16px rgb(0 0 0 / .5); }
.rm-spot-wrap { position: relative; width: 26px; height: 26px; margin-bottom: 14px; }
.rm-spot-wrap .rm-label { bottom: calc(100% + 10px); }
.rm-shelter { width: 22px; height: 22px; border-radius: 7px; background: ${C.haldi}; border: 3px solid ${C.kohl}; }
.rm-pulse { position: absolute; left: 50%; top: 50%; width: 26px; height: 26px; margin: -13px; border-radius: 50%;
  border: 3px solid ${C.rani}; animation: rm-pulse 1.8s ease-out infinite; }
@keyframes rm-pulse { from { transform: scale(1); opacity: .9; } to { transform: scale(7); opacity: 0; } }
@media (prefers-reduced-motion: reduce) { .rm-pulse { animation: none; transform: scale(3); opacity: .5; } }
/* Above whatever covers the map's lower edge, so Mapbox's logo and credits stay in sight. */
.rm-host .mapboxgl-ctrl-bottom-left, .rm-host .mapboxgl-ctrl-bottom-right { bottom: var(--rm-bottom, 0px); }
`;

/** A circle of [m] metres around a point, as a polygon. */
function circle(lat, lng, m) {
  const pts = [];
  for (let i = 0; i <= 64; i++) {
    const a = i / 64 * 2 * Math.PI;
    pts.push([lng + m / (111320 * Math.cos(lat * Math.PI / 180)) * Math.cos(a), lat + m / 110540 * Math.sin(a)]);
  }
  return { type: "Feature", geometry: { type: "Polygon", coordinates: [pts] }, properties: {} };
}
const empty = { type: "FeatureCollection", features: [] };
const line = (coords, dashed) => ({ type: "Feature", geometry: { type: "LineString", coordinates: coords }, properties: { dashed } });

function marker(kind, label) {
  const el = document.createElement("div");
  el.className = "rm";
  if (kind === "spot") {
    el.innerHTML = `<div class="rm-spot-wrap"><span class="rm-pulse" hidden></span><div class="rm-spot"></div><span class="rm-label"></span></div>`;
  } else {
    el.innerHTML = `<div style="position:relative"><div class="rm-${kind}"></div><span class="rm-label"></span></div>`;
  }
  el.querySelector(".rm-label").textContent = label ?? "";
  el.querySelector(".rm-label").hidden = !label;
  return el;
}

/**
 * Draws Raat's state on a map in [el]. show() takes, each optional:
 *   me {lat, lng, label}, spot {lat, lng, label, asking}, area {lat, lng, radiusM, label},
 *   shelter {lat, lng, label}, route [[lng, lat], ...], reach {lat, lng, km}, showLine (a dashed line to the spot when
 *   there is no route), top and bottom (pixels of the map hidden under the header and under the screen below it)
 * Returns null without a token. onFail is called if the map cannot be drawn, so the page can fall back.
 */
export function createMap(el, onFail = () => {}) {
  if (!hasMap()) return null;
  let map = null, ready = false, want = null, framed = "", marks = {};
  el.classList.add("rm-host");
  if (!document.getElementById("rm-style")) document.head.append(Object.assign(document.createElement("style"), { id: "rm-style", textContent: STYLE }));
  load().then(mapboxgl => {
    mapboxgl.accessToken = TOKEN;
    try {
      map = new mapboxgl.Map({
        container: el, style: "mapbox://styles/mapbox/standard", center: [77.209, 28.6139], zoom: 12, pitch: 50, bearing: -12,
        config: { basemap: { lightPreset: "night", showPointOfInterestLabels: false, showTransitLabels: false } },
        attributionControl: false, logoPosition: "bottom-left", cooperativeGestures: false, dragRotate: false, pitchWithRotate: false,
      });
    } catch (e) {
      return onFail(e);
    }
    map.addControl(new mapboxgl.AttributionControl({ compact: true }), "bottom-right");
    map.on("error", e => { if (!ready) onFail(e.error); });
    map.on("style.load", () => {
      const src = id => map.addSource(id, { type: "geojson", data: empty });
      ["raat-reach", "raat-area", "raat-route"].forEach(src);
      const lit = { "fill-emissive-strength": 1 };
      map.addLayer({ id: "raat-reach-fill", type: "fill", source: "raat-reach", slot: "top", paint: { "fill-color": C.rani, "fill-opacity": .07, ...lit } });
      map.addLayer({ id: "raat-reach-line", type: "line", source: "raat-reach", slot: "top",
        paint: { "line-color": C.rani, "line-width": 2, "line-dasharray": [2, 2], "line-opacity": .8, "line-emissive-strength": 1 } });
      map.addLayer({ id: "raat-area-fill", type: "fill", source: "raat-area", slot: "top", paint: { "fill-color": C.haldi, "fill-opacity": .18, ...lit } });
      map.addLayer({ id: "raat-area-line", type: "line", source: "raat-area", slot: "top", paint: { "line-color": C.haldi, "line-width": 2, "line-emissive-strength": 1 } });
      map.addLayer({ id: "raat-route-case", type: "line", source: "raat-route", slot: "top", layout: { "line-cap": "round", "line-join": "round" },
        paint: { "line-color": C.kohl, "line-width": 10, "line-opacity": .8, "line-emissive-strength": 1 } });
      const road = { type: "line", source: "raat-route", slot: "top", layout: { "line-cap": "round", "line-join": "round" } };
      map.addLayer({ ...road, id: "raat-route", filter: ["!", ["get", "dashed"]], paint: { "line-color": C.rani, "line-width": 5, "line-emissive-strength": 1 } });
      map.addLayer({ ...road, id: "raat-route-dash", filter: ["get", "dashed"],
        paint: { "line-color": C.rani, "line-width": 4, "line-dasharray": [1.5, 1.5], "line-emissive-strength": 1 } });
      ready = true;
      if (want) draw(want);
    });
  }, onFail);

  function put(kind, at, label, mapboxgl) {
    if (!at) {
      marks[kind]?.remove();
      delete marks[kind];
      return;
    }
    if (!marks[kind] || marks[kind].label !== label) {
      marks[kind]?.remove();
      marks[kind] = new mapboxgl.Marker({ element: marker(kind, label), anchor: "bottom" }).setLngLat([at.lng, at.lat]).addTo(map);
      marks[kind].label = label;
    } else marks[kind].setLngLat([at.lng, at.lat]);
    return marks[kind];
  }

  function draw(s) {
    const mapboxgl = window.mapboxgl;
    el.style.setProperty("--rm-bottom", (s.bottom ?? 0) + "px");
    map.resize();
    put("me", s.me, s.me?.label, mapboxgl);
    const spot = put("spot", s.spot, s.spot?.label, mapboxgl);
    spot?.getElement().querySelector(".rm-pulse").toggleAttribute("hidden", !s.spot.asking);
    put("shelter", s.shelter, s.shelter?.label, mapboxgl);
    map.getSource("raat-reach").setData(s.reach ? circle(s.reach.lat, s.reach.lng, s.reach.km * 1000) : empty);
    map.getSource("raat-area").setData(s.area ? circle(s.area.lat, s.area.lng, s.area.radiusM) : empty);
    const to = s.spot ?? s.area;
    const route = s.route?.length > 1 ? line(s.route, false) : s.me && to && s.showLine ? line([[s.me.lng, s.me.lat], [to.lng, to.lat]], true) : null;
    map.getSource("raat-route").setData(route ?? empty);
    // The camera moves only when what is shown changes, not on every poll, so a finger panning is left alone.
    const pts = [s.me, s.spot, s.shelter].filter(Boolean).map(p => [p.lng, p.lat]);
    if (s.area) pts.push(...circle(s.area.lat, s.area.lng, s.area.radiusM).geometry.coordinates[0].filter((_, i) => i % 16 === 0));
    if (s.reach) pts.push(...circle(s.reach.lat, s.reach.lng, s.reach.km * 1000).geometry.coordinates[0].filter((_, i) => i % 16 === 0));
    if (route) pts.push(...route.geometry.coordinates);
    const key = JSON.stringify([pts.length, ...pts.slice(0, 4).map(p => p.map(v => v.toFixed(3)))]);
    if (!pts.length || key === framed) return;
    framed = key;
    const pad = { top: (s.top ?? 0) + 70, bottom: (s.bottom ?? 0) + 50, left: 50, right: 50 }, duration = calm() ? 0 : 1600;
    if (pts.length === 1) map.flyTo({ center: pts[0], zoom: 16, pitch: 55, padding: pad, duration });
    else {
      const b = pts.reduce((b, p) => b.extend(p), new mapboxgl.LngLatBounds(pts[0], pts[0]));
      map.fitBounds(b, { padding: pad, pitch: 50, bearing: -12, maxZoom: 16.5, duration });
    }
  }

  return {
    show(s) { want = s; if (ready) draw(s); },
    resize() { map?.resize(); },
  };
}
