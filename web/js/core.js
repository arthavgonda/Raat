// Everything the page knows and does, apart from drawing it. The same rules as Repo.kt.
import { WEAVE_ROWS } from "./knit.js";

// ?phone=2 is a second, separate phone in another tab: handy for showing a demo on one computer.
const SELF = "raat" + (new URLSearchParams(location.search).get("phone") ?? "") + ".";
const saved = key => localStorage.getItem(SELF + key);
const save = (key, value) => value === null ? localStorage.removeItem(SELF + key) : localStorage.setItem(SELF + key, value);
/** For the screens: small things to remember in this browser, such as which messages have been read. */
export const remember = (key, value) => { try { save(key, value); } catch { /* private browsing */ } };
export const recall = key => { try { return saved(key); } catch { return null; } };
const wait = ms => new Promise(done => setTimeout(done, ms));
export const MAX_SECONDS = 30;

// Links people are sent: ?join=CODE to volunteer with an NGO, ?coord=LINK for its coordinator (works once),
// ?ngo=new to register an NGO (from the app). Taken off the address at once, so the coordinator link isn't
// left in the history.
const params = new URLSearchParams(location.search), linkJoin = params.get("join"), linkCoord = params.get("coord");
const linkNgo = params.get("ngo") === "new";
// ?app=1: opened inside the Android app, for an NGO only: its sign-up, then its dashboard. The app passes its
// look and language, draws its own bar, and is told the NGO's name once there is one.
export const inApp = params.get("app") === "1" && !!window.RaatApp;
if (inApp) {
  const look = params.get("look"), lang = params.get("lang");
  if (look === "light" || look === "dark") save("look", look);
  if (lang === "hi" || lang === "en") save("lang", lang);
}
/**
 * A tapped link opens the Raat app by itself, where it is installed. Inside another app's own browser, or pasted into
 * one, it opens here instead: on Android, this is the way across. Without the app it comes back with noapp, and the
 * way is to the app itself.
 */
export const appLink = !inApp && /Android/i.test(navigator.userAgent) && (linkJoin || linkNgo) ? params.has("noapp") ? { get: "https://github.com/arthavgonda/Raat/releases/latest" }
  : { open: `intent://${location.host}/${location.search}#Intent;scheme=https;package=com.example.raat;S.browser_fallback_url=${encodeURIComponent(location.href.split("#")[0] + "&noapp=1")};end` } : null;
if (linkJoin || linkCoord || linkNgo) {
  params.delete("noapp");
  params.delete("join");
  params.delete("coord");
  params.delete("ngo");
  history.replaceState(null, "", location.pathname + (params.size ? "?" + params : ""));
}

export const S = {
  lang: saved("lang") ?? (navigator.languages.some(l => /^hi|-IN$/i.test(l)) ? "hi" : "en"),
  tab: saved("tab") ?? "report", typing: false, draft: null, report: null, weave: JSON.parse(saved("weave") ?? "[]"),
  member: saved("member") === "1", duty: { onDuty: false, blankets: 1, offer: null, job: null },
  // pending: the NGO they joined, until its coordinator approves them. coordinator: the NGO they run.
  name: saved("name") ?? "", pending: saved("pending") ?? "", coordinator: saved("coord") ?? "", org: null, orgAt: 0, hours: 12, memberOrg: saved("memberOrg") ?? "",
  joinCode: (linkJoin ?? "").toUpperCase(), joinOrg: "",
  // On the page where an NGO registers itself.
  registering: linkNgo,
  // travel: foot, cycle, bike or car. onboarded: the last version of the introduction this browser went through.
  // setup: joined just now, the rest of the introduction follows. known: the server has said who this is.
  // needsEmail: the server asks for an email confirmed with a code before they go on. email: the one confirmed, masked.
  // emailAsk: what was refused for want of one ("join", "ngo", "link" or "duty"), done once it is. codeTo: where the code went.
  needsEmail: false, email: "", emailAsk: "", emailName: "", codeTo: "", codeAt: 0,
  travel: saved("travel") ?? "", onboarded: +(saved("onboarded") ?? 0), setup: false, known: false,
  // Past the first screen. Anyone who used Raat here before, or came from a join or coordinator link, already is.
  welcomed: saved("welcomed") === "1" || !!saved("token") || !!linkJoin || !!linkCoord || linkNgo,
  // Each "on", "ask" (the browser will show its prompt), "off" (blocked in its settings) or "none" (not in this browser).
  // answers: how many times each question was answered, so a page knows its own question was.
  perms: { location: "ask", notify: "ask", mic: "ask", answers: {} },
  chatOpen: false, busy: false, notice: null, place: null, locating: false, blocked: false, micDenied: false, playing: false,
};
if (saved("report")) S.report = { id: saved("report"), status: "RECEIVED", timeline: [] };
if (linkJoin) S.tab = "volunteer";
if (linkCoord) S.tab = "ngo";
if (inApp) {
  // Signed up already: the dashboard. Otherwise the sign-up form, every time.
  if (S.coordinator || linkCoord) S.tab = "ngo";
  else S.registering = true;
  S.welcomed = true;
}
/** Tells the app the NGO it now runs, so its profile can offer the dashboard. */
export const tellApp = () => { if (inApp && S.coordinator) window.RaatApp.registered(S.coordinator); };
/** Back to the app, from the sign-up's Cancel. */
export const leaveApp = () => window.RaatApp?.close();
export const metresBetween = (a, b) => metres(a, b);

