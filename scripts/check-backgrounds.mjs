import assert from 'node:assert/strict';
import {readFileSync,mkdirSync} from 'node:fs';
import {openPreview,root} from './browser.mjs';
const preview=await openPreview({publicFonts:true});
const page=await preview.browser.newPage({viewport:{width:1920,height:1080},timezoneId:'Europe/Berlin'});
const errors=[];page.on('pageerror',e=>errors.push(e.message));
const ready=()=>page.waitForFunction(()=>window.ShoreQA?.ready());
const state=()=>page.evaluate(()=>ShoreQA.state());
const act=action=>page.evaluate(action=>ShoreQA.activate(action),action);
// Time-of-day tests deliberately disable inactivity; check-home-idle covers rest mode.
const seed={homeIdleSeconds:0,bg:'photo',wall:'daily',layout:'dock',home:['youtube','netflix'],apps:'icons',font:'manrope',controls:'both',focus:'glass',material:'frost',mode:'60',language:'de'};
const personal=[{id:'daily',name:'Daily test',tone:'dark',ut:{tr:'light',br:'light'},thumb:'assets/wallpapers/summit-thumb.jpg',frames:[{minute:0,asset:'assets/wallpapers/night'},{minute:360,asset:'assets/wallpapers/summit'},{minute:1080,asset:'assets/wallpapers/cove'}]}];
// Use real bundled materials under the synthetic frame's asset prefix.
await page.route('**/assets/wallpapers/*-field-*.jpg',route=>route.fulfill({path:root+'app/assets/materials/'+new URL(route.request().url()).pathname.split('/').pop(),contentType:'image/jpeg'}));
await page.route('**/assets/wallpapers/*-study-soft.jpg',route=>route.fulfill({path:root+'app/assets/materials/'+new URL(route.request().url()).pathname.split('/').pop(),contentType:'image/jpeg'}));
await page.route('**/assets/personal-wallpapers.js',route=>route.fulfill({body:'window.CleanFramePersonalWallpapers='+JSON.stringify(personal)+';',contentType:'text/javascript'}));
let mediaRequests=0;
await page.route('https://sylvan.apple.com/**',route=>{mediaRequests++;return route.fulfill({path:root+(route.request().url().includes('thumbnail')?'app/assets/wallpapers/summit-thumb.jpg':'scripts/fixtures/aerial-test.webm'),contentType:route.request().url().includes('thumbnail')?'image/jpeg':'video/webm'});});
await page.addInitScript(seed=>{window.CleanFramePreview=true;if(!localStorage.getItem('cleanframe.home.v1'))localStorage.setItem('cleanframe.home.v1',JSON.stringify(seed));window.setHidden=value=>{Object.defineProperty(document,'hidden',{configurable:true,value});document.dispatchEvent(new Event('visibilitychange'));};},seed);
try {
 await page.clock.install({time:new Date('2026-12-02T04:59:30Z')});
 await page.goto(preview.baseURL+'/home/');await ready();
 assert.equal(await page.locator('.clock').textContent(),'05:59');
 assert.match(await page.locator('#photo').getAttribute('src'),/night.jpg$/);
 const focus=(await state()).focusAction,writes=(await state()).writes;
 await page.clock.fastForward(31000);await page.waitForFunction(()=>document.getElementById('photo').src.endsWith('summit.jpg'));
 assert.equal(await page.locator('.clock').textContent(),'06:00');assert.equal((await state()).focusAction,focus);assert.equal((await state()).writes,writes);
 assert.equal((await state()).rotation.active,false);
 await page.clock.setSystemTime(new Date('2026-12-02T17:00:00Z'));await page.evaluate(()=>window.dispatchEvent(new Event('focus')));await page.waitForFunction(()=>document.getElementById('photo').src.endsWith('cove.jpg'));
 assert.equal(await page.locator('.clock').textContent(),'18:00');
 await page.evaluate(()=>setHidden(true));await page.clock.setSystemTime(new Date('2026-12-02T23:00:00Z'));await page.evaluate(()=>setHidden(false));await page.waitForFunction(()=>document.getElementById('photo').src.endsWith('night.jpg'));
 assert.equal(await page.locator('.clock').textContent(),'00:00');assert.equal((await state()).wall,'daily');
 await page.reload();await ready();assert.equal((await state()).wall,'daily');
 console.log('Clock: 00:00/06:00/18:00; dynamic phases, midnight, hidden return, persistence, no focus reset or preference writes.');
 await page.evaluate(()=>ShoreQA.editorScene('appearance.background'));
 await act('background.aerial');await page.waitForFunction(()=>document.getElementById('aerialVideo')?.currentTime>0);
 assert.equal(await page.locator('.wallpaper-choice').count(),139);assert.equal((await state()).wall,'daily');
 const first=(await state()).wallpaperPicker.candidate;
 await page.clock.fastForward(12500);assert.equal(await page.locator('#aerialVideo').evaluate(v=>v.paused),true);
 await page.keyboard.press('Escape');await ready();assert.equal((await state()).wall,'daily');assert.equal(await page.locator('#aerialVideo').getAttribute('src'),null);
 await act('background.aerial');await page.waitForTimeout(300);await page.keyboard.press('Enter');await ready();assert.equal((await state()).wall,first);
 await page.evaluate(()=>ShoreQA.scene('home'));await page.waitForFunction(()=>!document.getElementById('aerialVideo').paused);
 assert.equal(await page.locator('#aerialVideo').evaluate(v=>v.muted),true);
 await page.waitForFunction(()=>CleanFrameAerial.state().status==='playing');
 assert.equal(await page.locator('.dock .mat').evaluate(el=>getComputedStyle(el).visibility),'hidden');
 assert.equal(await page.locator('.dock .plate').evaluate(el=>getComputedStyle(el).visibility),'visible');
 await page.evaluate(()=>setHidden(true));assert.equal(await page.locator('#aerialVideo').getAttribute('src'),null);
 await page.evaluate(()=>setHidden(false));await page.waitForFunction(()=>!document.getElementById('aerialVideo').paused);
 assert.ok(mediaRequests>0);await page.evaluate(()=>ShoreQA.look({bg:'dark'}));await ready();assert.equal(await page.locator('#aerialVideo').getAttribute('src'),null);
 console.log('Aerial gallery: all 139 entries; preview timeout/cancel/apply; silent Home playback; stop while hidden/flat.');
 await page.unroute('https://sylvan.apple.com/**');await page.route('https://sylvan.apple.com/**',route=>route.abort());
 await page.evaluate(()=>ShoreQA.look({bg:'photo'}));await page.waitForFunction(()=>CleanFrameAerial.state().status==='error');
 assert.equal((await state()).wall,first);
 assert.equal(await page.locator('#photo').isVisible(),true);assert.equal(await page.locator('#aerialVideo').isVisible(),false);
 await page.unroute('https://sylvan.apple.com/**');await page.route('https://sylvan.apple.com/**',r=>r.fulfill({path:root+(r.request().url().includes('thumbnail')?'app/assets/wallpapers/summit-thumb.jpg':'scripts/fixtures/aerial-test.webm'),contentType:r.request().url().includes('thumbnail')?'image/jpeg':'video/webm'}));
 await page.clock.fastForward(15500);await page.waitForFunction(()=>CleanFrameAerial.state().status==='playing');
 assert.equal(await page.locator('#aerialVideo').isVisible(),true);
 console.log('Failed video falls back visibly, preserves focus and reconnects automatically.');
 await page.evaluate(()=>ShoreQA.look({wall:'daily'}));await ready();
 mkdirSync(root+'.local/dynamic-wallpaper/screenshots',{recursive:true});
 for(const width of [1280,1920,3840])for(const layout of ['list','dock'])for(const language of ['de','en']){
  await page.setViewportSize({width,height:width*9/16});await page.evaluate(({layout,language})=>{ShoreQA.preferences({layout,language});},{layout,language});await ready();
  assert.equal((await page.evaluate(()=>ShoreQA.where())).focusCount,1);
  await page.screenshot({path:root+`.local/dynamic-wallpaper/screenshots/${layout}-${width}-${language}.png`});
 }
 assert.deepEqual(errors,[]);console.log('Both layouts/languages at 720p, 1080p and 4K.');
} finally {await preview.close();}
