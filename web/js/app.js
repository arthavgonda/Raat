// Draws the screens. Each screen is built once when it opens and then updated in place, so nothing
// restarts while a report moves along. The same screens as ui/ReportScreens.kt and VolunteerScreens.kt.
import * as core from "./core.js";
import { HEM, House, ROWS, WEAVE_ROWS, fromId, fromVoice } from "./knit.js";
import { circle, createMap, hasMap, plainMap } from "./map.js";
import { Stage, isCalm, yarnBall } from "./stage.js";
import { words } from "./strings.js";

const { S, MAX_SECONDS } = core;
const $ = id => document.getElementById(id);
const stage = new Stage($("cloth"), $("yarn"));
let t = words[S.lang];

// -------------------------------------------------------------- pieces ---

function h(tag, props = {}, ...children) {
  const el = document.createElement(tag);
  for (const [k, v] of Object.entries(props)) {
    if (k.startsWith("on")) el.addEventListener(k.slice(2), v);
    else if (k in el && k !== "list") el[k] = v;
    else if (v !== undefined && v !== false) el.setAttribute(k, v);
  }
  el.append(...children.flat().filter(c => c !== null && c !== undefined && c !== false));
  return el;
}

const ICONS = {
  mic: "M12 14c1.66 0 2.99-1.34 2.99-3L15 5c0-1.66-1.34-3-3-3S9 3.34 9 5v6c0 1.66 1.34 3 3 3zm5.3-3c0 3-2.54 5.1-5.3 5.1S6.7 14 6.7 11H5c0 3.41 2.72 6.23 6 6.72V21h2v-3.28c3.28-.48 6-3.3 6-6.72h-1.7z",
  call: "M6.62 10.79a15.1 15.1 0 0 0 6.59 6.59l2.2-2.2c.27-.27.67-.36 1.02-.24 1.12.37 2.33.57 3.57.57.55 0 1 .45 1 1V20c0 .55-.45 1-1 1A17 17 0 0 1 3 4c0-.55.45-1 1-1h3.5c.55 0 1 .45 1 1 0 1.25.2 2.45.57 3.57.11.35.03.74-.25 1.02l-2.2 2.2z",
  keyboard: "M20 5H4c-1.1 0-1.99.9-1.99 2L2 17c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V7c0-1.1-.9-2-2-2zm-9 3h2v2h-2V8zm0 3h2v2h-2v-2zM8 8h2v2H8V8zm0 3h2v2H8v-2zm-1 2H5v-2h2v2zm0-3H5V8h2v2zm9 7H8v-2h8v2zm0-4h-2v-2h2v2zm0-3h-2V8h2v2zm3 3h-2v-2h2v2zm0-3h-2V8h2v2z",
  pin: "M12 2a7 7 0 0 0-7 7c0 5.25 7 13 7 13s7-7.75 7-13a7 7 0 0 0-7-7zm0 9.5A2.5 2.5 0 1 1 12 6.500a2.500 2.500 0 0 1 0 5z",
  plus: "M19 13h-6v6h-2v-6H5v-2h6V5h2v6h6z", minus: "M19 13H5v-2h14z", play: "M8 5v14l11-7z", stop: "M6 6h12v12H6z",
  back: "M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20z",
  route: "M12 2 4.500 20.290l.71.71L12 18l6.790 3 .71-.71z",
  walk: "M13.5 5.5c1.1 0 2-.9 2-2s-.9-2-2-2-2 .9-2 2 .9 2 2 2zM9.8 8.9 7 23h2.1l1.8-8 2.1 2v6h2v-7.5l-2.1-2 .6-3C14.8 12 16.8 13 19 13v-2c-1.9 0-3.5-1-4.3-2.4l-1-1.6c-.4-.6-1-1-1.7-1-.3 0-.5.1-.8.1L6 8.3V13h2V9.6l1.8-.7",
  cycle: "M15.5 5.5c1.1 0 2-.9 2-2s-.9-2-2-2-2 .9-2 2 .9 2 2 2zM5 12c-2.8 0-5 2.2-5 5s2.2 5 5 5 5-2.2 5-5-2.2-5-5-5zm0 8.5c-1.9 0-3.5-1.6-3.5-3.5s1.6-3.5 3.5-3.5 3.5 1.6 3.5 3.5-1.6 3.5-3.5 3.5zm5.8-10 2.4-2.4.8.8c1.3 1.3 3 2.1 5.1 2.1V9c-1.5 0-2.7-.6-3.6-1.5l-1.9-1.9c-.5-.4-1-.6-1.6-.6s-1.1.2-1.4.6L7.8 8.4c-.4.4-.6.9-.6 1.4 0 .6.2 1.1.6 1.4L11 14v5h2v-6.2l-2.2-2.3zM19 12c-2.8 0-5 2.2-5 5s2.2 5 5 5 5-2.2 5-5-2.2-5-5-5zm0 8.5c-1.9 0-3.5-1.6-3.5-3.5s1.6-3.5 3.5-3.5 3.5 1.6 3.5 3.5-1.6 3.5-3.5 3.5z",
  bike: "M20 11c-.18 0-.36.03-.53.05L17.41 9H20V6l-3.72 1.86L13.41 5H9v2h3.59l2 2H11l-4 2-2-2H0v2h4c-2.21 0-4 1.79-4 4s1.79 4 4 4 4-1.79 4-4l2 2h3l3.49-6.1 1.01 1.01C16.59 12.64 16 13.75 16 15c0 2.21 1.79 4 4 4s4-1.79 4-4-1.79-4-4-4zM4 17c-1.1 0-2-.9-2-2s.9-2 2-2 2 .9 2 2-.9 2-2 2zm16 0c-1.1 0-2-.9-2-2s.9-2 2-2 2 .9 2 2-.9 2-2 2z",
  car: "M18.92 6.01C18.72 5.42 18.16 5 17.5 5h-11c-.66 0-1.21.42-1.42 1.01L3 12v8c0 .55.45 1 1 1h1c.55 0 1-.45 1-1v-1h12v1c0 .55.45 1 1 1h1c.55 0 1-.45 1-1v-8l-2.08-5.99zM6.5 16c-.83 0-1.5-.67-1.5-1.5S5.67 13 6.5 13s1.5.67 1.5 1.5S7.33 16 6.5 16zm11 0c-.83 0-1.5-.67-1.5-1.5s.67-1.5 1.5-1.5 1.5.67 1.5 1.5-.67 1.5-1.5 1.5zM5 11l1.5-4.5h11L19 11H5z",
  bell: "M12 22c1.1 0 2-.9 2-2h-4c0 1.1.89 2 2 2zm6-6v-5c0-3.07-1.64-5.64-4.5-6.32V4c0-.83-.67-1.5-1.5-1.5s-1.5.67-1.5 1.5v.68C7.63 5.36 6 7.92 6 11v5l-2 2v1h16v-1l-2-2z",
  person: "M12 12c2.21 0 4-1.79 4-4s-1.79-4-4-4-4 1.79-4 4 1.79 4 4 4zm0 2c-2.67 0-8 1.34-8 4v2h16v-2c0-2.66-5.33-4-8-4z",
  check: "M9 16.17 4.83 12l-1.42 1.41L9 19 21 7l-1.41-1.41z",
  chat: "M20 2H4c-1.1 0-2 .9-2 2v18l4-4h14c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2zM6 9h12v2H6V9zm8 5H6v-2h8v2zm4-6H6V6h12v2z",
  camera: "M12 15.2a3.2 3.2 0 1 0 0-6.4 3.2 3.2 0 0 0 0 6.4zM9 2 7.17 4H4c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V6c0-1.1-.9-2-2-2h-3.17L15 2H9zm3 15c-2.76 0-5-2.24-5-5s2.24-5 5-5 5 2.24 5 5-2.24 5-5 5z",
  send: "M2.01 21 23 12 2.01 3 2 10l15 2-15 2z",
  close: "M19 6.41 17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z",
  photos: "M22 16V4c0-1.1-.9-2-2-2H8c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2zm-11-4 2.03 2.71L16 11l4 5H8l3-4zM2 6v14c0 1.1.9 2 2 2h14v-2H4V6H2z",
  lock: "M18 8h-1V6c0-2.76-2.24-5-5-5S7 3.24 7 6v2H6c-1.1 0-2 .9-2 2v10c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V10c0-1.1-.9-2-2-2zm-6 9c-1.1 0-2-.9-2-2s.9-2 2-2 2 .9 2 2-.9 2-2 2zm3.1-9H8.9V6c0-1.71 1.39-3.1 3.1-3.1 1.71 0 3.1 1.39 3.1 3.1v2z",
  whatsapp: "M12 3a9 9 0 0 0-7.8 13.5L3 21l4.6-1.2A9 9 0 1 0 12 3zm0 1.8a7.2 7.2 0 1 1-3.7 13.4l-.3-.2-2.7.7.7-2.6-.2-.3A7.2 7.2 0 0 1 12 4.8zM9.2 7.6c-.2-.4-.4-.4-.6-.4h-.5c-.2 0-.5.1-.7.3-.3.3-.9.9-.9 2.2s.9 2.5 1 2.7c.1.2 1.8 2.9 4.5 3.9 2.2.9 2.7.7 3.2.7.5 0 1.6-.7 1.8-1.3.2-.6.2-1.2.2-1.3-.1-.1-.3-.2-.6-.3l-1.9-.9c-.3-.1-.5-.1-.7.1l-.8 1c-.1.2-.3.2-.6.1-.3-.1-1.1-.4-2.1-1.3-.8-.7-1.3-1.5-1.4-1.8-.1-.3 0-.4.1-.5l.4-.5.3-.4c.1-.2 0-.3 0-.5z",
  bed: "M7 13c1.66 0 3-1.34 3-3S8.66 7 7 7s-3 1.34-3 3 1.34 3 3 3zm12-6h-8v7H3V5H1v15h2v-3h18v3h2v-9c0-2.21-1.79-4-4-4z",
  people: "M16 11c1.66 0 2.99-1.34 2.99-3S17.66 5 16 5s-3 1.34-3 3 1.34 3 3 3zm-8 0c1.66 0 2.99-1.34 2.99-3S9.66 5 8 5 5 6.34 5 8s1.34 3 3 3zm0 2c-2.33 0-7 1.17-7 3.5V19h14v-2.5C15 14.17 10.33 13 8 13zm8 0c-.29 0-.62.02-.97.05 1.16.84 1.97 1.97 1.97 3.45V19h6v-2.5c0-2.33-4.67-3.5-7-3.5z",
  share: "M18 16.08c-.76 0-1.44.3-1.96.77L8.91 12.7c.05-.23.09-.46.09-.7s-.04-.47-.09-.7l7.05-4.11A2.99 2.99 0 0 0 21 5a3 3 0 1 0-5.91.7L8.04 9.81A3 3 0 1 0 6 15c.79 0 1.5-.31 2.04-.81l7.12 4.16c-.05.21-.08.43-.08.65a2.92 2.92 0 1 0 2.92-2.92z",
};
function icon(name, size = 22) {
  const s = document.createElementNS("http://www.w3.org/2000/svg", "svg");
  s.setAttribute("viewBox", "0 0 24 24");
  s.setAttribute("width", size);
  s.setAttribute("height", size);
  s.setAttribute("aria-hidden", "true");
  s.innerHTML = `<path fill="currentColor" d="${ICONS[name]}"/>`;
  return s;
}

/** A heading whose words come up one after another, like rows being cast on. */
function rising(text, style = "big") {
  const el = h("h1", { className: "rising " + style, "aria-label": text.replace("\n", " ") });
  let turn = 0;
  text.split("\n").forEach((line, i) => {
    if (i) el.append(h("br"));
    for (const word of line.split(" ")) {
      const inner = h("span", {}, word);
      inner.style.animationDelay = 60 + turn++ * 55 + "ms";
      el.append(h("span", { className: "word", "aria-hidden": "true" }, inner), " ");
    }
  });
  return el;
}

/** Digits that roll like a counter when they change. */
function rolling(style) {
  const el = h("span", { className: "rolling " + style });
  let shown = null;
  el.put = n => {
    if (n === shown) return;
    const down = shown !== null && n < shown, text = String(n), same = shown !== null && String(shown).length === text.length;
    shown = n;
    el.setAttribute("aria-label", text);
    if (!same) return el.replaceChildren(...[...text].map(d => h("span", { className: "digit", "aria-hidden": "true" }, h("span", {}, d))));
    [...text].forEach((d, i) => {
      const slot = el.children[i], old = slot.lastElementChild;
      if (old.textContent === d) return;
      const fresh = h("span", {}, d);
      slot.replaceChildren(old, fresh);
      if (isCalm()) return old.remove();
      const way = down ? 1 : -1;
      fresh.animate([{ transform: `translateY(${way * 100}%)`, opacity: 0 }, { transform: "none", opacity: 1 }], { duration: 420, easing: "cubic-bezier(.2,1.3,.4,1)" });
      old.classList.add("leaving");
      old.animate([{ transform: "none", opacity: 1 }, { transform: `translateY(${way * -100}%)`, opacity: 0 }], { duration: 180, fill: "forwards" }).onfinish = () => old.remove();
    });
  };
  return el;
}

function button(kind, text, onclick, ico) {
  return h("button", { className: kind, type: "button", onclick: e => { navigator.vibrate?.(12); onclick(e); } }, ico && icon(ico), h("span", {}, text));
}
const main = (text, f, ico) => button("patch main", text, f, ico);
const quiet = (text, f, ico) => button("patch quiet", text, f, ico);
const link = (text, f) => button("link", text, f);
const go = (text, url, ico) => h("a", { className: "patch quiet", href: url, target: "_blank", rel: "noopener" }, icon(ico), h("span", {}, text));
/** A sweater's button with a word under it. [does] is a link or what a tap does; [title] says more, such as the number it calls. */
function tool(ico, word, does, title) {
  const face = h("span", { className: "round" }, icon(ico, 24)), label = h("span", {}, word), kids = [face, label], url = typeof does === "string";
  const el = url ? h("a", { className: "tool", href: does, ...(does.startsWith("http") && { target: "_blank", rel: "noopener" }) }, kids)
    : h("button", { className: "tool", type: "button", onclick: e => { navigator.vibrate?.(12); does(e); } }, kids);
  if (title) { el.title = title; el.setAttribute("aria-label", `${word}: ${title}`); }
  return Object.assign(el, { face, label });
}
const tools = (...list) => h("div", { className: "tools" }, list.flat());
/** From a link opened in a browser on Android: over to the app. */
const appPatch = () => core.appLink && h("a", { className: "patch quiet", href: core.appLink.open ?? core.appLink.get }, h("span", {}, core.appLink.open ? t.openInApp : t.getApp));
const note = (text, cls = "") => h("p", { className: "note " + cls }, text);
const body = (text, cls = "") => h("p", { className: "body " + cls }, text);
const rule = () => h("hr");
const field = (label, input, help) => h("label", { className: "field" }, h("span", {}, label), input, help);
/** For what is hard to undo: the first tap asks, the second does it. */
function sure(label, f, ask = t.sure) {
  let armed = null;
  const b = h("button", { type: "button", className: "link small", onclick: () => {
    if (armed) { clearTimeout(armed); armed = null; return f(); }
    b.textContent = ask;
    b.classList.add("warn");
    armed = setTimeout(() => { armed = null; b.textContent = label; b.classList.remove("warn"); }, 4000);
  } }, label);
  return b;
}
// Google Maps, from wherever the volunteer is to the spot the report was sent from, the way they travel.
const MODES = { foot: "walking", cycle: "bicycling", bike: "two-wheeler", car: "driving" };
const directions = p => `https://www.google.com/maps/dir/?api=1&destination=${p.lat},${p.lng}${MODES[S.travel] ? "&travelmode=" + MODES[S.travel] : ""}`;
/** Present on every reporting screen: danger never waits for the app. */
const emergencyBar = () => h("a", { className: "emergency", href: "tel:112" }, h("span", {}, t.notWaking), h("b", {}, icon("call", 18), t.call112));
const short = () => innerHeight < 700 && !stage.wide;
const ballSize = () => short() ? 88 : 124;

