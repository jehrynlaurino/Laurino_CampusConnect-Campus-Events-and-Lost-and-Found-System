import test from 'node:test';
import assert from 'node:assert/strict';
import {loadMapLibraries} from '../src/campus/mapLoader.js';

test('script errors and stalled imports settle and a later mount can retry', async () => {
  let script;
  globalThis.window = new EventTarget();
  globalThis.document = {
    createElement: () => ({remove() { this.removed=true; }}),
    head: {appendChild(element) { script=element; }}
  };
  try {
    const first=loadMapLibraries('fixture',100);
    script.onerror();
    await assert.rejects(first,/Map unavailable/);
    assert.equal(script.removed,true);
    window.google={maps:{importLibrary:()=>new Promise(()=>{})}};
    await assert.rejects(loadMapLibraries('fixture',15),/Map unavailable/);
    window.google.maps.importLibrary=async name=>({name});
    assert.deepEqual(await loadMapLibraries('fixture',100),[{name:'maps'},{name:'marker'}]);
  } finally {
    delete globalThis.document;
    delete globalThis.window;
  }
});