/**
 * Raise this when the introduction gains a step. Volunteers who joined on an older version are then
 * asked only for what they are missing, in a pop-up, instead of going through it all again.
 */
export const ONBOARDING_VERSION = 2;
export const joined = () => S.member || !!S.pending;
/** Checked again on every visit. Travel is needed for dispatch; the rest is asked once per version. */
export function needs() {
  const n = [];
  if (S.needsEmail) n.push("email");
  if (!joined()) return n;
  if (!S.travel) n.push("travel");
  // Blocked counts too: the page says where to turn it back on.
  if (["ask", "off"].includes(S.perms.location) || ["ask", "off"].includes(S.perms.notify)) n.push("permissions");
  if (S.onboarded < ONBOARDING_VERSION) n.push("how");
  return n;
}
/** Someone who joined on an older version, with something missing: a pop-up, not the whole introduction. */
export function popUpDue() {
  if (S.emailAsk === "duty" || (S.tab === "ngo" && S.coordinator)) return S.needsEmail;
  if (!joined() || S.setup || !(S.known || S.needsEmail)) return false;
  const n = needs();
  return n.includes("email") || n.includes("travel") || (S.onboarded < ONBOARDING_VERSION && n.length > 0);
}

let listener = () => {};
export const onChange = f => { listener = f; };
export const set = changes => { Object.assign(S, changes); listener(); };
const duty = changes => set({ duty: { ...S.duty, ...changes } });
export const finished = r => r.status === "RESOLVED" || r.status === "UNFILLED";
// An NGO can ask volunteers again about someone nobody went to, so keep an eye on those for a few hours.
const settled = r => r.status === "RESOLVED" || (r.status === "UNFILLED" && Date.now() / 1000 - (r.timeline[0]?.t ?? 0) > 3 * 3600);
/** Who this browser can be: everyone reports, anyone may volunteer, and a coordinator runs their NGO. */
export const modes = () => ["report", "volunteer", ...(S.coordinator ? ["ngo"] : [])];

// ------------------------------------------------------------- network ---

/** The server answered, and said no. Anything else that fails is a lost connection. */
class Refused extends Error { constructor(status, code) { super(code); this.status = status; this.code = code; } }

async function call(method, path, body) {
  const headers = { ...(body && { "content-type": "application/json" }), ...(saved("token") && { authorization: "Bearer " + saved("token") }) };
  const r = await fetch(path, { method, headers, body: body && JSON.stringify(body), signal: AbortSignal.timeout(35000) });
  const json = await r.json().catch(() => null);
  if (r.ok && json) return json;
  if (!json?.error || r.status === 500) throw new Error("HTTP " + r.status);
  throw new Refused(r.status, json.error);
}

let registering = null;
const register = () => registering ??= (async () => {
  if (!saved("token")) save("token", (await call("POST", "/devices", {})).token);
})().finally(() => { registering = null; });

async function ask(method, path, body) {
  await register();
  try {
    return await call(method, path, body);
  } catch (e) {
    if (e.status !== 401) throw e;
    // The server no longer knows this browser. Start again as a new one.
    save("token", null);
    ["member", "pending", "coord", "memberOrg"].forEach(k => save(k, null));
    set({ member: false, pending: "", coordinator: "", org: null, duty: { onDuty: false, blankets: 1, offer: null, job: null } });
    await register();
    return call(method, path, body);
  }
}

let revision = 0; // bumped by every action, so a poll that started earlier cannot undo it

// What was refused until their email is confirmed, to carry on with afterwards.
let refused = null;