function ballButton(ico, label, f) {
  const size = ballSize(), ball = yarnBall(size);
  const el = h("button", { className: "ball", type: "button", "aria-label": label, onclick: f }, ball.canvas, icon(ico, size * .3));
  el.style.width = el.style.height = size + "px";
  return [el, ball];
}

// ------------------------------------------------------------ scenes ---

// Drawn for Raat (design/lottie). The player and each scene load only when a volunteer screen shows one,
// so someone reporting never downloads them. If they can't load, the screen simply has no picture.
const PLAYER = "vendor/lottie_light.min.js", SCENE = name => `lottie/${name}.json`;
let player = null, playing = [];
const loadPlayer = () => player ??= new Promise((done, fail) =>
  document.head.append(h("script", { src: PLAYER, onload: () => done(window.lottie), onerror: () => { player = null; fail(); } })));

/**
 * Plays its intro once and then loops, or plays a part once and holds. box.play() switches part, as a
 * permission page does when the answer comes. With motion turned down it shows the end of the part, still.
 */
function lottie(name, size, want = {}) {
  const box = h("div", { className: "anim", "aria-hidden": "true" });
  box.style.width = box.style.height = size + "px";
  let a = null, data = null, then = null;
  const mark = n => n && data.markers?.find(m => m.cm === n), seg = m => [m.tm, m.tm + m.dr];
  const run = () => {
    if (then) { a.removeEventListener("complete", then); then = null; }
    const { intro, loop, once } = want, end = mark(intro) || mark(once);
    if (isCalm()) return a.goToAndStop(end ? end.tm + end.dr - 1 : 0, true);
    if (mark(once)) { a.loop = false; return a.playSegments(seg(mark(once)), true); }
    const keepGoing = () => { a.loop = true; mark(loop) ? a.playSegments(seg(mark(loop)), true) : a.goToAndPlay(0, true); };
    if (!mark(intro)) return keepGoing();
    a.loop = false;
    then = () => { a.removeEventListener("complete", then); then = null; keepGoing(); };
    a.addEventListener("complete", then);
    a.playSegments(seg(mark(intro)), true);
  };
  box.play = next => { want = next; if (a) run(); };
  Promise.all([loadPlayer(), fetch(SCENE(name)).then(r => r.ok ? r.json() : Promise.reject(r.status))]).then(([lib, json]) => {
    if (!box.isConnected) return;
    data = json;
    a = lib.loadAnimation({ container: box, renderer: "svg", loop: false, autoplay: false, animationData: data });
    playing.push(a);
    run();
  }, () => box.remove());
  return box;
}

const SCENES = { location: "location", mic: "voice", notify: "notify" };
const permState = (k, since) => S.perms[k] === "on" ? "yes" : (S.perms.answers[k] ?? 0) > since ? "no" : "ask";

/**
 * One permission on a page of its own. While asking, its scene loops; once the browser's question is
 * answered it plays yes or no and holds, and the words say what happens now. A no is never a dead end:
 * Next carries on, and the way around it is said.
 */
function permPage(k, words, allow, next, before = []) {
  const since = S.perms.answers[k] ?? 0, scene = lottie(SCENES[k], short() ? 150 : 200, { loop: "ask" });
  const said = h("div", { className: "stack", role: "status" }), yes = main(t.permAllow, allow), skip = link(t.notNow, next);
  const on = main(t.obNext, next), again = link(t.tryAgain, allow);
  let was = null;
  return {
    top: [...before, scene, said], bottom: [yes, skip, on, again],
    update() {
      const now = permState(k, since);
      if (now !== was) {
        if (was !== null || now !== "ask") scene.play(now === "ask" ? { loop: "ask" } : { once: now });
        was = now;
        said.replaceChildren(rising(words[now]), body(words[now + "Why"], "soft"));
      }
      hide(yes, now !== "ask"); hide(skip, now !== "ask"); hide(on, now === "ask"); hide(again, now !== "no");
    },
  };
}

const shownPhone = n => n.length === 10 ? `${n.slice(0, 5)} ${n.slice(5)}` : n.length === 12 && n.startsWith("91") ? `+91 ${n.slice(2, 7)} ${n.slice(7)}` : n.length > 10 ? "+" + n : n;
const dialPhone = n => n.length > 10 ? "+" + n : n;
const whatsappPhone = n => n.length === 10 ? "91" + n : n;
const digits = s => s.replace(/\D/g, "").length;

/** Changes only what differs, so nothing on the page restarts. */
const text = (el, value) => { if (el.textContent !== value) el.textContent = value; };
const hide = (el, hidden) => { el.hidden = hidden; };

function blankets(get, change) {
  const n = rolling("big pink"), less = h("button", { className: "round", type: "button", "aria-label": t.fewer, onclick: () => change(get() - 1) }, icon("minus", 24));
  const more = h("button", { className: "round", type: "button", "aria-label": t.more, onclick: () => change(get() + 1) }, icon("plus", 24));
  const el = h("div", { className: "stepper" }, less, n, more);
  el.update = (fixed, max = 50) => { n.put(get()); hide(less, fixed); hide(more, fixed); less.disabled = get() <= 0; more.disabled = get() >= max; };
  return el;
}

// ----------------------------------------------------------- dashboard ---

const BUCKETS = ["emergency", "need", "asking", "going", "helped", "ended"];
const bucket = r => r.status === "EMERGENCY" ? "emergency" : r.status === "UNFILLED" ? "need"
  : r.status === "CLAIMED" || r.status === "ARRIVED" ? "going"
  : r.status === "RESOLVED" ? (r.outcome === "BLANKET" || r.outcome === "SHELTER" ? "helped" : "ended") : "asking";
const summary = r => S.lang === "hi" ? r.summaryHi : r.summaryEn;
/** Minutes since a time on the server's clock, counting on from when the dashboard was fetched. */
const ago = at => Math.max(0, Math.floor(((S.org?.now ?? Date.now() / 1000) + (Date.now() - S.orgAt) / 1000 - at) / 60));

/** The NGO's area drawn as a knitting chart: one square for every few hundred metres, a heavier line every ten. */
function chart(pick) {
  const NS = "http://www.w3.org/2000/svg", svg = document.createElementNS(NS, "svg");
  const make = (tag, attrs = {}, ...kids) => {
    const el = document.createElementNS(NS, tag);
    for (const [k, v] of Object.entries(attrs)) if (k.startsWith("on")) el.addEventListener(k.slice(2), v); else el.setAttribute(k, v);
    el.append(...kids);
    return el;
  };
  const empty = note(""), scale = h("p", { className: "scale" }), key = h("p", { className: "key" });
  const el = h("div", { className: "map", role: "img" }, svg, empty, scale, key);
  let last = null;
  new ResizeObserver(() => last && put(...last)).observe(el);
  svg.addEventListener("click", e => { if (e.target === svg || e.target.classList.contains("grid")) pick(null); });

  function put(o, reports, sel) {
    last = [o, reports, sel];
    el.setAttribute("aria-label", t.mapLabel);
    key.replaceChildren(h("span", { className: "v" }, t.legendVolunteer), h("span", { className: "s" }, t.legendShelter));
    const W = el.clientWidth, H = el.clientHeight, vols = o.members.filter(m => m.lat !== undefined), all = [...reports, ...o.shelters, ...vols];
    text(empty, o.hasArea ? (all.length ? "" : t.quiet(o.hours)) : t.noArea);
    hide(empty, !empty.textContent);
    svg.setAttribute("viewBox", `0 0 ${W} ${H}`);
    if (!W || !H || !all.length) return svg.replaceChildren();
    const lats = all.map(p => +p.lat), lngs = all.map(p => +p.lng);
    const lat0 = (Math.min(...lats) + Math.max(...lats)) / 2, lng0 = (Math.min(...lngs) + Math.max(...lngs)) / 2;
    const kx = 111320 * Math.cos(lat0 * Math.PI / 180), ky = 110540;
    const spanX = Math.max(3000, (Math.max(...lngs) - Math.min(...lngs)) * kx), spanY = Math.max(3000, (Math.max(...lats) - Math.min(...lats)) * ky);
    const pad = 44, k = Math.min((W - 2 * pad) / spanX, (H - 2 * pad) / spanY);  // pixels per metre
    const at = p => [W / 2 + (p.lng - lng0) * kx * k, H / 2 - (p.lat - lat0) * ky * k];
    const step = [50, 100, 250, 500, 1000, 2500].find(m => m * k >= 11) ?? 5000;
    let fine = "", heavy = "";
    const lines = (from, to, dir) => {
      for (let i = Math.ceil(from / step); i * step <= to; i++) {
        const v = (dir === "x" ? W / 2 + i * step * k : H / 2 - i * step * k).toFixed(1);
        const d = dir === "x" ? `M${v} 0V${H}` : `M0 ${v}H${W}`;
        if (i % 10 === 0) heavy += d; else fine += d;
      }
    };
    lines(-W / 2 / k, W / 2 / k, "x");
    lines(-H / 2 / k, H / 2 / k, "y");
    const metres = step * 10;
    text(scale, metres >= 1000 ? `${metres / 1000} km` : `${metres} m`);
    scale.style.width = metres * k + "px";

    const marks = [make("path", { d: fine, class: "grid fine" }), make("path", { d: heavy, class: "grid heavy" })];
    for (const s of o.shelters) {
      const [x, y] = at(s);
      marks.push(make("g", { class: "shelter", transform: `translate(${x.toFixed(1)} ${y.toFixed(1)})` },
        make("title", {}, `${s.name}: ${t.nBeds(s.beds)}`), make("path", { d: "M-8 0L0-8L8 0V8H-8Z" }),
        make("text", { y: 22, "text-anchor": "middle" }, s.name), make("text", { y: 37, "text-anchor": "middle", class: "beds" }, t.nBeds(s.beds))));
    }
    for (const r of reports) {  // a volunteer on their way: a strand of yarn to the person
      const v = r.volunteerId && vols.find(m => m.id === r.volunteerId);
      if (v && bucket(r) === "going") {
        const [x1, y1] = at(v), [x2, y2] = at(r);
        marks.push(make("path", { class: "strand", d: `M${x1} ${y1}Q${(x1 + x2) / 2 + (y2 - y1) * .2} ${(y1 + y2) / 2 - (x2 - x1) * .2} ${x2} ${y2}` }));
      }
    }
    for (const v of vols) {
      const [x, y] = at(v);
      marks.push(make("rect", { class: "volunteer" + (v.job ? " busy" : ""), x: x - 5, y: y - 5, width: 10, height: 10, transform: `rotate(45 ${x} ${y})` },
        make("title", {}, v.name)));
    }
    const order = r => (r.id === sel ? 9 : 0) + ["ended", "helped", "going", "asking", "need", "emergency"].indexOf(bucket(r));
    for (const r of [...reports].sort((a, b) => order(a) - order(b))) {
      const [x, y] = at(r), b = bucket(r), chosen = r.id === sel;
      marks.push(make("g", { class: `report k-${b}${chosen ? " chosen" : ""}`, transform: `translate(${x.toFixed(1)} ${y.toFixed(1)})`, tabindex: 0, role: "button",
        "aria-label": `${t.bucket[b]}: ${summary(r)}`, onclick: () => pick(r.id), onkeydown: e => { if (e.key === "Enter" || e.key === " ") pick(r.id); } },
      (b === "need" || b === "emergency") && !chosen ? make("circle", { r: 9, class: "pulse" }) : "",
      make("circle", { r: 18, class: "hit" }), make("circle", { r: chosen ? 10 : 7, class: "dot" })));
    }
    svg.replaceChildren(...marks);
  }
  return { el, put, tip() {} };
}

/**
 * The NGO's area on the real map: shelters, volunteers, and tonight's reports, which open when tapped. A volunteer
 * on their way is joined to the person by a strand. Without a map the knitting chart stands in.
 */
