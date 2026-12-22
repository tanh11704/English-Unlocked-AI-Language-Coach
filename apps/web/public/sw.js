// Service worker của English Unlocked.
// Chỉ cache asset tĩnh có hash (/_next/static, /icons). Không bao giờ đụng tới /bff,
// trang HTML (nội dung gắn với phiên đăng nhập), request khác origin hay method khác GET.
const CACHE_PREFIX = "eu-static-";
const CACHE = `${CACHE_PREFIX}v1`;

self.addEventListener("install", () => {
  self.skipWaiting();
});

self.addEventListener("activate", (event) => {
  event.waitUntil(
    caches
      .keys()
      .then((keys) => Promise.all(keys.filter((k) => k.startsWith(CACHE_PREFIX) && k !== CACHE).map((k) => caches.delete(k))))
      .then(() => self.clients.claim()),
  );
});

function isStaticAsset(request) {
  if (request.method !== "GET") return false;
  const url = new URL(request.url);
  if (url.origin !== self.location.origin) return false;
  return url.pathname.startsWith("/_next/static/") || url.pathname.startsWith("/icons/");
}

async function cacheFirst(request) {
  const cache = await caches.open(CACHE);
  const cached = await cache.match(request);
  if (cached) return cached;
  const response = await fetch(request);
  if (response.ok) await cache.put(request, response.clone());
  return response;
}

self.addEventListener("fetch", (event) => {
  if (!isStaticAsset(event.request)) return;
  event.respondWith(cacheFirst(event.request));
});