/** kind: for what the server may refuse until an email is confirmed. See [S.emailAsk]. name: whom the code's mail greets. */
async function act(work, kind, name = "") {
  if (S.busy) return;
  revision++;
  set({ busy: true, notice: null });
  try {
    await work();
  } catch (e) {
    if (e.code === "email_needed" && kind) {
      refused = work;
      return set({ needsEmail: true, emailAsk: kind, emailName: name.trim() });
    }
    const notice = { taken: "taken", expired: "expired", not_yours: "expired", bad_invite: "badInvite", bad_phone: "badPhone",
      already_volunteer: "alreadyVolunteer", bad_link: "badLink", not_a_coordinator: "notCoordinator", not_found: "gone",
      not_unfilled: "alreadyAsking", chat_closed: "chatClosed", bad_photo: "badPhoto", bad_name: "badName", already_coordinator: "alreadyCoordinator", daily_limit: "tooMany", runs_ngo: "runsNgo",
      bad_email: "badEmail", bad_code: "badCode", old_code: "oldCode", too_many_codes: "tooManyCodes", too_many_tries: "tooManyTries", no_codes_today: "noCodesToday" }[e.code] ?? "offline";
    set({ notice, duty: { ...S.duty, offer: null } });
  } finally {
    revision++;
    set({ busy: false });
  }
  watch();
}

// ------------------------------------------------------------ location ---

let watcher = null;
export function locate() {
  if (watcher !== null || !navigator.geolocation) return;
  set({ locating: true, blocked: false });
  watcher = navigator.geolocation.watchPosition(({ coords: c, timestamp }) => {
    const old = S.place;
    if (old && timestamp - old.at < 20000 && c.accuracy > old.accuracy) return;
    set({ locating: false, place: { lat: c.latitude, lng: c.longitude, accuracy: Math.round(c.accuracy), at: timestamp } });
    if (askingFor.has("location")) answered("location");
  }, e => {
    if (e.code === e.PERMISSION_DENIED) {
      navigator.geolocation.clearWatch(watcher);
      watcher = null;
      set({ locating: false, blocked: true });
      if (askingFor.has("location")) answered("location");
    }
  }, { enableHighAccuracy: true, maximumAge: 10000 });
}

async function placeWithin(ms) {
  locate();
  for (const end = Date.now() + ms; !S.place && !S.blocked && Date.now() < end;) await wait(150);
  return S.place;
}

function metres(a, b) {
  const rad = Math.PI / 180, h = Math.sin((b.lat - a.lat) * rad / 2) ** 2
    + Math.cos(a.lat * rad) * Math.cos(b.lat * rad) * Math.sin((b.lng - a.lng) * rad / 2) ** 2;
  return 12742000 * Math.asin(Math.sqrt(h));
}

// ------------------------------------------------------------ speaking ---

let tape = null, pending = null;
let sound = null;
/** Browsers only allow sound after a tap, so every tap that may need it later calls this. */
function unlock() {
  sound ??= new (window.AudioContext ?? window.webkitAudioContext)();
  if (sound.state === "suspended") sound.resume();
}

export async function speak() {
  if (tape || S.draft) return;
  unlock();
  let stream;
  try {
    stream = await navigator.mediaDevices.getUserMedia({ audio: { channelCount: 1, noiseSuppression: true, echoCancellation: false } });
  } catch {
    return set({ micDenied: true });
  }
  set({ micDenied: false });
  locate();
  const kind = ["audio/webm;codecs=opus", "audio/mp4", "audio/ogg;codecs=opus"].find(t => MediaRecorder.isTypeSupported(t));
  const recorder = new MediaRecorder(stream, { mimeType: kind, audioBitsPerSecond: 32000 });
  const parts = [], meter = sound.createAnalyser(), wave = new Float32Array(1024), began = Date.now(), weave = [];
  meter.fftSize = 1024;
  sound.createMediaStreamSource(stream).connect(meter);
  recorder.ondataavailable = e => { if (e.data.size) parts.push(e.data); };
  recorder.start(1000);
  let loudest = .5;
  const timer = setInterval(() => {
    const seconds = (Date.now() - began) / 1000;
    meter.getFloatTimeDomainData(wave);
    const level = Math.min(1, Math.sqrt(wave.reduce((m, v) => Math.max(m, Math.abs(v)), 0)));
    loudest = Math.max(loudest * .9, level);
    if (weave.length <= seconds * WEAVE_ROWS / MAX_SECONDS) weave.push(.12 + .95 * loudest);
    set({ draft: { kind: "recording", began, level }, weave: [...weave] });
    if (seconds >= MAX_SECONDS) finishSpeaking();
  }, 70);
  tape = {
    stop: () => new Promise(done => {
      clearInterval(timer);
      recorder.onstop = () => {
        stream.getTracks().forEach(t => t.stop());
        done({ blob: new Blob(parts, { type: kind }), seconds: Math.ceil((Date.now() - began) / 1000) });
      };
      recorder.stop();
    }),
  };
  set({ draft: { kind: "recording", began, level: 0 }, weave: [] });
}