function areaMap(pick) {
  if (!hasMap()) return chart(pick);
  const host = h("div", { className: "gl" }), empty = note(""), key = h("p", { className: "key" }), tipEl = h("p", { className: "tip", hidden: true });
  const el = h("div", { className: "map real" }, host, empty, key, tipEl);
  let gl = null, map = null, ready = false, last = null, framed = "", chosen = null;
  const marks = new Map();
  plainMap(host).then(r => {
    if (!r) return;
    ({ gl, map } = r);
    map.on("load", () => {
      // Round a picked report whose exact spot this NGO is not shown.
      map.addSource("dm-rough", { type: "geojson", data: { type: "FeatureCollection", features: [] } });
      map.addLayer({ id: "dm-rough", type: "fill", source: "dm-rough", slot: "top", paint: { "fill-color": "#FF86B4", "fill-opacity": .22, "fill-emissive-strength": 1 } });
      map.addSource("dm-strands", { type: "geojson", data: { type: "FeatureCollection", features: [] } });
      map.addLayer({ id: "dm-strands", type: "line", source: "dm-strands", slot: "top", layout: { "line-cap": "round" },
        paint: { "line-color": "#FF86B4", "line-width": 3, "line-dasharray": [0.5, 2], "line-emissive-strength": 1 } });
      ready = true;
      if (last) put(...last);
    });
    map.on("click", e => { if (e.originalEvent.target === map.getCanvas()) pick(null); });
    // The list beside it opening or closing changes its size, which would leave the picked report at an edge.
    map.on("resize", () => {
      const r = last && last[1].find(x => x.id === last[2]);
      if (r) map.jumpTo({ center: [+r.lng, +r.lat], zoom: Math.max(map.getZoom(), 14) });
    });
  }).catch(() => {});

  function put(o, reports, sel) {
    last = [o, reports, sel];
    el.setAttribute("aria-label", t.mapLabel);
    const vols = o.members.filter(m => m.lat !== undefined), all = [...reports, ...o.shelters, ...vols];
    key.replaceChildren(h("span", { className: "v" }, t.legendVolunteer));
    hide(key, !vols.length);
    text(empty, o.hasArea ? "" : t.noArea);
    hide(empty, !empty.textContent);
    if (!ready) return;
    const want = new Map();
    for (const s of o.shelters) want.set("s" + s.id, { p: s, cls: "dm-shelter", label: s.name, sub: t.nBeds(s.beds), title: `${s.name}: ${t.nBeds(s.beds)}` });
    for (const v of vols) want.set("v" + v.id, { p: v, cls: "dm-vol" + (v.job ? " busy" : ""), title: v.name });
    // Rough spots fall on a grid: those on the same point stand in a ring round it, so each can be tapped.
    const at = r => r.radiusM && `${r.lat},${r.lng}`, spot = r => {
      if (!at(r)) return [0, 0];
      const same = reports.filter(x => at(x) && at(x) === at(r)), i = same.indexOf(r), a = i / same.length * 2 * Math.PI, d = same.length > 1 ? 11 + 2 * same.length : 0;
      return [Math.round(Math.sin(a) * d), Math.round(-Math.cos(a) * d)];
    };
    for (const r of reports) want.set("r" + r.id, { p: r, off: spot(r), cls: `dm-rep k-${bucket(r)}${r.id === sel ? " chosen" : ""}`, title: `${t.bucket[bucket(r)]}: ${summary(r)}`, r });
    for (const [k, m] of marks) if (!want.has(k)) { m.remove(); marks.delete(k); }
    for (const [k, w] of want) {
      let m = marks.get(k);
      if (!m) {
        const dom = h("div", {}, h("i"), h("b"));
        if (w.r) {
          dom.tabIndex = 0;
          dom.setAttribute("role", "button");
          dom.addEventListener("click", e => { e.stopPropagation(); pick(w.r.id); });
          dom.addEventListener("keydown", e => { if (e.key === "Enter" || e.key === " ") pick(w.r.id); });
        }
        m = new gl.Marker({ element: dom }).setLngLat([+w.p.lng, +w.p.lat]).addTo(map);
        marks.set(k, m);
      } else m.setLngLat([+w.p.lng, +w.p.lat]);
      m.setOffset(w.off ?? [0, 0]);
      const dom = m.getElement(), b = dom.children[1];
      dom.firstChild.className = "dm " + w.cls;
      dom.title = w.title;
      if (w.r) dom.setAttribute("aria-label", w.title);
      dom.style.zIndex = w.r ? (w.r.id === sel ? 9 : 3) : 1;
      b.replaceChildren(...(w.label ? [w.label, h("small", {}, w.sub ?? "")] : []));
    }
    const strands = reports.flatMap(r => {
      const v = r.volunteerId && vols.find(m => m.id === r.volunteerId);
      return v && bucket(r) === "going" ? [{ type: "Feature", properties: {}, geometry: { type: "LineString", coordinates: [[+v.lng, +v.lat], [+r.lng, +r.lat]] } }] : [];
    });
    map.getSource("dm-strands")?.setData({ type: "FeatureCollection", features: strands });
    // Frame everything when what is on the map changes; follow a report when one is picked.
    const ids = [...want.keys()].sort().join();
    if (ids !== framed && all.length) {
      framed = ids;
      const b = new gl.LngLatBounds();
      all.forEach(p => b.extend([+p.lng, +p.lat]));
      map.fitBounds(b, { padding: 80, maxZoom: 13.5, duration: 900 });
    }
    const r = sel && reports.find(x => x.id === sel);
    map.getSource("dm-rough")?.setData({ type: "FeatureCollection", features: r?.radiusM ? [circle(+r.lat, +r.lng, r.radiusM)] : [] });
    if (r && chosen !== sel) map.easeTo({ center: [+r.lng, +r.lat], zoom: Math.max(map.getZoom(), 14), duration: 700 });
    chosen = sel;
  }
  const tip = s => { text(tipEl, s); hide(tipEl, !s || !empty.hidden); };
  return { el, put, tip };
}

/**
 * Where a shelter is. Search an address or landmark (Amazon Location suggests places), tap the map, or drag the pin
 * onto the shelter; or use where you stand. The address under the pin is shown, so the coordinator can check it.
 */
function placePicker(changed) {
  let at = null, timer = 0, n = 0, map = null, gl = null, pin = null, active = -1, found = [];
  const input = h("input", { type: "search", autocomplete: "off", placeholder: t.placeSearch, "aria-label": t.placeSearch,
    role: "combobox", "aria-autocomplete": "list", "aria-expanded": "false", "aria-controls": "place-list" });
  const list = h("ul", { className: "suggest", id: "place-list", role: "listbox", hidden: true });
  const host = h("div", { className: "pick-map" }), where = note(t.placeNone);
  const mine = button("patch quiet small", t.placeMine, async () => {
    text(where, t.locating);
    const p = await core.placeHere();
    if (p) put(p.lat, p.lng, null, 15); else text(where, t.locationBlocked);
  }, "pin");
  const el = h("div", { className: "picker" }, h("div", { className: "searchbox" }, icon("pin", 20), input, list), hasMap() && host, where, mine);

  const show = (items, searched = false) => {
    found = items; active = -1;
    list.replaceChildren(...items.map((p, i) => h("li", { role: "option", id: "place-" + i, onmousedown: e => { e.preventDefault(); choose(i); } },
      h("b", {}, p.title), h("small", {}, p.label.replace(p.title + ", ", "")))));
    if (!items.length && searched) list.append(h("li", { className: "none" }, t.placeNoMatch));
    list.hidden = !list.children.length;
    input.setAttribute("aria-expanded", String(!list.hidden));
  };
  const choose = i => {
    const p = found[i];
    if (!p) return;
    n++;
    clearTimeout(timer);
    input.value = p.title;
    show([]);
    put(p.lat, p.lng, p.label, 15);
  };
  input.addEventListener("input", () => {
    clearTimeout(timer);
    const q = input.value.trim();
    if (q.length < 3) return show([]);
    timer = setTimeout(async () => {
      const mine = ++n, c = map?.getZoom() > 8 ? map.getCenter() : at ?? S.place;
      const items = await core.findPlaces(q, c && { lat: c.lat, lng: c.lng ?? c.lon }).catch(() => []);
      if (mine === n && document.activeElement === input) show(items, true);
    }, 320);
  });
  input.addEventListener("keydown", e => {
    if (list.hidden) return;
    if (e.key === "ArrowDown" || e.key === "ArrowUp") {
      e.preventDefault();
      active = (active + (e.key === "ArrowDown" ? 1 : found.length - 1)) % found.length;
      [...list.children].forEach((li, i) => li.setAttribute("aria-selected", String(i === active)));
      input.setAttribute("aria-activedescendant", "place-" + active);
    } else if (e.key === "Enter") { e.preventDefault(); choose(Math.max(0, active)); }
    else if (e.key === "Escape") show([]);
  });
  input.addEventListener("blur", () => setTimeout(() => show([]), 150));

  // The pin: placed by a search, a tap or "where I am", then dragged to the door.
  let naming = 0;
  async function put(lat, lng, label, zoom) {
    at = { lat, lng };
    changed();
    if (pin) pin.setLngLat([lng, lat]);
    else if (map) {
      const dom = h("div", { className: "pick-pin" }, h("i"));
      pin = new gl.Marker({ element: dom, draggable: true, anchor: "bottom" }).setLngLat([lng, lat]).addTo(map);
      pin.on("dragend", () => { const p = pin.getLngLat(); put(p.lat, p.lng); });
    }
    if (map && zoom) map.easeTo({ center: [lng, lat], zoom, duration: 800 });
    if (label) return text(where, t.placeAt(label));
    text(where, t.placeAtPin);
    const mine = ++naming;
    const name = await core.placeName(lat, lng).catch(() => "");
    if (mine === naming && name) text(where, t.placeAt(name));
  }
  return {
    el,
    get at() { return at; },
    open() {
      if (map || !hasMap()) return;
      const near = S.org?.shelters?.[0] ?? S.place;
      plainMap(host, near ? { center: [+near.lng, +near.lat], zoom: 12.5 } : {}).then(r => {
        if (!r) return;
        ({ gl, map } = r);
        map.on("click", e => put(e.lngLat.lat, e.lngLat.lng));
        if (at) put(at.lat, at.lng);
      }).catch(() => {});
    },
    reset() { at = null; input.value = ""; show([]); pin?.remove(); pin = null; text(where, t.placeNone); },
  };
}

// ------------------------------------------------------------- screens ---
// Each returns { top, bottom, update }.

