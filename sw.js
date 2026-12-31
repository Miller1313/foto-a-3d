// Permite usar varios núcleos del teléfono y guarda la IA para no descargarla de nuevo
const CACHE='foto3d-ia-1';
self.addEventListener('install',()=>self.skipWaiting());
self.addEventListener('activate',e=>e.waitUntil(self.clients.claim()));
self.addEventListener('fetch',e=>{
  const r=e.request;if(r.method!='GET'||(r.cache=='only-if-cached'&&r.mode!='same-origin'))return;
  const mine=new URL(r.url).origin==location.origin;
  e.respondWith((async()=>{
    const big=mine&&/\/ia\//.test(r.url),c=big?await caches.open(CACHE):null;
    let q=c&&await c.match(r.url);
    if(!q){q=await fetch(r);if(c&&q.ok&&q.status==200)e.waitUntil(c.put(r.url,q.clone()).catch(()=>{}))}
    if(!mine||!q.status)return q;
    const h=new Headers(q.headers);h.set('Cross-Origin-Embedder-Policy','credentialless');h.set('Cross-Origin-Opener-Policy','same-origin');h.set('Cross-Origin-Resource-Policy','same-origin');
    return new Response(q.body,{status:q.status,statusText:q.statusText,headers:h})})())});
