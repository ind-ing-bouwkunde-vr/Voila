// De planner is verhuisd: ruim alleen de oude caches van dit adres op en stop.
self.addEventListener('install',()=>self.skipWaiting());
self.addEventListener('activate',e=>e.waitUntil(Promise.all(['planner-v1','planner-v2','planner-v2b'].map(x=>caches.delete(x))).then(()=>self.registration.unregister())));