const screens = {
  ask() {
    const pin = h("p", { className: "place" }, icon("pin", 20)), where = h("span"), allow = quiet(t.turnOn, core.locate);
    pin.append(where, allow);
    const field = h("textarea", { maxLength: 600, rows: 5, placeholder: t.typeHint, "aria-label": t.typeHint, oninput: () => { send.disabled = !field.value.trim(); } });
    const send = main(t.send, () => core.sendText(field.value));
    send.disabled = true;
    const about = body(t.askBody, "soft"), mic = note(t.micNeeded, "warn");
    const typed = h("div", { className: "stack" }, send, link(t.cancel, () => core.set({ typing: false })));
    const speak = main(t.tapToSpeak, core.speak, "mic");
    speak.classList.add("tall");
    const spoken = h("div", { className: "stack" }, speak, quiet(t.typeInstead, () => { core.set({ typing: true }); field.focus(); }, "keyboard"),
      rule(), emergencyBar());
    const small = short() || mapped;
    return {
      top: [rising(small ? t.askTitle.replace("\n", " ") : t.askTitle, small ? "mid" : "big"), about, pin, field, mic], bottom: [typed, spoken],
      update() {
        hide(about, S.typing || short());
        speak.disabled = S.busy; hide(field, !S.typing); hide(typed, !S.typing); hide(spoken, S.typing);
        hide(mic, !S.micDenied || S.typing);
        text(where, S.place ? `${t.yourPlace}, ${t.accurateTo(S.place.accuracy)}` : S.blocked ? t.locationBlocked : S.locating ? t.locating : t.locationNeeded);
        pin.classList.toggle("found", !!S.place);
        hide(allow, !!S.place || S.locating || S.blocked);
      },
    };
  },

  listen() {
    const left = rolling("big pink"), [ball, yarn] = ballButton("stop", t.sendNow, core.finishSpeaking);
    stage.ball = ball;
    return {
      top: [h("div", { className: "beside" }, rising(t.listening), !short() && left), ...t.sayThis.map((q, i) => appear(h("p", { className: "strong" }, q), i))],
      bottom: [h("div", { className: "speak" }, h("div", {}, short() && left, h("p", { className: "mid" }, t.sendNow), link(t.cancel, core.cancelSpeaking)), ball)],
      update() {
        const n = Math.max(0, Math.floor(MAX_SECONDS - (Date.now() - S.draft.began) / 1000));
        left.put(n);
        left.classList.toggle("warn", n <= 5);
        yarn.spin = .35 + 1.6 * S.draft.level;
      },
    };
  },

  send() {
    const ball = yarnBall(148, true);
    ball.spin = 2.2;
    return { middle: true, top: [ball.canvas, rising(t.sending), note(t.sendingBody)], bottom: [] };
  },

  failed() {
    const why = S.draft.why, again = why === "NETWORK" || why === "LOCATION";
    return {
      top: [h("div", { role: "alert" }, rising(t.fail[why], "mid")), why === "LOCATION" && S.blocked && note(t.locationBlocked, "warn")],
      bottom: [main(t.retry, again ? core.retry : core.discard), again && link(t.cancel, core.discard), rule(), emergencyBar()],
    };
  },

  track() {
    const said = h("div", { role: "status", className: "stack tight" }), merged = note(t.mergedNote, "warn");
    const steps = timeline(), card = understoodCard(), talk = chatButton();
    const again = main(t.newReport, core.newReport), leave = note(t.keepWatching), danger = h("div", { className: "stack" }, rule(), emergencyBar());
    // Asked after sending, never before: nothing stands between seeing someone and reporting them.
    const phone = h("input", { type: "tel", maxLength: 16, autocomplete: "tel", inputMode: "tel", oninput: () => open.update() });
    const phoneHelp = note(t.cbWho), share = quiet(t.cbShare, () => core.setCallback(phone.value), "call");
    const shared = body(""), takeBack = link(t.cbTakeBack, () => core.setCallback(""));
    const asking = h("div", { className: "stack" }, h("p", { className: "strong" }, t.cbAsk), field(t.yourPhone, phone, phoneHelp), share);
    const given = h("div", { className: "stack" }, shared, note(t.cbWho), takeBack);
    const callback = h("div", { className: "stack" }, rule(), asking, given);
    let key = null, minutes = null, amount = null, line = null;
    return {
      top: [said, merged, talk, card, steps, callback], bottom: [again, leave, danger],
      update() {
        const r = S.report, over = core.finished(r);
        minutes = r.status === "CLAIMED" ? minutesLeft(r) : 0;
        const [title, about] = headline(r), now = title + (minutes >= 1);
        if (now !== key) {
          key = now;
          amount = minutes >= 1 ? rolling("huge pink") : null;
          line = body("", "soft");
          said.replaceChildren(...[amount && h("div", { className: "amount" }, amount, h("span", { className: "mid pink" }, t.minutes)), rising(title), minutes < 1 && line].filter(Boolean));
        }
        amount?.put(minutes);
        text(line, about);
        hide(merged, !r.merged);
        steps.put(r);
        talk.put(r.chat);
        card.put(r);
        hide(card, S.report.emergency && r.status === "EMERGENCY");
        hide(again, !over); hide(leave, over); hide(danger, r.status === "RESOLVED");
        hide(callback, over); hide(asking, !!r.callbackPhone); hide(given, !r.callbackPhone);
        if (r.callbackPhone) text(shared, t.cbShared(shownPhone(r.callbackPhone)));
        share.disabled = S.busy || digits(phone.value) < 10; takeBack.disabled = S.busy;
        text(phoneHelp, S.notice === "badPhone" ? t.badPhone : t.cbWho);
        phoneHelp.classList.toggle("warn", S.notice === "badPhone");
      },
    };
  },

  emergency() {
    const place = h("p", { className: "mid" }), send = main(t.emVolunteer, core.volunteerToo), status = h("p", { className: "strong" });
    send.classList.add("deep");
    const ring = h("a", { className: "patch main white", href: "tel:112" }, icon("call"), h("span", {}, t.call112));
    return {
      top: [h("div", { role: "alert" }, rising(short() ? t.emTitle.replace("\n", " ") : t.emTitle), body(t.emBody)), note(t.emTell), place,
        h("p", { className: "strong" }, `${S.report.lat.toFixed(5)}, ${S.report.lng.toFixed(5)}`),
        h("ol", { className: "first-aid" }, t.emSteps.map((s, i) => appear(h("li", {}, s), i + 2))), status],
      bottom: [ring, send, link(t.newReport, core.newReport)],
      update() {
        const r = S.report, waiting = r.status === "EMERGENCY";
        text(place, r.place ?? "");
        hide(send, !waiting);
        send.disabled = S.busy;
        text(status, waiting ? "" : headline(r).join(". "));
      },
    };
  },

  join(again) {
    let count = joinDraft.count;
    // From an NGO's join link the code is already known, and that NGO will want to phone them.
    const linked = !!S.joinCode, org = S.joinOrg;
    // No code: Raat itself checks them, as an NGO would. Whoever approves them needs the number.
    const ready = () => { submit.disabled = S.busy || !name.value.trim() || digits(phone.value) < 10 || (!linked && joinDraft.inNgo && !code.value.trim()); };
    const keep = () => { Object.assign(joinDraft, { name: name.value, code: code.value, phone: phone.value, count }); ready(); };
    const name = h("input", { maxLength: 40, autocomplete: "given-name", oninput: keep, value: joinDraft.name });
    const code = h("input", { maxLength: 40, autocomplete: "off", autocapitalize: "characters", spellcheck: false, className: "code", oninput: keep, value: S.joinCode || joinDraft.code });
    const phone = h("input", { type: "tel", maxLength: 16, autocomplete: "tel", inputMode: "tel", oninput: keep, value: joinDraft.phone });
    const help = note(t.inviteHelp), phoneHelp = note(t.phoneHelp), step = blankets(() => count, n => { count = n; keep(); step.update(false); });
    const submit = main(t.join, async () => {
      // Already joined and back here to fix something: joining again updates it, then on to the next step.
      const before = core.joined();
      await core.join(name.value, linked || joinDraft.inNgo ? code.value : "", count, phone.value);
      if (before && !S.notice) again?.();
    });
    // Asked first, unless they came from an NGO's link: with an NGO, its code; on their own, they help at once.
    if (S.notice === "badInvite") joinDraft.inNgo = true;
    const yes = choice(t.inNgoYes, () => answer(true)), no = choice(t.inNgoNo, () => answer(false));
    const codeField = field(t.inviteCode, code, help), own = note(t.onOwn);
    const rest = h("div", { className: "stack" }, field(t.yourName, name), field(t.yourPhone, phone, phoneHelp),
      h("div", { className: "row between" }, h("p", { className: "strong" }, t.blanketsYouHave), step));
    const sync = () => {
      const known = linked || joinDraft.inNgo !== null;
      yes.setAttribute("aria-pressed", String(joinDraft.inNgo === true));
      no.setAttribute("aria-pressed", String(joinDraft.inNgo === false));
      hide(codeField, linked || joinDraft.inNgo !== true);
      hide(own, linked || joinDraft.inNgo !== false);
      hide(rest, !known);
      hide(submit, !known);
      ready();
    };
    const answer = v => { joinDraft.inNgo = v; sync(); if (v) code.focus(); };
    return {
      top: [rising(org ? t.joinWith(org) : t.joinTitle), body(org ? t.joinOrgBody(org) : t.joinBody, "soft"), appPatch(),
        !linked && h("div", { className: "stack" }, h("h2", { className: "strong" }, t.inNgo), h("div", { className: "choices" }, yes, no), codeField, own),
        rest, !linked && !S.coordinator && link(t.registerNgoLink, () => core.setRegistering(true))],
      bottom: [submit],
      update() {
        for (const [el, code, bad, fine] of [[help, "badInvite", t.badInvite, t.inviteHelp], [phoneHelp, "badPhone", t.badPhone, t.phoneHelp]]) {
          text(el, S.notice === code ? bad : fine);
          el.classList.toggle("warn", S.notice === code);
        }
        step.update(false);
        sync();
      },
    };
  },

  /**
   * The anonymous chat between the volunteer on the job and whoever reported the person: words and photos,
   * never a number. Laid out like a messaging app. Up to four photos wait above the box until Send, each made
   * smaller here and sent as a plain JPEG with nothing but the picture.
   */
  chat() {
    const MAX = 4, volunteerSide = S.tab === "volunteer";
    const list = h("ol", { className: "chat" }), closed = note(t.chatClosed, "warn");
    const empty = h("div", { className: "chat-empty" }, icon("chat", 40), h("p", {}));
    const avatar = h("span", { className: "label light me", "aria-hidden": "true" }), name = h("b", {});
    const bar = h("div", { className: "chat-bar" },
      h("button", { type: "button", className: "round", "aria-label": t.back, onclick: () => core.openChat(false) }, icon("back", 24)),
      avatar, h("div", { className: "who" }, name, h("small", {}, icon("lock", 15), t.chatAnon)));
    let picked = [];  // { url, data: Promise of base64 }
    const tray = h("div", { className: "tray" });
    const showTray = () => {
      tray.replaceChildren(...picked.map((p, i) => h("figure", {}, h("img", { src: p.url, alt: "" }),
        h("button", { type: "button", "aria-label": t.chatRemove, onclick: () => { URL.revokeObjectURL(p.url); picked.splice(i, 1); showTray(); ready(); } }, icon("close", 16)))),
        picked.length ? h("span", { className: "count" }, t.chatPicked(picked.length)) : "");
      hide(tray, !picked.length);
    };
    const ready = () => { send.disabled = S.busy || !input.value.trim() && !picked.length; add.disabled = S.busy || picked.length >= MAX; };
    const input = h("textarea", { rows: 1, maxLength: 500, placeholder: t.chatHint, "aria-label": t.chatHint,
      oninput: () => { input.style.height = "auto"; input.style.height = Math.min(120, input.scrollHeight) + "px"; ready(); },
      onkeydown: e => { if (e.key === "Enter" && !e.shiftKey && matchMedia("(hover: hover)").matches) { e.preventDefault(); send.click(); } } });
    const file = h("input", { type: "file", accept: "image/*", multiple: true, hidden: true, onchange: () => {
      for (const f of [...file.files].slice(0, MAX - picked.length)) picked.push({ url: URL.createObjectURL(f), data: shrink(f).catch(() => null) });
      file.value = "";
      showTray();
      ready();
    } });
    const add = h("button", { type: "button", className: "patch quiet round", "aria-label": t.chatPhotos, onclick: () => file.click() }, icon("photos"));
    const send = h("button", { type: "button", className: "patch main round", "aria-label": t.chatSend, disabled: true, onclick: async () => {
      const words = input.value.trim(), going = picked;
      if (!words && !going.length) return;
      input.value = "";
      input.style.height = "auto";
      picked = [];
      showTray();
      ready();
      const photos = (await Promise.all(going.map(p => p.data))).filter(Boolean);
      going.forEach(p => URL.revokeObjectURL(p.url));
      if (words || photos.length) await core.sendChat(words, photos);
    } }, icon("send"));
    const compose = h("div", { className: "compose" }, add, input, send, file);
    hide(tray, true);
    const shown = new Map();
    let last = null;
    const scroller = () => list.closest(".top");
    const clock = new Intl.DateTimeFormat("en-IN", { hour: "numeric", minute: "2-digit" });
    return {
      head: [bar],
      top: [h("p", { className: "chat-privacy" }, t.chatNote), empty, list],
      bottom: [closed, tray, compose],
      update() {
        const c = core.thread();
        if (!c) return;
        const them = volunteerSide ? t.chatReporter : c.volunteer || "?";
        text(name, them);
        avatar.replaceChildren(volunteerSide ? icon("person", 24) : them.trim()[0]?.toUpperCase() ?? "?");
        text(empty.lastChild, volunteerSide ? t.chatStartVolunteer : t.chatStartReporter(c.volunteer || "?"));
        hide(empty, c.messages.length > 0);
        const box = scroller(), near = box && box.scrollHeight - box.scrollTop - box.clientHeight < 120;
        let added = false;
        for (const m of c.messages) {
          if (shown.has(m.id)) continue;
          // Messages from the same side within a few minutes sit together, with the name only on the first.
          const cont = last && last.mine === m.mine && m.at - last.at < 300;
          const li = h("li", { className: (m.mine ? "mine" : "theirs") + (cont ? " cont" : "") },
            !m.mine && !cont && h("span", { className: "who" }, volunteerSide ? t.chatReporter : c.volunteer),
            m.photo && h("a", { className: "pic", href: m.photo, target: "_blank", rel: "noopener" },
              h("img", { src: m.photo, alt: "", loading: "lazy", onload: () => near && scroller()?.scrollTo(0, 1e9) })),
            m.text && h("p", {}, m.text),
            h("time", {}, clock.format(new Date(m.at * 1000))));
          shown.set(m.id, li);
          list.append(li);
          last = m;
          added = true;
        }
        if (added && (near || shown.size === c.messages.length)) requestAnimationFrame(() => scroller()?.scrollTo(0, 1e9));
        if (c.messages.length) core.remember("read." + threadKey(), c.messages.at(-1).id);
        hide(closed, c.open);
        hide(compose, !c.open);
        hide(tray, !c.open || !picked.length);
        ready();
      },
    };
  },

  /** An NGO signs itself up: its dashboard and join code at once; Raat phones to check it. */
  /** Their email, confirmed with a code, before they join, register an NGO or open a coordinator's link. */
  email() {
    const part = emailPart(true), press = main("", part.press);
    const back = h("button", { className: "round", type: "button", "aria-label": t.back, onclick: () => S.codeTo ? core.otherEmail() : core.dropEmail() }, icon("back", 24));
    return {
      top: [h("div", { className: "stepbar" }, back, S.emailAsk === "join" && dots(0)), part.el],
      bottom: [press],
      update() { part.update(press); },
    };
  },

  register() {
    const ready = () => { submit.disabled = S.busy || name.value.trim().length < 3 || !contact.value.trim() || digits(phone.value) < 10; };
    const name = h("input", { maxLength: 60, autocomplete: "organization", oninput: ready });
    const contact = h("input", { maxLength: 40, autocomplete: "name", oninput: ready });
    const phone = h("input", { type: "tel", maxLength: 16, autocomplete: "tel", inputMode: "tel", oninput: ready });
    const city = h("input", { maxLength: 40, autocomplete: "address-level2" });
    const phoneHelp = note(t.ngoPhoneHelp);
    const submit = main(t.ngoSubmit, () => core.registerNgo(name.value, contact.value, phone.value, city.value));
    return {
      top: [rising(t.ngoTitle), body(t.ngoBody, "soft"), appPatch(), field(t.ngoName, name), field(t.contactName, contact),
        field(t.yourPhone, phone, phoneHelp), field(t.ngoCity, city)],
      bottom: [submit, link(t.cancel, () => core.inApp ? core.leaveApp() : core.setRegistering(false))],
      update() {
        text(phoneHelp, S.notice === "badPhone" ? t.badPhone : t.ngoPhoneHelp);
        phoneHelp.classList.toggle("warn", S.notice === "badPhone");
        ready();
      },
    };
  },

  pending() {
    return { top: [lottie("waiting", 170), rising(t.pendingTitle(S.pending)), body(t.pendingBody, "soft"), note(t.pendingLeave)], bottom: [link(t.otherCode, core.otherCode)] };
  },

  /**
   * The first time Raat opens here: what it is, where they are, then which way in. Reporting goes on to the
   * microphone and then the report page; volunteering goes to the volunteer introduction. Emergency help is on
   * every page, so someone with an emergency is never held up. The language is in the top bar.
   */
  first() {
    const to = n => () => { firstAt = n; draw(); };
    const back = h("div", { className: "stepbar" }, h("button", { className: "round", type: "button", "aria-label": t.back,
      onclick: to(firstAt === 3 ? 2 : firstAt - 1) }, icon("back", 24)));
    if (firstAt === 1) return permPage("location", t.pLocation, core.allowLocation, to(2), [back]);
    if (firstAt === 3) return permPage("mic", t.pMic, core.allowMic, () => core.welcome("report"), [back]);
    if (firstAt === 2) return {
      top: [back, lottie("welcome", short() ? 120 : 160, { loop: "loop" }), rising(t.choiceTitle), body(t.firstBody, "soft")],
      bottom: [main(t.firstReport, to(3)), quiet(t.firstVolunteer, () => core.openTab("volunteer")), emergencyBar()],
    };
    return {
      top: [lottie("welcome", short() ? 150 : 200, { intro: "intro", loop: "loop" }), rising(t.firstTitle), body(t.firstBody, "soft")],
      bottom: [main(t.obStart, to(1)), emergencyBar()],
    };
  },

  /**
   * The volunteer introduction, always the same four steps: details, how they travel, permissions, how a
   * request works. Joining happens on the details page, so a wrong code is caught there; if the page closes
   * after it, the pop-up asks the rest. Back goes one step back; on the first step it leaves for reporting.
   */
  setup() {
    const page = setupPages()[setupAt], bar = stepBar(), next = () => { setupAt++; draw(); };
    if (page === "details") {
      const s = screens.join(() => { setupAt = 1; draw(); });
      return { ...s, top: [bar, ...s.top] };
    }
    if (page === "travel") {
      const part = travelPart(true), go = main(t.obNext, next);
      return { top: [bar, lottie("coming", 160), part.el], bottom: [go], update() { part.update(); go.disabled = !S.travel || S.busy; } };
    }
    if (page === "permissions") {
      // Fixed when the step opens, so allowing one does not make its page vanish under them.
      permsAsking ??= ["location", "notify"].filter(k => !["on", "none"].includes(S.perms[k]));
      const k = permsAsking[permAt];
      if (k) return permPage(k, k === "location" ? t.pLocationDuty : t.pNotify, k === "location" ? core.allowLocation : core.allowNotify,
        () => { if (permAt < permsAsking.length - 1) { permAt++; draw(); } else next(); }, [bar]);
      const part = permsPart(false, true, false);
      return { top: [bar, lottie("permissions", 160), part.el], bottom: [main(t.obNext, next)], update: part.update };
    }
    return { top: [bar, lottie("searching", 160), howPart(true)], bottom: [main(t.obFinish, next)] };
  },

  /** The NGO's coordinator: tonight in their area, who may volunteer, and how many beds are free. */
  ngo() {
    let sec = "tonight", sel = null, seen = null, peopleSeen = null, sheltersSeen = null, feedSeen = null, startSeen = null, painted = 0;
    const off = new Set();  // kinds of report hidden from the map and the list
    const name = h("h1", { className: "mid" }), live = note("", "updated stale");
    const tab = (id, label) => {
      const count = h("span", { className: "count" });
      return Object.assign(h("button", { type: "button", className: "sec", onclick: () => { sec = id; sel = null; paint(); } }, h("span", {}, label), count), { count });
    };
    const secs = { tonight: tab("tonight", t.secTonight), people: tab("people", t.secPeople), shelters: tab("shelters", t.secShelters) };
    const windows = [[12, t.last12], [168, t.last7d]].map(([hours, label]) =>
      Object.assign(h("button", { type: "button", className: "chip", onclick: () => core.setHours(hours) }, label), { hours }));
    const kinds = BUCKETS.map(k => {
      const n = h("span", { className: "n" });
      return Object.assign(h("button", { type: "button", className: "bucket k-" + k, onclick: () => { off.has(k) ? off.delete(k) : off.add(k); paint(); } },
        h("i", { "aria-hidden": "true" }), h("span", {}, t.bucket[k]), n), { n, kind: k });
    });
    const legend = h("div", { className: "legend" }, h("div", { className: "windows" }, windows),
      h("div", { className: "buckets", role: "group", "aria-label": t.showHide }, kinds));
    const map = areaMap(id => { sel = id; paint(); }), feed = h("aside", { className: "feed" });
    const peopleBox = h("div", { className: "manage people-sec" }), sheltersBox = h("div", { className: "manage shelters-sec" });
    // First steps for a new NGO, at the top on a phone and in the left column on a wide screen.
    const startBox = h("div", { className: "start-box" });
    const dash = h("div", { className: "dash" }, h("div", { className: "head" }, name, live, h("nav", { className: "sections" }, Object.values(secs)), startBox),
      legend, map.el, feed, peopleBox, sheltersBox);

    // Volunteers: the join link, who is waiting, who is in.
    const code = h("p", { className: "mid pink code" }), url = note(""), waiting = h("ul", { className: "people" }), joined = h("ul", { className: "people" });
    const none = note(t.noVolunteers), asked = h("div", {}, h("h2", { className: "strong" }, t.waiting), note(t.callFirst), waiting);
    peopleBox.append(h("div", { className: "card" }, note(t.joinLinkNote), code,
      h("div", { className: "row between" }, button("patch main small", t.shareLink, shareJoin, "share"), sure(t.newCode, core.newJoinCode))),
      asked, h("h2", { className: "strong" }, t.volunteers), joined, none);
    // In the Android app this page has no profile of its own.
    if (core.inApp) peopleBox.append(forgetLink());
    const person = m => h("li", {}, h("div", {}, h("p", { className: "strong" }, m.name), m.removedBefore && note(t.removedBefore, "warn"), h("a", { className: "note", href: "tel:" + m.phone }, m.phone),
      note(m.status === "pending" ? t.joinedAgo(ago(m.at)) : [m.job ? t.onJob : m.asked ? t.beingAsked : m.onDuty ? `${t.stOn}, ${t.lastSeenAgo(m.seenMin)}` : t.stOff, t.blanketsN(m.blankets ?? 0)].join(", "))),
    h("div", { className: "acts" }, m.status === "pending" && button("patch quiet small", t.approve, () => core.approve(m.id)), sure(t.remove, () => core.removeMember(m.id))));

    // Shelters: beds free, and adding one where you stand.
    let beds = 0;
    const places = h("ul", { className: "people" }), noPlaces = note(t.noShelters);
    const shelterName = h("input", { maxLength: 60, autocomplete: "off", oninput: () => draw() });
    const shelterPhone = h("input", { type: "tel", maxLength: 16, inputMode: "tel" });
    const step = blankets(() => beds, n => { beds = Math.min(500, n); step.update(false, 500); });
    const place = placePicker(() => draw());
    const addNow = main(t.addShelterNow, async () => {
      const before = S.org?.shelters?.length ?? 0;
      await core.addShelter(shelterName.value, beds, shelterPhone.value, place.at);
      if ((S.org?.shelters?.length ?? 0) > before) { shelterName.value = ""; shelterPhone.value = ""; beds = 0; step.update(false, 500); place.reset(); draw(); }
    });
    const form = h("div", { className: "stack card", hidden: true }, field(t.shelterName, shelterName),
      h("div", { className: "where" }, h("p", { className: "strong" }, t.placeTitle), place.el),
      h("div", { className: "row between" }, h("p", { className: "strong" }, t.bedsFree), step), field(t.shelterPhone, shelterPhone), addNow);
    const openForm = () => { form.hidden = false; open.hidden = true; place.open(); shelterName.focus({ preventScroll: true }); };
    const open = quiet(t.addShelter, openForm, "plus");
    sheltersBox.append(places, noPlaces, open, form);
    const shelter = s => {
      let n = s.beds;
      const keep = button("patch quiet small", t.saveBeds, () => core.shelterBeds(s.id, n));
      const count = blankets(() => n, v => { n = Math.min(500, v); count.update(false, 500); keep.hidden = n === s.beds; });
      count.update(false, 500);
      keep.hidden = true;
      return h("li", { className: "column" }, h("p", { className: "strong" }, s.name), h("div", { className: "row between" }, note(t.bedsFree), count),
        h("div", { className: "row between" }, note(t.bedsAge(s.ageMin), s.ageMin < 180 ? "" : "warn"), keep));
    };

    // A new NGO's first steps, ticked off as they happen, and gone once all three are done.
    const started = o => {
      const steps = [[o.shelters.length > 0, t.startShelter, () => { sec = "shelters"; sel = null; paint(); openForm(); }],
        [o.members.length > 0, t.startLink, shareJoin],
        [o.members.some(m => m.status !== "pending"), t.startApprove, () => { sec = "people"; sel = null; paint(); }]];
      if (steps.every(([done]) => done)) return null;
      return h("div", { className: "card start" }, h("h2", { className: "strong" }, t.startTitle), h("ol", { className: "checklist" },
        steps.map(([done, label, f]) => h("li", { className: done ? "done" : "" }, icon(done ? "check" : "plus", 20),
          done ? h("span", {}, label) : h("button", { type: "button", className: "link small", onclick: f }, label)))));
    };

    // Tonight: what needs a person first, then everything else. Or one report, in full.
    const row = r => h("button", { type: "button", className: "report k-" + bucket(r), onclick: () => { sel = r.id; paint(); } },
      h("i", { "aria-hidden": "true" }), h("span", {}, h("b", {}, summary(r)), h("span", { className: "note" }, [t.card[r.status]?.(r) ?? "", placeOf(r), t.ago(ago(r.createdAt))].filter(Boolean).join(", "))));
    const queue = (o, list) => {
      if (!o.hasArea) return [note(t.noArea, "warn")];
      if (!list.length) return [note(t.quiet(o.hours))];
      const urgent = list.filter(r => bucket(r) === "need" || bucket(r) === "emergency"), rest = list.filter(r => !urgent.includes(r));
      return urgent.length ? [h("h2", { className: "strong" }, t.needsPerson), urgent.map(row), rest.length && h("h2", { className: "strong" }, t.everything), rest.map(row)] : list.map(row);
    };
    const detail = (o, r) => {
      const near = o.members.filter(m => m.status !== "pending")
        .map(m => ({ m, d: m.lat === undefined ? Infinity : core.metresBetween(r, m) })).sort((a, b) => a.d - b.d).slice(0, 5);
      const story = timeline();
      story.put(r);
      const over = r.status === "RESOLVED", said = facts(r, false);
      return [h("div", { className: "detail" }, h("button", { type: "button", className: "link small back", onclick: () => { sel = null; paint(); } }, "← " + t.allReports),
        h("div", { className: "row between" }, h("p", { className: "state k-" + bucket(r) }, h("i", { "aria-hidden": "true" }), t.card[r.status]?.(r) ?? ""), !over && tag(r.urgency)),
        body(summary(r)), said.children.length && said,
        note([placeOf(r), t.ago(ago(r.createdAt)), t.sentBy(r.reports)].filter(Boolean).join(", ")), r.otherGroup && note(t.otherGroup),
        r.status === "UNFILLED" && main(t.askAgain, () => core.askAgain(r.id)),
        r.radiusM ? note(t.roughly) : go(t.openInMaps, directions(r), "route"),
        // Nobody to phone once it is over.
        !over && h("h2", { className: "strong" }, t.nearestOurs),
        !over && (near.length ? h("ul", { className: "people" }, near.map(({ m, d }) => h("li", {}, h("div", {}, h("p", { className: "strong" }, m.name),
          note(m.job ? t.onJob : m.asked ? t.beingAsked : m.onDuty ? t.onDutyAway(d) : t.offDutyCall)),
        h("a", { className: "patch quiet small", href: "tel:" + m.phone, "aria-label": m.name }, icon("call", 18), h("span", {}, m.phone))))) : note(t.noneOfOurs)),
        story)];
    };

    function paint() {
      const o = S.org;
      if (!o) return;
      if (dash.dataset.sec !== sec) dash.closest(".top")?.scrollTo(0, 0);
      dash.dataset.sec = sec;
      text(name, o.name);
      for (const [k, b] of Object.entries(secs)) b.setAttribute("aria-current", k === sec ? "page" : "false");
      const ours = o.members.filter(m => m.status !== "pending"), asking = o.members.length - ours.length, total = o.shelters.reduce((a, s) => a + s.beds, 0);
      text(secs.tonight.count, String(o.reports.length));
      text(secs.people.count, asking ? t.nWaiting(asking) : t.nOnDuty(ours.filter(m => m.onDuty).length));
      secs.people.count.classList.toggle("warn", asking > 0);
      text(secs.shelters.count, t.nBeds(total));
      windows.forEach(b => b.setAttribute("aria-pressed", String(b.hours === o.hours)));
      const counts = {};
      o.reports.forEach(r => { counts[bucket(r)] = (counts[bucket(r)] ?? 0) + 1; });
      kinds.forEach(b => { text(b.n, String(counts[b.kind] ?? 0)); b.setAttribute("aria-pressed", String(!off.has(b.kind))); hide(b, !counts[b.kind]); });
      const shown = o.reports.filter(r => !off.has(bucket(r))), picked = o.reports.find(r => r.id === sel);
      if (!picked) sel = null;
      map.put(o, shown, sel);
      const quiet = !picked && !shown.length;
      dash.classList.toggle("quiet", quiet);
      map.tip(quiet && o.hasArea ? t.quiet(o.hours) : "");
      const f = JSON.stringify(picked ? [sel, picked] : [shown, o.hasArea, Math.floor(Date.now() / 60000)]);
      if (f !== feedSeen) {
        const keep = feed.scrollTop;
        feedSeen = f;
        feed.replaceChildren(...[picked ? detail(o, picked) : queue(o, shown)].flat(2).filter(Boolean));
        feed.scrollTop = keep;
      }
      const st = JSON.stringify([o.shelters.length, o.members.map(m => m.status)]);
      if (st !== startSeen) {
        startSeen = st;
        startBox.replaceChildren(...[started(o)].filter(Boolean));
      }
      const p = JSON.stringify([o.members, o.joinCode]);
      if (p !== peopleSeen) {
        peopleSeen = p;
        text(code, o.joinCode.replace(/^(.{4})/, "$1 "));
        text(url, core.joinLink());
        waiting.replaceChildren(...o.members.filter(m => m.status === "pending").map(person));
        joined.replaceChildren(...ours.map(person));
        hide(asked, !waiting.children.length);
        hide(none, joined.children.length > 0);
      }
      const sh = JSON.stringify(o.shelters);
      if (sh !== sheltersSeen) {
        if (sheltersSeen && JSON.parse(sheltersSeen).length < o.shelters.length) {  // just added one
          form.hidden = true; open.hidden = false; shelterName.value = shelterPhone.value = ""; beds = 0;
        }
        sheltersSeen = sh;
        places.replaceChildren(...o.shelters.map(shelter));
        hide(noPlaces, o.shelters.length > 0);
      }
    }
    return {
      top: [dash], bottom: [],
      update() {
        addNow.disabled = S.busy || !shelterName.value.trim() || !place.at;
        step.update(false, 500);
        const s = Math.round((Date.now() - S.orgAt) / 1000);
        text(live, t.updatedAgo(s));
        hide(live, !S.org || s < 20);
        const now = JSON.stringify([S.org && { ...S.org, now: 0 }, S.lang]);
        if (now !== seen || Date.now() - painted > 60000) { seen = now; painted = Date.now(); paint(); }
      },
    };
  },

  duty() {
    const on = S.duty.onDuty, step = blankets(() => S.duty.blankets, core.setBlankets), none = note(t.noBlankets, "warn");
    const press = on ? quiet(t.endDuty, () => core.setDuty(false)) : main(t.goOnDuty, () => core.setDuty(true));
    return {
      top: [rising(on ? t.onDuty : t.offDuty), on && body(t.onDutyBody, "soft"), S.memberOrg && note(t.dutySeen(S.memberOrg)), rule(),
        h("div", { className: "row between" }, h("p", { className: "strong" }, t.blanketsYouHave), step)],
      bottom: [none, press],
      update() {
        step.update(on);
        hide(none, on || S.duty.blankets > 0);
        press.disabled = S.busy || (!on && S.duty.blankets === 0);
      },
    };
  },

  offer() {
    const o = S.duty.offer, left = rolling("mid"), ball = yarnBall(80, true), far = t.away(o.distanceM), eta = rolling("huge pink");
    ball.spin = .9;
    if (!mapped) stage.ball = ball.canvas;
    const yes = main(t.accept, core.accept), no = link(t.decline, core.decline);
    yes.classList.add("tall", "timed");
    // A line around the button runs out with the time left to answer.
    yes.insertAdjacentHTML("beforeend", `<svg class="runout" aria-hidden="true"><rect pathLength="1000"/></svg>`);
    const runout = yes.querySelector("rect");
    if (o.etaMin) eta.put(o.etaMin);
    return {
      top: [h("div", { className: "row between" }, h("div", { role: "alert" }, tag(o.urgency), rising(t.offerTitle)),
        h("div", { className: "clock" }, ball.canvas, h("p", {}, left, h("span", { className: "note" }, t.seconds)))),
      h("p", { className: "strong" }, S.lang === "hi" ? o.summaryHi : o.summaryEn),
      facts(o, !o.bring), placeOf(o) && note(placeOf(o)),
      o.etaMin ? h("div", { className: "amount" }, eta, h("span", { className: "mid pink" }, t.minutes), h("span", { className: "mid soft" }, far)) : h("p", { className: "big pink" }, far)],
      bottom: [yes, no],
      // Swiped left, it is ignored, like "Can't go": the request slides away and they are not asked again.
      mounted: page => swipeAway(page, core.decline),
      update() {
        const n = Math.max(0, Math.floor((S.duty.offer.expiresAt - Date.now()) / 1000));
        const share = Math.max(0, Math.min(1, (S.duty.offer.expiresAt - Date.now()) / 1000 / (S.duty.offer.offerSeconds ?? 60)));
        runout.style.strokeDasharray = `${share * 1000} 1000`;
        yes.classList.toggle("late", n <= 10);
        left.put(n);
        left.classList.toggle("warn", n <= 10);
        yes.disabled = S.busy || n === 0;
        no.disabled = S.busy;
      },
    };
  },

  job() {
    const j = S.duty.job, here = j.status === "ARRIVED", sh = j.shelter, talk = chatButton(true);
    // Blankets handed out: as many as were needed, or as they found people, within what they carry.
    if (given.id !== j.id) given = { id: j.id, n: Math.max(1, Math.min(j.bring || j.people || 1, S.duty.blankets || 1)) };
    const giving = blankets(() => given.n, v => { given.n = Math.max(1, v); giving.update(false); });
    const more = here && !j.bring ? moreBlanketsBox() : null;
    const listen = j.audioUrl && tool("play", t.playRecording, () => core.play(j.audioUrl));
    // Only the volunteer on the job sees the number, and only until it is over.
    const calls = (j.callbackPhones ?? []).flatMap(n => [tool("call", t.doCall, "tel:" + dialPhone(n), shownPhone(n)),
      tool("whatsapp", t.whatsapp, "https://wa.me/" + whatsappPhone(n), shownPhone(n))]);
    const shelter = sh && (S.lang === "hi" ? sh.nameHi : sh.name), far = sh && t.away(sh.distanceM);
    const press = [];
    const add = b => { press.push(b); return b; };
    const ends = here && [
      h("div", { className: "row between" }, h("p", { className: "strong" }, t.blanketsGiven), giving),
      add(main(t.outBlanket, () => core.resolve("BLANKET", undefined, given.n))), sh && add(quiet(t.outShelter, () => { beds = true; draw(); })),
      add(quiet(t.outRefused, () => core.resolve("REFUSED"))), add(quiet(t.outNotFound, () => core.resolve("NOT_FOUND"))), rule()];
    return {
      top: [h("div", {}, !here && tag(j.urgency), rising(here ? t.howDidItGo : j.bring ? t.bringTitle(j.bring) : t.jobTitle)), ends, more,
        h("p", { className: "strong" }, summary(j)),
        tools(tool("route", t.doMaps, directions(j)), talk, calls, listen), facts(j, !j.bring),
        [placeOf(j), j.reports > 1 && t.alsoReported(j.reports)].some(Boolean) && note([placeOf(j), j.reports > 1 && t.alsoReported(j.reports)].filter(Boolean).join(", ")),
        j.maybeDuplicate && note(t.maybeDuplicate, "warn"),
        // On the way, only that there is a bed; its buttons once they are with the person.
        !j.bring && (!sh ? here && note(t.noShelter) : !here ? h("p", { className: "note bed" }, icon("bed", 20), h("span", {}, t.bedAt(shelter, far)))
          : [rule(), h("div", {}, h("p", { className: "strong" }, shelter), note(`${t.shelterHeld}, ${far}`), note(t.bedsAge(sh.ageMin), sh.ageMin < 180 ? "" : "warn")),
            tools(tool("route", t.doMaps, directions(sh)), sh.phone && tool("call", t.doCall, "tel:" + sh.phone, sh.phone), add(tool("close", t.shelterFull, core.shelterFull)))])].flat(),
      bottom: here ? [emergencyBar()] : [add(main(t.arrived, core.arrived)), add(link(t.cantMakeIt, core.release)), emergencyBar()],
      update() {
        press.forEach(b => { b.disabled = S.busy; });
        giving.update(false);
        more?.put(S.duty.job);
        talk.put(S.duty.job?.chat);
        if (listen) { text(listen.label, S.playing ? t.stopRecording : t.playRecording); listen.face.replaceChildren(icon(S.playing ? "stop" : "play", 24)); }
      },
    };
  },

  beds() {
    let n = 5;
    const step = blankets(() => n, v => { n = v; step.update(false, 500); });
    const end = count => { beds = false; core.resolve("SHELTER", count, given.n); };
    return { top: [rising(t.bedsLeft), step], bottom: [main(t.done, () => end(n)), link(t.skip, () => end())], update: () => step.update(false, 500) };
  },
};