export async function finishSpeaking() {
  if (!tape) return;
  const t = tape;
  tape = null;
  set({ draft: { kind: "sending" } });
  const { blob, seconds } = await t.stop();
  if (blob.size < 500) return set({ draft: { kind: "failed", why: "MIC" } });
  const audio = await new Promise(done => {
    const r = new FileReader();
    r.onload = () => done(r.result.slice(r.result.indexOf(",") + 1));
    r.readAsDataURL(blob);
  });
  submit({ id: crypto.randomUUID(), audio, audioSeconds: Math.min(MAX_SECONDS, seconds) });
}

export async function cancelSpeaking() {
  const t = tape;
  tape = null;
  await t?.stop();
  set({ draft: null });
}

export function sendText(text) {
  set({ weave: [], typing: false });
  submit({ id: crypto.randomUUID(), text: text.trim() });
}

export const retry = () => pending ? submit(pending) : set({ draft: null });
export const discard = () => { pending = null; set({ draft: null }); };

async function submit(report) {
  pending = report;
  set({ draft: { kind: "sending" } });
  const why = await send(report);
  if (why) set({ draft: { kind: "failed", why } });
}

async function send(report) {
  if (S.blocked) S.blocked = false; // they may have allowed it since
  const at = await placeWithin(20000);
  if (!at) return "LOCATION";
  for (let attempt = 0; attempt < 3; attempt++) {
    try {
      // Same id every time, so a lost reply can't create a second report.
      await ask("POST", "/reports", { ...report, lat: at.lat, lng: at.lng, accuracy: at.accuracy });
      pending = null;
      save("report", report.id);
      save("weave", JSON.stringify(S.weave));
      revision++;
      set({ draft: null, report: { id: report.id, status: "RECEIVED", timeline: [], lat: at.lat, lng: at.lng } });
      watch();
      return null;
    } catch (e) {
      if (e instanceof Refused) return { daily_limit: "LIMIT", busy: "BUSY", bad_audio: "MIC", empty: "MIC" }[e.code] ?? "NETWORK";
      await wait(1500 * (attempt + 1));
    }
  }
  return "NETWORK";
}

/** The reporter's number for the volunteer who goes, or empty to take it back. */
export const setCallback = phone => act(async () => set({ report: await ask("POST", `/reports/${S.report.id}/phone`, { phone: phone.trim() }) }));
export const volunteerToo = () => act(async () => set({ report: await ask("POST", `/reports/${S.report.id}/volunteer`, {}) }));
export function newReport() {
  revision++;
  save("report", null);
  set({ report: null });
}

// -------------------------------------------------------- volunteering ---

export const join = (name, inviteCode, blankets, phone = "") => act(async () => {
  const r = await ask("POST", "/volunteers", { name: name.trim(), inviteCode: inviteCode.trim(), blankets, phone: phone.trim(), ...(S.travel && { travel: S.travel }) });
  const duty = { ...S.duty, name: name.trim(), blankets };
  save("name", name.trim());
  // The rest of the introduction carries on as pages.
  save("welcomed", "1");
  if (r.status === "pending") {
    save("pending", r.org);
    return set({ pending: r.org, duty, name: name.trim(), setup: true, known: true, welcomed: true });
  }
  save("member", "1");
  save("pending", null);
  set({ member: true, pending: "", duty, name: name.trim(), setup: true, known: true, welcomed: true });
}, "join", name);
/** Saved on the server, where dispatch uses it for how far to ask them and when they would arrive. */
export const setTravel = travel => act(async () => {
  await ask("POST", "/profile", { travel });
  save("travel", travel);
  set({ travel });
});
/** The introduction, or the pop-up standing in for its new steps, is over. */
export function finishSetup() {
  save("onboarded", String(ONBOARDING_VERSION));
  set({ onboarded: ONBOARDING_VERSION, setup: false });
}

