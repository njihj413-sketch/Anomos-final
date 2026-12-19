const V='anomos-1.0.5';
const ASSETS=['./','index.html','manifest.webmanifest','icon-192.png','icon-512.png'];

self.addEventListener('install',e=>{
  e.waitUntil(caches.open(V).then(c=>c.addAll(ASSETS)));
});
self.addEventListener('activate',e=>{
  e.waitUntil(caches.keys().then(k=>Promise.all(k.filter(x=>x!==V).map(x=>caches.delete(x)))).then(()=>self.clients.claim()));
});
self.addEventListener('message',e=>{ if(e.data==='SKIP_WAITING')self.skipWaiting(); });

self.addEventListener('fetch',e=>{
  const r=e.request;
  if(r.method!=='GET')return;
  const url=new URL(r.url),same=url.origin===location.origin;
  const isFont=/fonts\.(googleapis|gstatic)\.com$/.test(url.hostname);
  if(!same&&!isFont)return;
  const fresh=same&&(r.mode==='navigate'||/(\/|index\.html|version\.json|manifest\.webmanifest)$/.test(url.pathname));
  if(fresh){
    // Шинэ хувилбарыг эхлээд сүлжээнээс авна. Холболтгүй бол хадгалснаас.
    e.respondWith(fetch(r,{cache:'no-store'}).then(res=>{
      if(res.ok&&!url.pathname.endsWith('version.json')){const cp=res.clone();caches.open(V).then(c=>c.put(r,cp))}
      return res;
    }).catch(()=>caches.match(r).then(h=>h||caches.match('index.html'))));
    return;
  }
  e.respondWith(caches.match(r).then(hit=>hit||fetch(r).then(res=>{
    if(res.ok){const cp=res.clone();caches.open(V).then(c=>c.put(r,cp))}
    return res;
  })));
});

self.addEventListener('notificationclick',e=>{
  e.notification.close();
  e.waitUntil(clients.matchAll({type:'window',includeUncontrolled:true}).then(l=>l.length?l[0].focus():clients.openWindow('./')));
});