let given = { id: null, n: 1 };

/**
 * Short of blankets, having found more people: ask volunteers nearby to bring some. Then who is bringing
 * them, as the person who reported sees their volunteer.
 */
function moreBlanketsBox() {
  let open = false, count = 2;
  const step = blankets(() => count, v => { count = Math.max(1, Math.min(20, v)); step.update(false, 20); });
  const el = h("div", { className: "stack tight more-blankets" });
  el.put = j => {
    const m = j?.moreBlankets, live = m && m.status !== "RESOLVED" && m.status !== "UNFILLED";
    const key = [open, m?.status, m?.volunteerName, m?.etaMin].join();
    if (key === el.key) return step.update(false, 20);
    el.key = key;
    const ask = [h("p", { className: "strong" }, t.moreHowMany), step, main(t.moreSend, () => { open = false; core.moreBlankets(count); }),
      link(t.cancel, () => { open = false; el.put(S.duty.job); })];
    el.replaceChildren(...[
      m && h("p", { className: "strong", role: "status" }, ({
        CLAIMED: () => t.moreComing(m.volunteerName, m.count), ARRIVED: () => t.moreHere(m.volunteerName),
        RESOLVED: () => t.moreDone(m.volunteerName, m.given || m.count), UNFILLED: () => t.moreNobody,
      })[m.status]?.() ?? t.moreFinding(m.count)),
      m?.status === "CLAIMED" && m.etaMin && note(t.mapComing(m.etaMin)),
      !live && (open ? ask : [quiet(t.moreAsk, () => { open = true; el.put(S.duty.job); }, "plus")]),
    ].flat().filter(Boolean));
    step.update(false, 20);
  };
  el.put(S.duty.job);
  return el;
}