/** What this browser lets Raat do, kept up to date as the person changes it. */
let permsWatched = false, micOn = false;
const askingFor = new Set();
const state = q => !q ? "ask" : q.state === "granted" ? "on" : q.state === "denied" ? "off" : "ask";
export async function checkPerms() {
  const geo = await navigator.permissions?.query({ name: "geolocation" }).catch(() => null);
  // Firefox cannot be asked about the microphone; then only a yes on this visit is known.
  const mic = await navigator.permissions?.query({ name: "microphone" }).catch(() => null);
  if (geo && !permsWatched) { permsWatched = true; geo.onchange = checkPerms; if (mic) mic.onchange = checkPerms; }
  const n = window.Notification?.permission;
  set({ perms: {
    location: S.place ? "on" : state(geo),
    notify: !n ? "none" : n === "granted" ? "on" : n === "denied" ? "off" : "ask",
    mic: micOn ? "on" : !navigator.mediaDevices?.getUserMedia ? "none" : state(mic),
    answers: S.perms.answers,
  } });
}
/** A page asking for [k] plays its yes or no once the browser's question has been answered. */
function answered(k) {
  askingFor.delete(k);
  S.perms.answers[k] = (S.perms.answers[k] ?? 0) + 1;
  checkPerms();
}
export function allowLocation() {
  askingFor.add("location");
  if (S.place) return answered("location");
  // Blocked earlier: watching again fails at once, which counts as the answer.
  if (watcher !== null) { navigator.geolocation.clearWatch(watcher); watcher = null; }
  locate();
}
export const allowNotify = () => window.Notification?.requestPermission().then(() => answered("notify"));
/** Asked on its own page: says yes or no, and lets the microphone go again at once. */
export async function allowMic() {
  try {
    const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
    stream.getTracks().forEach(track => track.stop());
    micOn = true;
    set({ micDenied: false });
  } catch {
    set({ micDenied: true });
  }
  answered("mic");
}
/** Joined one NGO and would rather use another code. */
export const otherCode = () => set({ pending: "", joinCode: "", joinOrg: "" });

/** What this browser may do, as the server sees it: approval and removal happen elsewhere. */
const whoAmI = async () => knownAs(await ask("GET", "/me"));
function knownAs(me) {
  const member = me.role === "volunteer", pending = me.role === "pending" ? me.org : "";
  // Chosen on another device, or in the app, counts too.
  const travel = me.travel || S.travel;
  save("travel", travel || null);
  save("member", member ? "1" : null);
  save("pending", pending || null);
  save("coord", me.coordinates || null);
  save("memberOrg", member && me.org || null);
  save("name", me.name || null);
  if (S.member && !member) set({ notice: me.moved ? "moved" : "removed", duty: { ...S.duty, onDuty: false, offer: null, job: null } });
  set({ member, pending, travel, known: true, name: me.name ?? "", memberOrg: member ? me.org ?? "" : "", coordinator: me.coordinates, ...(!me.coordinates && { org: null }),
    needsEmail: !!me.needsEmail, email: me.email ?? "" });
}

// --------------------------------------------------------------- email ---

/** Seconds until another code may be asked for. */
export const codeWait = () => Math.max(0, Math.ceil(60 - (Date.now() - S.codeAt) / 1000));
/** One already sent to this address still stands, so going back to it sends nothing; only [again] asks for another. */
export const sendCode = (email, again = false) => act(async () => {
  const { wait = 60 } = await ask("POST", "/email", { email: email.trim(), name: S.emailName || S.name, lang: S.lang, again });
  set({ codeTo: email.trim(), codeAt: Date.now() - (60 - wait) * 1000 });
});
export const otherEmail = () => set({ codeTo: "", notice: null });
/** Not now: back to what they were doing before. */
export function dropEmail() {
  refused = null;
  set({ emailAsk: "", codeTo: "", notice: null });
}
/** Right: whatever was waiting for it carries on. On a new phone they may have their old place back already. */
export const checkCode = code => act(async () => {
  const kind = S.emailAsk, ngo = kind === "ngo" || kind === "link" || (!kind && S.tab === "ngo");
  knownAs(await ask("POST", "/email/check", { email: S.codeTo, code, for: ngo ? "ngo" : "volunteer" }));
  const next = refused;
  refused = null;
  try {
    if (kind === "join" && joined()) {
      save("welcomed", "1");
      set({ setup: true, welcomed: true });
    } else if (kind === "ngo" && S.coordinator) {
      save("tab", "ngo");
      save("welcomed", "1");
      set({ tab: "ngo", registering: false, welcomed: true });
      tellApp();
    } else await next?.();
  } finally {
    set({ emailAsk: "", codeTo: "", codeAt: 0 });
  }
});
/** Name, number, email, place with an NGO: gone. What they reported stays theirs to follow. */
export const forgetMe = () => act(async () => {
  const me = await ask("POST", "/me/delete", {}), ran = S.coordinator;
  set({ member: false, pending: "" });
  knownAs(me);
  save("onboarded", null);
  save("tab", "report");
  set({ tab: "report", onboarded: 0, notice: "forgotten", duty: { onDuty: false, blankets: 1, offer: null, job: null } });
  if (inApp && ran) { window.RaatApp.registered(""); leaveApp(); }
});

