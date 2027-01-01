// Laat de planner ook zonder internet starten. Raakt alleen eigen caches aan, die van Voilà blijven staan.
const CACHE='planner-v2b',FB='https://www.gstatic.com/firebasejs/10.12.2/firebase-';
const SHELL=['./','./index.html','./web.js','../config.js','./manifest.webmanifest','./icon-192.png'];
self.addEventListener('install',e=>e.waitUntil(caches.open(CACHE).then(async c=>{await c.addAll(SHELL);await Promise.allSettled(['app','auth','firestore'].map(x=>c.add(FB+x+'.js')))}).then(()=>self.skipWaiting())));
self.addEventListener('activate',e=>e.waitUntil(caches.keys().then(k=>Promise.all(k.filter(x=>x.startsWith('planner-')&&x!==CACHE).map(x=>caches.delete(x)))).then(()=>self.clients.claim())));
self.addEventListener('fetch',e=>{
  if(e.request.method!=='GET')return;
  const u=new URL(e.request.url),bewaar=r=>{if(r.ok){const k=r.clone();caches.open(CACHE).then(c=>c.put(e.request,k))}return r};
  if(u.origin===location.origin)return e.respondWith(fetch(e.request.url,{cache:'no-cache'}).then(bewaar).catch(()=>caches.match(e.request,{ignoreSearch:true}).then(r=>r||caches.match('./index.html'))));
  if(['www.gstatic.com','fonts.googleapis.com','fonts.gstatic.com'].includes(u.hostname))e.respondWith(caches.match(e.request).then(r=>r||fetch(e.request).then(bewaar)));
});