/** Fades and settles into place, each a beat after the last. */
function appear(el, turn) {
  el.classList.add("appear");
  el.style.animationDelay = 180 + turn * 90 + "ms";
  return el;
}

const tag = u => (u === "critical" || u === "high") && h("span", { className: "tag " + u }, t.urgency[u]);
// Where they are, unless the sentence about them says so already.
const placeOf = x => x.place && !summary(x).includes(x.place) ? x.place : "";
// What the reporter said, as chips. ask: also show what they didn't say, so the volunteer checks.
const facts = (x, ask = true) => {
  const tags = (x.tags ?? []).filter(c => t.tag[c]), chips = [];
  if (x.peopleSaid !== false) chips.push([t.people(x.people), ""]);
  else if (ask) chips.push([t.unsaid.people, "unsaid"]);
  if (ask && x.urgency !== "critical" && !tags.some(c => c === "awake" || c === "asleep")) chips.push([t.unsaid.awake, "unsaid"]);
  tags.forEach(c => chips.push([t.tag[c], c === "awake" || c === "asleep" ? "" : "care"]));
  return h("ul", { className: "said", "aria-label": t.youSaid }, chips.map(([s, c]) => h("li", { className: c }, s)));
};
const minutesLeft = r => Math.max(0, Math.ceil((r.etaMin ?? 0) - (Date.now() / 1000 - (r.claimedAt ?? 0)) / 60));
const headline = r => ({
  RECEIVED: () => [t.stReceived, t.stReceivedBody], DISPATCHING: () => [t.stLooking, t.stLookingBody],
  OFFERED: () => [t.stOffered, t.stOfferedBody], CLAIMED: () => [t.stClaimed(r.volunteerName), t.stClaimedSoon],
  ARRIVED: () => [t.stArrived, t.stArrivedBody(r.volunteerName)], UNFILLED: () => [t.stUnfilled, t.stUnfilledBody],
  RESOLVED: () => [t.stResolved, [t.outcome[r.outcome] ?? t.outcome.NOT_FOUND, r.blanketsGiven > 1 && t.givenHere(r.blanketsGiven)].filter(Boolean).join(" ")],
})[r.status]?.() ?? [t.stReceived, t.stReceivedBody];

const calm = () => matchMedia("(prefers-reduced-motion: reduce)").matches;
const buzz = ms => { try { navigator.vibrate?.(ms); } catch { /* not allowed before a tap */ } };

/**
 * What Raat made of the report, read out on screen as it happens: the words it heard, typed out, then
 * each thing it found stamped on, then how urgent it is, and who did the reading.
 */
function understoodCard() {
  const stamp = h("span", { className: "stamp" }), words = h("p", { className: "heard" }), chips = h("div"), credit = note("");
  const reading = h("p", { className: "reading soft" }, t.reading);
  const el = h("section", { className: "understood", "aria-live": "polite" }, h("div", { className: "understood-head" }, h("span", {}, t.understood), stamp),
    reading, words, chips, credit);
  let id = null, heardLive = false, saidLive = false, shown = null, typed = false, knew = null, timer = 0;
  el.put = r => {
    if (r.id !== id) { id = r.id; heardLive = !r.heard; saidLive = !r.tags; shown = null; typed = !heardLive; knew = null; }
    const heard = r.heard ? `\u201C${r.heard}\u201D` : "";
    if (heard !== shown) {
      shown = heard;
      clearInterval(timer);
      if (heardLive && heard && !calm()) {
        let i = 0;
        words.replaceChildren(h("span", {}, ""), h("span", { className: "rest" }, heard));
        timer = setInterval(() => {
          i = Math.min(heard.length, i + 1);
          words.firstChild.textContent = heard.slice(0, i);
          words.lastChild.textContent = heard.slice(i);
          if (i >= heard.length) { clearInterval(timer); typed = true; el.put(S.report); }
        }, 26);
      } else { words.textContent = heard; typed = true; }
    }
    hide(words, !heard);
    const ready = r.tags && (typed || !heard);
    hide(reading, !!heard && ready);
    const now = JSON.stringify([r.people, r.peopleSaid, r.tags, r.urgency, ready]);
    if (now !== knew) {
      knew = now;
      const live = saidLive && !calm();
      const list = ready ? facts(r, false) : null;
      if (list && live) [...list.children].forEach((li, i) => { li.classList.add("live"); li.style.animationDelay = i * 230 + "ms"; setTimeout(() => buzz(8), i * 230); });
      chips.replaceChildren(list ?? "");
      const ink = r.urgency === "critical" ? "haldi" : r.urgency === "high" ? "pink" : "";
      stamp.className = "stamp " + ink + (live ? " live" : "");
      stamp.style.animationDelay = ((list?.children.length ?? 0) + 1) * 230 + "ms";
      text(stamp, ready && r.urgency ? (t.urgency[r.urgency] ?? "").toUpperCase() : "");
      if (ready && live) setTimeout(() => buzz(40), ((list?.children.length ?? 0) + 1) * 230);
      text(credit, ready ? [r.spoken && t.heardBy, r.triagedBy === "agent" ? t.byAgent : r.triagedBy === "rules" ? t.byRules : ""].filter(Boolean).join("  ·  ") : "");
    }
  };
  return el;
}

/** Which chat this is, so what has been read is remembered for that one only. */
const threadKey = () => S.tab === "volunteer" ? "job." + S.duty.job?.id : "report." + S.report?.id;
const seenUpTo = () => core.recall("read." + threadKey()) ?? "";

/** The way into the chat, with how many messages are new. Shown once someone has said they will go. */
function chatButton(small = false) {
  const count = h("span", { className: "unread" }), label = h("span", {}), open = () => core.openChat(true);
  const el = small ? tool("chat", t.doMessage, open, t.chatReporter) : h("button", { type: "button", className: "patch quiet", onclick: open }, icon("chat"), label, count);
  el.classList.add("chat-open");
  if (small) el.append(count);
  el.put = c => {
    hide(el, !c || (!c.open && !c.messages.length));
    if (!c) return;
    text(label, t.chatWith(c.volunteer || "?"));
    const read = seenUpTo(), fresh = c.messages.filter(m => !m.mine && m.id > read).length;
    text(count, fresh ? String(fresh) : "");
    hide(count, !fresh);
  };
  return el;
}

/** Drags [el] sideways with a finger; let go far enough to the left and [gone] is called as it slides off. */
function swipeAway(el, gone) {
  let from = null, dx = 0;
  el.style.touchAction = "pan-y";
  el.addEventListener("pointerdown", e => {
    if (e.target.closest("button")) return;
    from = { x: e.clientX, y: e.clientY, id: e.pointerId };
    dx = 0;
  });
  el.addEventListener("pointermove", e => {
    if (!from || e.pointerId !== from.id) return;
    dx = Math.min(0, e.clientX - from.x);
    if (Math.abs(e.clientY - from.y) > 40 && dx > -24) return void (from = null);
    el.style.transition = "none";
    el.style.transform = `translateX(${dx}px)`;
    el.style.opacity = String(1 + dx / innerWidth);
  });
  const end = () => {
    if (!from) return;
    from = null;
    el.style.transition = "transform .25s, opacity .25s";
    if (dx < -Math.min(140, innerWidth * .3)) {
      el.style.transform = "translateX(-110%)";
      el.style.opacity = "0";
      setTimeout(gone, 180);
    } else {
      el.style.transform = "";
      el.style.opacity = "";
    }
  };
  el.addEventListener("pointerup", end);
  el.addEventListener("pointercancel", end);
}

/** A photo made small enough to send on a weak signal, as a plain JPEG: drawing it again leaves out everything else. */
async function shrink(file) {
  const img = await createImageBitmap(file, { imageOrientation: "from-image" });
  const k = Math.min(1, 1280 / Math.max(img.width, img.height));
  const c = Object.assign(document.createElement("canvas"), { width: Math.round(img.width * k), height: Math.round(img.height * k) });
  c.getContext("2d").drawImage(img, 0, 0, c.width, c.height);
  const blob = await new Promise(done => c.toBlob(done, "image/jpeg", .78));
  const bytes = new Uint8Array(await blob.arrayBuffer());
  let bin = "";
  for (let i = 0; i < bytes.length; i += 0x8000) bin += String.fromCharCode(...bytes.subarray(i, i + 0x8000));
  return btoa(bin);
}

/** What has happened so far, strung on one length of yarn. The newest knot is still being tied. */
function timeline() {
  const el = h("ol", { className: "timeline" });
  const strand = `<svg viewBox="0 0 12 100" preserveAspectRatio="none" aria-hidden="true"><path vector-effect="non-scaling-stroke" d="M6 0${
    Array.from({ length: 24 }, (_, i) => `L${(6 + 3.5 * Math.sin((i + 1) / 24 * 2 * Math.PI)).toFixed(2)} ${((i + 1) / .24).toFixed(1)}`).join("")}"/></svg>`;
  const clock = new Intl.DateTimeFormat("en-IN", { hour: "numeric", minute: "2-digit", hour12: true });
  el.put = r => {
    const said = e => t.step[e.code](e.name, e.n);
    const steps = r.timeline.filter(e => t.step[e.code]).filter((e, i, all) => !i || said(e) !== said(all[i - 1])), first = el.children.length === 0;
    // A report that joins an earlier one takes over its history, so steps already shown can change.
    const same = [...el.children].findIndex((row, i) => row.dataset.at !== `${steps[i]?.t}${steps[i]?.code}`);
    if (same >= 0) [...el.children].slice(same).forEach(row => row.remove());
    steps.slice(el.children.length).forEach((e, i) => {
      const row = h("li", {}, h("span", {}, said(e)), h("time", {}, clock.format(e.t * 1000).replace(/\s?[ap]m/i, "")));
      row.dataset.at = `${e.t}${e.code}`;
      row.insertAdjacentHTML("afterbegin", strand);
      row.style.setProperty("--wait", (first ? 250 : 0) + i * 130 + "ms");
      el.append(row);
    });
    el.classList.toggle("live", !core.finished(r));
  };
  return el;
}