// --------------------------------------------------------- coordinators ---

const coordinate = (method, path, body) => act(async () => set({ org: await ask(method, path, body), orgAt: Date.now() }));
export const askAgain = id => coordinate("POST", `/org/reports/${id}/again`, {});
export const setHours = hours => { set({ hours }); watch(); };
export const approve = id => coordinate("POST", `/org/members/${id}/approve`, {});
export const setRegistering = on => set({ registering: on, notice: null });

/** An NGO signs itself up and is its coordinator from now on. */
export const registerNgo = (name, contact, phone, city) => act(async () => {
  const org = await ask("POST", "/ngos", { name, contact, phone, city });
  save("coord", org.name);
  save("tab", "ngo");
  save("welcomed", "1");
  set({ coordinator: org.name, org, orgAt: Date.now(), tab: "ngo", registering: false, welcomed: true });
  tellApp();
}, "ngo", contact);
export const removeMember = id => coordinate("POST", `/org/members/${id}/remove`, {});
export const newJoinCode = () => coordinate("POST", "/org/code", {});
export const shelterBeds = (id, beds) => coordinate("POST", `/org/shelters/${id}/beds`, { beds });
/** A shelter where the coordinator put its pin. */
export const addShelter = (name, beds, phone, at) => act(async () => {
  if (!at) return set({ notice: "pickPlace" });
  set({ org: await ask("POST", "/org/shelters", { name: name.trim(), beds, phone: phone.trim(), lat: at.lat, lng: at.lng }), orgAt: Date.now() });
});
/** Places matching what was typed, from Amazon Location, nearest to [near] first. */
export async function findPlaces(q, near) {
  const where = near ? `&lat=${near.lat.toFixed(5)}&lng=${near.lng.toFixed(5)}` : "";
  return (await ask("GET", `/org/places?q=${encodeURIComponent(q)}${where}`)).places;
}
/** The address at a point, for the pin. */
export async function placeName(lat, lng) {
  return (await ask("GET", `/org/places?lat=${lat.toFixed(5)}&lng=${lng.toFixed(5)}`)).label;
}
/** Where this device is, waiting up to 15 seconds. */
export const placeHere = () => placeWithin(15000);
export const joinLink = () => `${location.origin}/?join=${S.org.joinCode}`;
/** What a volunteer is sent: who is asking, what to do, the code for the app, and the link. */
export function joinShare(t) {
  const code = S.org.joinCode.replace(/^(.{4})/, "$1 "), url = joinLink(), title = t.shareTitle(S.org.name), text = t.shareText(S.org.name, code);
  return { title, text, url, code, message: `${text}\n${url}` };
}
export async function copy(text) {
  try {
    await navigator.clipboard.writeText(text);
    return true;
  } catch {
    // Where the clipboard is not offered to pages (some in-app browsers), the old way.
    const area = Object.assign(document.createElement("textarea"), { value: text, readOnly: true });
    area.style.cssText = "position:fixed;opacity:0;top:0";
    document.body.append(area);
    area.select();
    let ok = false;
    try { ok = document.execCommand("copy"); } catch { ok = false; }
    area.remove();
    return ok;
  }
}
/** Past the first pages, which asked for location and the microphone on pages of their own. */
export function welcome(tab) {
  save("welcomed", "1");
  set({ welcomed: true });
  openTab(tab);
  if (tab === "report" && S.perms.location === "on") locate();
}

export function openTab(tab) {
  save("tab", tab);
  set({ tab });
  watch();
}

export const setBlankets = n => duty({ blankets: Math.min(50, Math.max(0, n)) });
let sentFrom = null;

