let pending;
let attempt = 0;

// One deadline includes the bootstrap callback and both dynamically imported libraries.
export function loadMapLibraries(key, timeoutMs = 12000) {
  if (pending) return pending;
  let script, timer;
  const callback = 'campusMapReady' + (++attempt);
  const load = new Promise((resolve, reject) => {
    const fail = () => reject(new Error('Map unavailable'));
    timer = setTimeout(fail, timeoutMs);
    window.gm_authFailure = () => {
      pending = undefined;
      fail();
      window.dispatchEvent(new Event('campus-map-error'));
    };
    const imports = async () => {
      try {
        const maps = window.google.maps;
        resolve(await Promise.all([maps.importLibrary('maps'), maps.importLibrary('marker')]));
      } catch { fail(); }
    };
    if (window.google?.maps?.importLibrary) { imports(); return; }
    script = document.createElement('script');
    window[callback] = imports;
    script.async = true;
    script.onerror = fail;
    script.src = 'https://maps.googleapis.com/maps/api/js?' +
      new URLSearchParams({key, loading:'async', callback, v:'weekly'});
    document.head.appendChild(script);
  });
  pending = load.catch(error => {
    script?.remove();
    pending = undefined;
    throw error;
  }).finally(() => {
    clearTimeout(timer);
    delete window[callback];
    if (script) script.onerror = null;
  });
  return pending;
}