// -------------------------------------------------------- introduction ---

const STEPS = ["details", "travel", "permissions", "how"];
let setupAt = null, setupJoined = false, putOff = false, sheet = null, firstAt = 0, permAt = 0, permsAsking = null;
// What was typed on the details page.
const joinDraft = { name: "", code: "", phone: "", count: 1, inNgo: null };

/** The steps of the introduction. On joining it opens at the first step that still needs an answer. */
function setupPages() {
  setupAt ??= 0;
  if (core.joined() && !setupJoined) {
    setupJoined = true;
    const n = core.needs();
    if (setupAt === 0) setupAt = n.includes("travel") ? 1 : n.includes("permissions") ? 2 : 3;
  }
  return STEPS;
}

/** Back, and where in the introduction they are: one stitch per step. */
function stepBar() {
  const back = h("button", { className: "round", type: "button", "aria-label": t.back, onclick: () => {
    // Back from the first step returns to the first-open choice, or to reporting for anyone past it.
    if (setupAt === 0) { firstAt = 2; return core.openTab("report"); }
    if (STEPS[setupAt] === "permissions" && permAt > 0) permAt--; else setupAt--;
    draw();
  } }, icon("back", 24));
  return h("div", { className: "stepbar" }, back, dots(setupAt));
}
const dots = at => h("div", { className: "dots", role: "img", "aria-label": t.obStep(at + 1, STEPS.length) },
  STEPS.map((_, i) => h("i", { className: i <= at ? "on" : "" })));

let emailDraft = "";
const EMAIL_WRONG = ["badEmail", "badCode", "oldCode", "tooManyCodes", "tooManyTries", "noCodesToday"];
/**
 * Where the code goes, then the code, with one button for both: press() does what its label says. On a page of its
 * own at sign-up, and in the pop-up for those who joined before Raat asked.
 */
function emailPart(big) {
  const enter = f => e => { if (e.key === "Enter") { e.preventDefault(); f(); } };
  const address = h("input", { type: "email", inputMode: "email", autocomplete: "email", autocapitalize: "off", spellcheck: false, maxLength: 254, value: emailDraft,
    oninput: () => { emailDraft = address.value; draw(); } });
  const code = h("input", { inputMode: "numeric", autocomplete: "one-time-code", maxLength: 7, className: "code digits",
    oninput: () => { draw(); if (digits(code.value) === 6) press(); } });
  const help = note(""), codeHelp = note(""), sentTo = body("", "soft");
  // A knitted envelope: it floats shut, and opens once the code is on its way.
  const SHUT = { loop: "ask" }, OPEN = { intro: "open", loop: "code" };
  const scene = lottie("mail", short() ? 110 : 180, S.codeTo ? OPEN : SHUT);
  const again = link("", () => { code.value = ""; core.sendCode(S.codeTo, true); });
  const title = words => big ? rising(words) : h("h2", { className: "mid" }, words);
  const ask = h("div", { className: "stack" }, title(t.emailTitle), field(t.yourEmail, address, help));
  const type = h("div", { className: "stack" }, title(t.codeTitle), sentTo, field(t.codeLabel, code, codeHelp),
    h("div", { className: "row wrap" }, again, link(t.otherEmail, () => { code.value = ""; core.otherEmail(); })));
  const ready = () => !S.busy && (S.codeTo ? digits(code.value) === 6 : /^\S+@\S+\.\S+$/.test(address.value.trim()));
  function press() {
    if (!ready()) return;
    if (S.codeTo) core.checkCode(code.value); else core.sendCode(address.value);
  }
  address.addEventListener("keydown", enter(press));
  code.addEventListener("keydown", enter(press));
  let sent = null;
  return { el: h("div", { className: big ? "stack" : "stack mail" }, scene, ask, type), press, update(b) {
    const waiting = !!S.codeTo, finished = !S.needsEmail, wrong = EMAIL_WRONG.includes(S.notice) ? t[S.notice] : "";
    hide(ask, waiting);
    hide(type, !waiting);
    text(sentTo, t.codeBody(S.codeTo));
    for (const el of [help, codeHelp]) { text(el, wrong); hide(el, !wrong); el.classList.toggle("warn", !!wrong); }
    const left = core.codeWait();
    text(again, left ? t.codeAgainIn(left) : t.codeAgain);
    again.disabled = S.busy || left > 0;
    if (b && !finished) { text(b.querySelector("span"), waiting ? t.codeCheck : t.codeSend); b.disabled = !ready(); }
    if (sent !== null && sent !== S.codeTo && !finished) {
      if (!sent !== !waiting) scene.play(waiting ? OPEN : SHUT);
      (waiting ? code : address).focus({ preventScroll: true });
    }
    sent = S.codeTo;
  } };
}

/** What is kept about them, and a way to have it deleted. */
const forgetLink = (before = () => {}) => sure(t.forget, () => { before(); core.forgetMe(); }, S.coordinator ? t.forgetSureNgo : t.forgetSure);

function choice(label, onclick, ico) {
  return h("button", { type: "button", className: "choice" + (ico ? " tall" : ""), "aria-pressed": "false", onclick: e => { navigator.vibrate?.(12); onclick(e); } },
    ico && icon(ico, 30), h("span", {}, label));
}

/** Saved as soon as it is picked: nothing is lost if they close the page on the next step. */
function travelPart(big) {
  const modes = ["foot", "cycle", "bike", "car"].map(m => Object.assign(choice(t.travelModes[m], () => S.busy || core.setTravel(m), { foot: "walk", cycle: "cycle", bike: "bike", car: "car" }[m]), { m }));
  const reach = note("");
  const el = h("div", { className: "stack" }, big ? rising(t.travelTitle) : h("h2", { className: "strong" }, t.travelTitle),
    h("div", { className: "choices" }, modes), reach);
  return { el, update() {
    modes.forEach(b => b.setAttribute("aria-pressed", String(S.travel === b.m)));
    text(reach, S.travel ? t.travelReach(S.travel) : "");
  } };
}

/** buttons: each row has its own Allow, as in the pop-up; the introduction's page has one button instead. */
function permsPart(onlyMissing, big, buttons = true) {
  const row = (key, ico, title, why, allow) => {
    const state = h("span", { className: "state" }), ask = h("button", { type: "button", className: "allow", onclick: allow }, t.permAllow);
    const el = h("div", { className: "perm" }, icon(ico, 26), h("div", { className: "what" }, h("b", {}, title), note(why), state), ask);
    return { el, key, update() {
      const now = S.perms[key];
      el.hidden = now === "none" || (onlyMissing && now === "on");
      hide(ask, !buttons || now !== "ask");
      text(state, now === "on" ? "✓ " + t.permOn : now === "off" ? t.permOff : "");
      state.classList.toggle("warn", now === "off");
    } };
  };
  const rows = [row("location", "pin", t.permLocation, t.permLocationWhy, core.allowLocation), row("notify", "bell", t.permNotify, t.permNotifyWhy, core.allowNotify)];
  const el = h("div", { className: "stack" }, big && rising(t.permsTitle), rows.map(r => r.el));
  return { el, update() { rows.forEach(r => r.update()); } };
}

function howPart(big) {
  const last = t.howSteps.length - 1;
  return h("div", { className: "stack" }, big ? rising(t.howTitle) : h("h2", { className: "strong" }, t.howTitle),
    h("ol", { className: "how" + (big ? "" : " small") }, t.howSteps.map((line, i) =>
      h("li", { className: i === last ? "danger" : "" }, h("span", { className: "num", "aria-hidden": "true" }, i === last ? icon("call", 16) : String(i + 1)), h("span", {}, line)))));
}

/** For volunteers who joined on an older version: only what this version needs and they lack. Never over a request or a job. */
function newSteps() {
  const asking = core.needs(), email = asking.includes("email") && emailPart(false), travel = asking.includes("travel") && travelPart(false), perms = asking.includes("permissions") && permsPart(true, false);
  // Only an email is missing: once it is confirmed there is nothing left to press.
  const only = asking.length === 1 && email;
  const done = main(t.upDone, () => email && S.needsEmail ? email.press() : core.finishSetup()), later = link(t.upLater, () => {
    putOff = true;
    core.dropEmail();
    // An NGO's dashboard stays shut until then.
    if (S.tab === "ngo") return S.org ? null : core.inApp ? core.leaveApp() : core.openTab("report");
    if (!only) core.finishSetup();
  });
  // The email has the sheet to itself; whatever else is asked comes after it.
  const rest = h("div", { className: "stack" }, travel && travel.el, perms && [travel && rule(), perms.el], asking.includes("how") && [rule(), howPart(false)]);
  const el = h("dialog", { className: "sheet", "aria-label": email ? t.emailTitle : t.travelTitle },
    h("div", { className: "scroll", tabIndex: -1, autofocus: true }, email && email.el, rest), h("div", { className: "acts" }, done, later));
  el.addEventListener("cancel", e => { e.preventDefault(); later.click(); });
  document.body.append(el);
  el.showModal();
  return { el, update() {
    travel && travel.update();
    perms && perms.update();
    const mail = !!email && S.needsEmail;
    hide(rest, mail);
    if (email) hide(email.el, !mail);
    if (mail) return email.update(done);
    text(done.querySelector("span"), t.upDone);
    done.disabled = S.busy || (asking.includes("travel") && !S.travel);
  } };
}

// -------------------------------------------------------- which screen ---

let beds = false, open = null;
const isEmergency = r => r.emergency && (r.status === "EMERGENCY" || (r.merged && !core.finished(r)));

const mode = () => core.modes().includes(S.tab) ? S.tab : "report";

function where() {
  // Recording and an incoming request take the whole screen: nothing else matters then.
  if (S.duty.offer) return "offer";
  if (S.draft?.kind === "recording") return "listen";
  if (S.draft?.kind === "sending") return "send";
  if (["ngo", "link"].includes(S.emailAsk) || (S.emailAsk === "join" && S.tab === "volunteer")) return "email";
  if (S.registering) return "register";
  if (S.chatOpen && core.thread()) return "chat";
  // The first time Raat opens here: report, or volunteer.
  if (!S.welcomed && !core.joined() && !S.report && !S.draft && !S.coordinator && S.tab !== "volunteer") return "first";
  // The introduction, until they have joined and been through what it still has to ask.
  if (S.tab === "volunteer" && (!core.joined() || S.setup)) return "setup";
  if (S.tab === "volunteer") return !S.member ? "pending" : S.duty.job ? (beds ? "beds" : "job") : "duty";
  if (S.tab === "ngo" && S.coordinator) return "ngo";
  if (S.draft) return "failed";
  return S.report ? (isEmergency(S.report) ? "emergency" : "track") : "ask";
}

/** How much of the reporter's blanket is knitted. Creeps on while waiting; whole when help is there. */
function progress(r, clock) {
  const asked = r.timeline.filter(e => e.code === "OFFERED").length;
  if (r.status === "ARRIVED" || r.status === "RESOLVED") return 1;
  if (r.status === "UNFILLED") return .5;
  if (r.status === "CLAIMED") return .72;
  const base = { RECEIVED: .29, DISPATCHING: .36, OFFERED: Math.min(.58, .44 + .06 * Math.max(0, asked - 1)) }[r.status] ?? .29;
  const waited = Math.max(0, clock / 1000 - (r.timeline.at(-1)?.t ?? clock / 1000));
  return base + .08 * (1 - Math.exp(-waited / 30));
}

let woven = { of: null, as: House };
const voice = () => (woven.of === S.weave ? woven : woven = { of: S.weave, as: fromVoice(S.weave) }).as;

function scene(here) {
  switch (here) {
    case "listen": {
      const { began, level } = S.draft, n = S.weave.length;
      return { pattern: voice(), rows: at => HEM + Math.min((at - began) / 1000 * WEAVE_ROWS / MAX_SECONDS, n), wind: .5, voice: level, space: 1 };
    }
    case "send": case "emergency": return { pattern: voice(), visible: 0 };
    case "failed": return { pattern: voice(), visible: .62, space: .68 };
    case "track": {
      const r = S.report, over = r.status === "ARRIVED" || r.status === "RESOLVED";
      return {
        pattern: S.weave.length ? voice() : fromId(r.id), rows: at => progress(r, at) * (ROWS + 1), space: over ? 1 : .74,
        knitting: !core.finished(r) && r.status !== "CLAIMED" && !over, wind: over ? .7 : 1,
      };
    }
    case "offer": {
      const o = S.duty.offer;
      return { pattern: fromId(o.id), rows: at => Math.max(0, o.expiresAt - at) / 1000 / (o.offerSeconds ?? 60) * .74 * ROWS, space: .76 };
    }
    case "job": case "beds": return { pattern: fromId(S.duty.job.id), visible: .36 };
    case "first": case "setup": case "pending": case "register": case "email": return { pattern: House, visible: .36 };
    case "chat": return { pattern: House, visible: 0 };
    case "ngo": return { pattern: House, visible: 0 };
    case "duty": return { pattern: House, dye: S.duty.onDuty ? 1 : 0, wind: S.duty.onDuty ? 1 : .35 };
    default: return { pattern: House, visible: S.typing ? .34 : 1 };
  }
}

// ------------------------------------------------------------ the map ---

// Mapbox draws it, tilted at night with buildings in 3D; a volunteer's streets come from Amazon Location.
// With no token, or if it cannot load, the blanket stays where the map would be.
let mapView = null, mapFailed = false, mapped = false;
const LANDED = .7;  // how much of the blanket comes down over the map when help is there
const MAPPED = ["ask", "track", "duty", "offer", "job"];
const point = p => ({ lat: +p.lat, lng: +p.lng });

