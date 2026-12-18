// Only here so a request for help can show as a notification; nothing is stored.
addEventListener("install", () => skipWaiting());
addEventListener("activate", e => e.waitUntil(clients.claim()));
addEventListener("notificationclick", e => {
  e.notification.close();
  e.waitUntil(clients.matchAll({ type: "window" }).then(open => open.length ? open[0].focus() : clients.openWindow("./")));
});