export const setDuty = on => {
  if (on) {
    unlock();
    if (window.Notification?.permission === "default") Notification.requestPermission();
  }
  return act(async () => {
    if (!on) {
      await ask("POST", "/duty", { onDuty: false });
      return duty({ onDuty: false, offer: null });
    }
    const at = await placeWithin(15000);
    if (!at) return set({ notice: "needLocation" });
    await ask("POST", "/duty", { onDuty: true, lat: at.lat, lng: at.lng, blankets: S.duty.blankets });
    sentFrom = at;
    duty({ onDuty: true });
  }, "duty");
};

export const accept = () => act(async () => {
  const { job } = await ask("POST", `/jobs/${S.duty.offer.id}/accept`, {});
  duty({ offer: null, job });
  openTab("volunteer");
});
export const decline = () => act(async () => {
  await ask("POST", `/jobs/${S.duty.offer.id}/decline`, {});
  duty({ offer: null });
});
const job = name => act(async () => duty({ job: (await ask("POST", `/jobs/${S.duty.job.id}/${name}`, {})).job }));
export const arrived = () => job("arrived");
/** Short of blankets: volunteers nearby who carry some are asked to bring [count], and NGOs around see it. */
export const moreBlankets = count => act(async () => duty({ job: (await ask("POST", `/jobs/${S.duty.job.id}/more-blankets`, { count })).job }));

// -------------------------------------------------------------- chat ---

/** The chat with the volunteer on the job, or with whoever reported the person: whichever side this is on. */
export const thread = () => S.tab === "volunteer" ? S.duty.job?.chat ?? null : S.tab !== "ngo" ? S.report?.chat ?? null : null;
export const openChat = on => set({ chatOpen: on, notice: null });
/** Text, and up to four photos as base64 JPEGs: one message each, the words going with the first. */
export const sendChat = (text, photos = []) => act(async () => {
  const bodies = photos.length ? photos.map((photo, i) => i || !text ? { photo } : { photo, text }) : [{ text }];
  for (const body of bodies) {
    if (S.tab === "volunteer") duty({ job: (await ask("POST", `/jobs/${S.duty.job.id}/chat`, body)).job });
    else set({ report: await ask("POST", `/reports/${S.report.id}/chat`, body) });
  }
});
export const shelterFull = () => job("shelter-full");
/** given: blankets handed out there, more than one when they found others in the cold too. */
export const resolve = (outcome, bedsLeft, given) => act(async () => {
  await ask("POST", `/jobs/${S.duty.job.id}/resolve`, { outcome, ...(bedsLeft !== undefined && { bedsLeft }), ...(given !== undefined && { given }) });
  hush();
  const used = given ?? (outcome === "BLANKET" || outcome === "SHELTER" ? 1 : 0);
  duty({ job: null, blankets: Math.max(0, S.duty.blankets - used) });
});
export const release = () => act(async () => {
  await ask("POST", `/jobs/${S.duty.job.id}/release`, {});
  hush();
  duty({ job: null });
});

let player = null;
export function play(url) {
  if (player) return hush();
  player = new Audio(url);
  player.onended = hush;
  player.onerror = () => { hush(); set({ notice: "cantPlay" }); };
  player.play().catch(() => {});
  set({ playing: true });
}
function hush() {
  player?.pause();
  player = null;
  if (S.playing) set({ playing: false });
}

// ------------------------------------------------------------- ringing ---

let ringing = null;
function chime() {
  // Chrome refuses to buzz a page nobody has tapped yet, and says so in the console.
  if (navigator.userActivation?.hasBeenActive ?? true) navigator.vibrate?.([350, 150, 350, 150, 600]);
  if (sound?.state !== "running") return;
  [[659, 0], [880, .18], [659, .36], [988, .54]].forEach(([hz, at]) => {
    const tone = sound.createOscillator(), loud = sound.createGain(), t = sound.currentTime + at;
    tone.type = "triangle";
    tone.frequency.value = hz;
    loud.gain.setValueAtTime(0, t);
    loud.gain.linearRampToValueAtTime(.5, t + .02);
    loud.gain.exponentialRampToValueAtTime(.001, t + .34);
    tone.connect(loud).connect(sound.destination);
    tone.start(t);
    tone.stop(t + .36);
  });
}