/** What the map shows on this screen, or null for the blanket. */
function mapState(here) {
  const me = S.place && { ...point(S.place), label: t.mapYou };
  if (here === "ask") {
    if (!S.place) return null;
    return { spot: { ...point(S.place), label: t.mapHere }, area: S.place.accuracy > 30 ? { ...point(S.place), radiusM: S.place.accuracy } : null };
  }
  if (here === "track") {
    const r = S.report, asking = ["RECEIVED", "DISPATCHING", "OFFERED"].includes(r.status), n = r.status === "CLAIMED" ? minutesLeft(r) : 0;
    const there = ["ARRIVED", "RESOLVED"].includes(r.status);
    const label = asking ? t.mapAsking : n >= 1 ? t.mapComing(n) : there ? t.mapThere : t.mapHere;
    return { spot: { ...point(r), label, asking }, warm: there ? point(r) : null };
  }
  if (here === "duty") return S.duty.onDuty && me ? { me, reach: { ...point(S.place), km: S.duty.reachKm ?? 8 } } : null;
  if (here === "offer") {
    const a = S.duty.offer.area;
    return a ? { me, area: { ...a, label: t.mapArea }, showLine: !!me } : null;
  }
  if (here === "job") {
    const j = S.duty.job, sh = j.shelter, there = j.status === "ARRIVED";
    // The volunteer is the ball the route unrolls from.
    return { me: me && { ...me, ball: true }, spot: { ...point(j), label: t.mapPerson },
      shelter: sh && { ...point(sh), label: S.lang === "hi" ? sh.nameHi : sh.name }, route: j.route, showLine: !!me,
      warm: there ? point(j) : null };
  }
  return null;
}

function draw() {
  t = words[S.lang];
  if (S.duty.job?.status !== "ARRIVED") beds = false;
  const here = where(), j = S.duty.job, o = S.duty.offer;
  const mapAt = !mapFailed && hasMap() && MAPPED.includes(here) ? mapState(here) : null;
  mapped = !!mapAt;
  if (here !== "setup" && !S.setup) { setupAt = null; setupJoined = false; permAt = 0; permsAsking = null; }
  if (here === "setup" && setupAt >= setupPages().length) {
    setupAt = null; setupJoined = false; permAt = 0; permsAsking = null;
    return core.finishSetup();
  }
  if (here === "setup" && STEPS[setupAt] !== "permissions") { permAt = 0; permsAsking = null; }
  const key = [here, S.lang, S.coordinator, here === "setup" && [setupAt, permAt, S.joinCode, S.joinOrg], here === "first" && firstAt, here === "pending" && S.pending, here === "duty" && [S.duty.onDuty, S.memberOrg], here === "offer" && o.id, here === "failed" && S.draft.why, short(), stage.wide, mapped,
    here === "job" && [j.id, j.status, j.shelter?.name, j.reports, j.callbackPhones?.join()], here === "emergency" && S.report.id].join("|");
  // When help has reached the person, the blanket comes down over the city, above the spot.
  const landed = mapped && (here === "track" && ["ARRIVED", "RESOLVED"].includes(S.report.status) || here === "job" && j?.status === "ARRIVED");
  const look = mapped ? { ...scene(here), visible: landed && !stage.wide ? LANDED : 0, space: 0 } : scene(here);
  stage.show(look);
  // On the way, the buttons matter more than the sky over the city.
  const onWay = here === "job" && j?.status !== "ARRIVED";
  const mapHeight = Math.round(innerHeight * (S.typing ? .26 : onWay ? .34 : short() ? .4 : .46));
  document.documentElement.style.setProperty("--clear", (mapped && !stage.wide ? mapHeight - 22
    : Math.max(64, stage.wide ? 64 : stage.height * (look.space ?? look.visible ?? 1) + 4)) + "px");
  const box = $("map");
  box.style.height = stage.wide ? "" : mapHeight + "px";
  hide(box, !mapped);
  if (mapped) {
    mapView ??= createMap(box, () => { mapFailed = true; draw(); });
    mapView?.show({ ...mapAt, light: isLight(), top: landed && !stage.wide ? Math.round(stage.height * LANDED + 10) : 56, bottom: stage.wide ? 16 : 22 });
  }
  if (open?.key !== key) {
    stage.ball = null;
    playing.forEach(a => a.destroy());
    playing = [];
    const s = screens[here](), top = h("div", { className: "top" }, s.top.flat()), bottom = h("div", { className: "bottom" }, s.bottom.flat());
    const page = h("section", { className: "page" + (s.middle ? " middle" : "") }, ...(s.head ?? []), top, bottom);
    const fade = () => top.style.setProperty("--fade", Math.min(44, Math.max(0, top.scrollHeight - top.clientHeight - top.scrollTop)) + "px");
    top.addEventListener("scroll", fade, { passive: true });
    $("screen").replaceChildren(page);
    s.mounted?.(page);
    open = { key, update: s.update, fade };
    stage.stir();
    document.documentElement.lang = S.lang;
    document.title = t.name;
    document.body.className = here;
    document.body.classList.toggle("in-app", core.inApp);
    document.body.classList.toggle("mapped", mapped);
    document.body.classList.toggle("sheet", mapped && !stage.wide);
    text($("name"), t.name);
    text($("language"), t.other);
    $("language").lang = S.lang === "hi" ? "en" : "hi";
    $("me").replaceChildren(initial() ?? icon("person", 24));
    $("me").setAttribute("aria-label", t.profile);
  }
  open.update?.();
  open.fade();
  document.body.classList.toggle("landed", landed && !stage.wide);
  const step = [S.report?.status, j?.status].join();
  if (step !== draw.step) stage.stir();
  draw.step = step;
  // Who you are, and the way to the other side. Hidden while one thing needs all the attention.
  hide($("me"), ["offer", "listen", "send", "emergency", "first", "register", "email", "chat"].includes(here));
  core.attend(t);
  // Put off with "Later": asked again next visit if something needed is still missing.
  // Going on duty without an email, or opening the dashboard, brings it back at once.
  const due = (!putOff || S.emailAsk === "duty" || (here === "ngo" && !S.org)) && ["duty", "pending", "ngo"].includes(here) && core.popUpDue();
  if (due && !sheet) { putOff = false; sheet = newSteps(); }
  if (!due && sheet) { sheet.el.close(); sheet.el.remove(); sheet = null; }
  sheet?.update();
  // Said beside the field it is about, where there is one.
  const notice = S.notice && !["badInvite", "badPhone"].includes(S.notice) && !(EMAIL_WRONG.includes(S.notice) && (sheet || here === "email")) ? t[S.notice] : "";
  text($("notice"), notice);
  hide($("notice"), !notice);
}

$("language").onclick = () => core.setLang(S.lang === "hi" ? "en" : "hi");
// ------------------------------------------------------------ the look ---

// Dark, light, or whatever the phone is set to (the default). Dark is the better one outdoors at night.
const lightOutside = matchMedia("(prefers-color-scheme: light)");
const LOOKS = ["auto", "light", "dark"];
const lookPicked = () => core.recall("look") ?? "auto";
const isLight = () => document.documentElement.dataset.theme === "light";
function applyLook() {
  const pick = lookPicked(), light = pick === "light" || pick === "auto" && lightOutside.matches;
  document.documentElement.dataset.theme = light ? "light" : "dark";
  document.querySelector("meta[name=theme-color]")?.setAttribute("content", light ? "#FAF6EE" : "#0B3A2E");
}
applyLook();
core.tellApp();
lightOutside.addEventListener("change", () => { applyLook(); draw(); });

$("me").onclick = () => profile();

/** The first letter of a volunteer's name, for the button that opens their profile. */
const initial = () => S.name && (core.joined() || S.coordinator) ? [...S.name.trim()][0]?.toUpperCase() : null;

/**
 * The profile: who you are, and the way between reporting someone, volunteering and an NGO's dashboard.
 * There is no switch on the screen: most people only ever do one of them.
 */
// Apps a join link can go to, as round buttons: a mark drawn in each app's own colour.
const APPS = [
  ["WhatsApp", "#25D366", s => "https://wa.me/?text=" + encodeURIComponent(s.message),
    ICONS.whatsapp],
  ["Telegram", "#2AABEE", s => `https://t.me/share/url?url=${encodeURIComponent(s.url)}&text=${encodeURIComponent(s.text)}`,
    "M20.6 4.3 3.2 11c-.9.4-.9 1.3 0 1.6l4.4 1.4 1.7 5.3c.2.6.9.7 1.3.3l2.5-2.3 4.6 3.4c.6.4 1.3.1 1.5-.6l2.8-14.4c.2-.9-.6-1.6-1.4-1.4zM9.6 14.1l7.4-6.3-5.8 7.3-.3 3z"],
  [null, "#1A73E8", s => "sms:?&body=" + encodeURIComponent(s.message),
    "M6 4h12a3 3 0 0 1 3 3v8a3 3 0 0 1-3 3H9.5L5 21.5V18a3 3 0 0 1-2-2.8V7a3 3 0 0 1 3-3z"],
  [null, "#6C7A72", s => `mailto:?subject=${encodeURIComponent(s.title)}&body=${encodeURIComponent(s.message)}`,
    "M4 5h16a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2zm0 2.3v.3l8 5.1 8-5.1v-.3zm16 2.6-8 5.1-8-5.1V17h16z"],
  ["Facebook", "#1877F2", s => "https://www.facebook.com/sharer/sharer.php?u=" + encodeURIComponent(s.url),
    "M13.7 21v-7.4h2.5l.4-3h-2.9V8.8c0-.8.3-1.4 1.5-1.4h1.5V4.8c-.3 0-1.2-.1-2.2-.1-2.2 0-3.7 1.3-3.7 3.8v2.1H8.3v3h2.5V21z"],
  ["X", "#000000", s => `https://x.com/intent/post?text=${encodeURIComponent(s.text)}&url=${encodeURIComponent(s.url)}`,
    "M4 3.5h4.4l4 5.6 4.8-5.6h2.2l-6 7 6.6 9.5h-4.4l-4.3-6.1-5.3 6.1H3.8l6.6-7.6z"],
];

/**
 * Sharing the join link, one way wherever it starts, as YouTube does: Android's share sheet inside the app, the
 * phone's own share sheet in a phone's browser (every app on the phone), and on a computer a box with the apps
 * people use and the link to copy.
 */
async function shareJoin() {
  const s = core.joinShare(t);
  if (window.RaatApp?.share) return window.RaatApp.share(s.title, s.message);
  if (navigator.share && matchMedia("(pointer: coarse)").matches) {
    try {
      return await navigator.share({ title: s.title, text: s.text, url: s.url });
    } catch (e) {
      if (e.name === "AbortError") return;
    }
  }
  shareBox(s);
}

function shareBox(s) {
  const el = h("dialog", { className: "sheet share", "aria-label": t.shareLink });
  const shut = () => { el.close(); el.remove(); };
  const app = ([name, colour, href, d], k) => {
    const mark = h("i", { style: `--app:${colour}` });
    mark.innerHTML = `<svg viewBox="0 0 24 24" width="30" height="30" aria-hidden="true"><path fill="currentColor" d="${d}"/></svg>`;
    return h("a", { className: "app", href: href(s), target: "_blank", rel: "noopener" }, mark, h("span", {}, name ?? t.shareApps[k]));
  };
  const more = navigator.share && h("button", { type: "button", className: "app", onclick: () => navigator.share({ title: s.title, text: s.text, url: s.url }).catch(() => {}) },
    h("i", { style: "--app:var(--seam)" }, icon("share", 28)), h("span", {}, t.shareMore));
  const field = h("input", { value: s.url, readOnly: true, "aria-label": t.shareLink, onfocus: e => e.target.select() });
  const copyBtn = button("patch quiet small", t.copyLink, async () => {
    const ok = await core.copy(s.url), label = copyBtn.querySelector("span");
    if (!ok) return field.focus(), core.set({ notice: "copyFailed" });
    label.textContent = t.copyDone;
    setTimeout(() => { label.textContent = t.copyLink; }, 2500);
  });
  el.append(
    h("div", { className: "scroll" },
      h("div", { className: "row between" }, h("h2", { className: "mid", tabIndex: -1, autofocus: true }, t.shareLink),
        h("button", { type: "button", className: "x", "aria-label": t.close, onclick: shut }, icon("close", 24))),
      h("div", { className: "apps" }, ...APPS.map(app), more),
      h("div", { className: "linkbox" }, field, copyBtn),
      h("p", { className: "note" }, t.shareCodeNote, " ", h("b", { className: "pink" }, s.code))));
  el.addEventListener("cancel", e => { e.preventDefault(); shut(); });
  el.addEventListener("click", e => { if (e.target === el) shut(); });
  document.body.append(el);
  el.showModal();
}

function profile() {
  const el = h("dialog", { className: "sheet", "aria-label": t.profile });
  const shut = () => { el.close(); el.remove(); };
  const go = m => { shut(); if (m !== mode()) core.openTab(m); };
  const row = (m, ico, label) => {
    const b = h("button", { type: "button", className: "patch " + (m === mode() ? "main" : "quiet"), "aria-current": String(m === mode()),
      onclick: () => go(m) }, icon(ico, 26), h("span", {}, label), m === mode() && h("i", { className: "tick" }, icon("check", 22)));
    return b;
  };
  const looks = LOOKS.map(k => h("button", { type: "button", className: "choice", "aria-pressed": String(lookPicked() === k), onclick: () => {
    core.remember("look", k === "auto" ? null : k);
    applyLook();
    looks.forEach((b, i) => b.setAttribute("aria-pressed", String(LOOKS[i] === k)));
    draw();
  } }, { auto: t.lookAuto, light: t.lookLight, dark: t.lookDark }[k]));
  const who = S.pending ? t.waitingFor(S.pending) : S.email || (core.joined() ? t.volunteerAt(S.memberOrg) : S.coordinator || t.noAccount);
  el.append(
    h("div", { className: "scroll" },
      h("div", { className: "whoami" }, h("span", { className: "label light me", "aria-hidden": "true" }, initial() ?? icon("person", 28)),
        h("div", {}, h("h2", { className: "mid", tabIndex: -1, autofocus: true }, S.name && initial() ? S.name : t.profile), note(who))),
      h("hr"),
      h("div", { className: "menu" },
        row("report", "mic", t.meReport),
        row("volunteer", "bike", core.joined() ? t.meVolunteering : t.firstVolunteer),
        S.coordinator && row("ngo", "people", t.meNgo)),
      h("div", { className: "looks", role: "group", "aria-label": t.look }, ...looks),
      !S.coordinator && link(t.registerNgoLink, () => { shut(); core.setRegistering(true); }),
      (core.joined() || S.coordinator) && forgetLink(shut)),
    h("div", { className: "acts" }, link(t.close, shut)));
  el.addEventListener("cancel", e => { e.preventDefault(); shut(); });
  el.addEventListener("click", e => { if (e.target === el) shut(); });
  document.body.append(el);
  el.showModal();
}
$("notice").onclick = () => core.set({ notice: null });
core.onChange(draw);
addEventListener("resize", draw);
document.fonts?.ready.then(draw);
draw();
// Clocks on screen: the countdown, and the minutes until a volunteer arrives.
setInterval(() => { if (S.duty.offer) open.update(); }, 100);
setInterval(() => { if (!S.duty.offer && !document.hidden) draw(); }, 5000);
navigator.serviceWorker?.register("sw.js").catch(() => {});
core.resume();
