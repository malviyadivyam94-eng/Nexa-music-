// NEXA MUSIC — Lightweight App-Shell Service Worker
// Caches static shell assets while bypassing Firebase Auth, Firestore, Firebase Storage, and byte-range audio streams.

const CACHE_NAME = 'nexa-music-shell-v2';
const APP_SHELL_URLS = [
  '/',
  '/manifest.json'
];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME).then((cache) => cache.addAll(APP_SHELL_URLS))
  );
  self.skipWaiting();
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(
        keys
          .filter((key) => key !== CACHE_NAME)
          .map((oldKey) => caches.delete(oldKey))
      )
    )
  );
  self.clients.claim();
});

self.addEventListener('fetch', (event) => {
  const { request } = event;
  if (request.method !== 'GET') return;

  const url = new URL(request.url);

  // Never cache Firebase Auth, Firestore, Firebase Storage media streams, or byte-range audio requests
  if (
    url.hostname.includes('googleapis.com') ||
    url.hostname.includes('firebasestorage.app') ||
    url.hostname.includes('firebaseio.com') ||
    url.pathname.startsWith('/__/auth/') ||
    request.headers.has('range') ||
    request.headers.has('authorization')
  ) {
    return;
  }

  // Network-first for HTML navigation requests with offline shell fallback
  if (request.mode === 'navigate') {
    event.respondWith(
      fetch(request)
        .then((response) => {
          const copy = response.clone();
          caches.open(CACHE_NAME).then((cache) => cache.put(request, copy));
          return response;
        })
        .catch(() => caches.match('/') || Response.error())
    );
    return;
  }

  // Cache-first for static app-shell assets (JS/CSS/icons/fonts)
  if (url.origin === self.location.origin) {
    event.respondWith(
      caches.match(request).then((cached) => {
        if (cached) return cached;
        return fetch(request).then((response) => {
          if (response.ok && response.type === 'basic') {
            const copy = response.clone();
            caches.open(CACHE_NAME).then((cache) => cache.put(request, copy));
          }
          return response;
        });
      })
    );
  }
});