let rung = null, awake = null;
/** Keeps the bell, the notification and the screen in step with what is being asked. */
export async function attend(t) {
  const offer = S.duty.offer;
  if (offer && !ringing) { chime(); ringing = setInterval(chime, 2600); }
  if (!offer && ringing) { clearInterval(ringing); ringing = null; if (navigator.userActivation?.hasBeenActive ?? true) navigator.vibrate?.(0); }
  if (offer && rung !== offer.id) {
    rung = offer.id;
    if (document.hidden && window.Notification?.permission === "granted") {
      const r = await navigator.serviceWorker?.ready;
      r?.showNotification(t.offerTitle, { body: S.lang === "hi" ? offer.summaryHi : offer.summaryEn, tag: "offer", requireInteraction: true, icon: "icon-192.png" });
    }
  }
  if (!offer && rung) { rung = null; (await navigator.serviceWorker?.ready)?.getNotifications({ tag: "offer" }).then(l => l.forEach(n => n.close())); }
  const need = S.duty.onDuty || S.draft?.kind === "recording";
  if (need && !awake && !document.hidden && navigator.wakeLock) {
    awake = true;
    awake = await navigator.wakeLock.request("screen").catch(() => null);
    awake?.addEventListener("release", () => { awake = null; });
  } else if (!need && awake?.release) awake.release();
}

// ------------------------------------------------------------ watching ---

let timer = null, polling = false;
const needed = () => (S.report && !settled(S.report)) || (S.member && (S.duty.onDuty || S.duty.job))
  || S.pending || (S.tab === "ngo" && S.coordinator);

/** Polls while there is something to wait for. */
export function watch(soon = 0) {
  clearTimeout(timer);
  if (needed()) timer = setTimeout(async () => watch(await poll() * 1000), soon);
}

export async function poll() {
  if (polling) return 1;
  polling = true;
  const at = revision, waits = [];
  try {
    if (S.report && !settled(S.report)) {
      try {
        const r = await ask("GET", "/reports/" + S.report.id);
        if (at === revision) set({ report: r });
        waits.push(r.status === "UNFILLED" ? 60 : r.pollAfter);
      } catch (e) {
        if (e.status === 404 && at === revision) newReport();
        else if (!(e instanceof Refused)) throw e;
      }
    }
    // Waiting to be approved, or the server could not be asked when the page opened.
    if (S.pending || (!S.known && (S.member || S.coordinator))) {
      await whoAmI();
      waits.push(S.member ? 1 : 20);
    }
    if (S.tab === "ngo" && S.coordinator && !document.hidden) {
      const org = await ask("GET", "/org?hours=" + S.hours);
      if (at === revision) set({ org, orgAt: Date.now() });
      waits.push(15);
    }
    if (S.member) {
      if (S.duty.onDuty && S.place && (!sentFrom || metres(sentFrom, S.place) > 300)) {
        const p = S.place;
        await ask("POST", "/duty", { onDuty: true, lat: p.lat, lng: p.lng, blankets: S.duty.blankets });
        sentFrom = p;
      }
      const d = await ask("GET", "/duty");
      if (d.offer) d.offer.expiresAt = Date.now() + d.offer.secondsLeft * 1000;
      // While off duty the number on screen is ahead of the server.
      if (at === revision) set({ duty: d.onDuty || d.job ? d : { ...d, blankets: S.duty.blankets }, needsEmail: !!d.needsEmail });
      waits.push(d.pollAfter);
    }
    if (S.notice === "offline") set({ notice: null });
  } catch (e) {
    if (e instanceof Refused) {
      if (e.code === "email_needed") set({ needsEmail: true, org: null });  // the dashboard, until theirs is confirmed
      if (e.code?.startsWith("not_a_")) await whoAmI().catch(() => {});  // removed by the NGO, or no longer coordinating
      return 15;
    }
    set({ notice: "offline" });
    return 8;
  } finally {
    polling = false;
  }
  return Math.min(...waits.filter(w => w > 0), 10);
}

/** On opening the page: pick up whatever was going on before. */
export async function resume() {
  document.addEventListener("visibilitychange", () => { if (!document.hidden) watch(); });
  if ((await navigator.permissions?.query({ name: "geolocation" }).catch(() => null))?.state === "granted") locate();
  await checkPerms();
  if (linkCoord) await act(async () => {
    const org = await ask("POST", "/coordinators", { token: linkCoord });
    save("coord", org.name);
    save("tab", "ngo");
    set({ coordinator: org.name, org, orgAt: Date.now(), tab: "ngo", registering: false });
    tellApp();
  }, "link");
  if (S.joinCode) ask("GET", "/orgs/" + S.joinCode).then(o => set({ joinOrg: o.name }), () => set({ joinCode: "" }));
  if (S.member || S.pending || S.coordinator) await whoAmI().catch(() => {});
  if (S.member) await poll();
  if (S.duty.onDuty) locate();
  watch();
}

export const setLang = lang => { save("lang", lang); set({ lang }); };
