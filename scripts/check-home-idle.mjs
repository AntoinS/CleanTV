// Actual UI with a simulated native boundary; no TV commands.
import assert from 'node:assert/strict';
import {openPreview} from './browser.mjs';
const preview=await openPreview({publicFonts:true});
const page=await preview.browser.newPage({viewport:{width:1920,height:1080}});
const errors=[];page.on('pageerror',e=>errors.push(e.message));
const resting=()=>page.locator('#stage').evaluate(e=>e.classList.contains('is-home-resting'));
const act=a=>page.evaluate(a=>ShoreQA.activate(a),a);
try{
 await page.clock.install();
 await page.addInitScript(()=>{
  window.CleanFramePreview=true;window.__calls=[];
  window.__hdmi={phase:'checked',authorized:true,supported:true,ready:true,receiver:'Soundbar',port:1,busy:false,simulated:true};
  window.CleanFrameNative={apps:()=>JSON.stringify([{appId:'com.google.android.youtube.tv',name:'YouTube'},{appId:'com.netflix.ninja',name:'Netflix'}]),launchApp:id=>{__calls.push(id);return '{"ok":true}';},home:()=>'{"ok":true}',settings:()=>'{"ok":true}',hdmiAudio:operation=>{if(operation!=='state')__calls.push(operation);return JSON.stringify(__hdmi);}};
 });
 await page.goto(preview.baseURL+'/home/');await page.waitForFunction(()=>ShoreQA.ready());
 assert.equal(await page.evaluate(()=>ShoreQA.state().committed.homeIdleSeconds),30);
 for(const layout of ['list','dock'])for(const bg of ['photo','dark','light']){
  await page.evaluate(({layout,bg})=>{ShoreQA.scene('home');ShoreQA.preferences({layout,bg,homeIdleSeconds:15});},{layout,bg});
  await page.waitForFunction(()=>ShoreQA.ready());
  // Pause with enough headroom for CI, then start the inactivity interval.
  await page.clock.pauseAt(await page.evaluate(()=>Date.now()+10000));
  await page.evaluate(()=>ShoreQA.nav('left'));
  const before=await page.evaluate(()=>({focus:ShoreQA.state().focusAction,calls:__calls.length}));
  await page.clock.fastForward(14000);assert.equal(await resting(),false);
  await page.clock.fastForward(1200);assert.equal(await resting(),true);
  await page.keyboard.press('Enter');assert.equal(await resting(),false);
  assert.deepEqual(await page.evaluate(()=>({focus:ShoreQA.state().focusAction,calls:__calls.length})),before);
  await page.clock.resume();
 }
 console.log('Both layouts rest for photos, light and dark backgrounds; first OK wakes without launching.');
 await page.evaluate(()=>ShoreQA.preferences({homeIdleSeconds:0}));await page.clock.fastForward(700000);assert.equal(await resting(),false);
 await page.evaluate(()=>{ShoreQA.preferences({homeIdleSeconds:15});window.CleanFrameEditorEditing=true;ShoreQA.render();});
 await page.clock.fastForward(16000);assert.equal(await resting(),false);
 await page.evaluate(()=>{window.CleanFrameEditorEditing=false;ShoreQA.editorScene('appearance.rest');});
 for(const seconds of [0,15,30,60,120,300,600]){await act('choice.homeIdleSeconds.'+seconds);assert.equal(await page.evaluate(()=>ShoreQA.state().committed.homeIdleSeconds),seconds);}
 await page.reload();await page.waitForFunction(()=>ShoreQA.ready());assert.equal(await page.evaluate(()=>ShoreQA.state().committed.homeIdleSeconds),600);
 await page.evaluate(()=>{ShoreQA.preferences({layout:'dock',language:'de'});ShoreQA.scene('editor');});
 await act('editor.remove.netflix');await act('editor.add.netflix');
 assert.equal(await page.evaluate(()=>ShoreQA.state().committed.homeIdleSeconds),600);
 console.log('Off, editing guard, all timer values and persistence across reload/app changes verified.');
 for(const height of [720,1080,2160])for(const language of ['de','en']){
  await page.setViewportSize({width:Math.round(height*16/9),height});
  await page.evaluate(language=>{ShoreQA.preferences({language});ShoreQA.scene('settings');},language);
  assert.equal(await page.locator('.settings-group').count(),6);
  assert.ok(await page.locator('.settings-group').last().evaluate(e=>e.getBoundingClientRect().bottom<document.querySelector('.settings-overview-hint').getBoundingClientRect().top));
  await act('settings.group.sound');await act('group.hdmi');
  assert.equal(await page.locator('[data-action="hdmi.reset"]').getAttribute('aria-disabled'),'false');
  const count=await page.evaluate(()=>__calls.filter(x=>x==='reset').length);
  await act('hdmi.reset');await page.keyboard.press('Escape');
  assert.equal(await page.evaluate(()=>__calls.filter(x=>x==='reset').length),count);
  await act('hdmi.reset');await page.keyboard.press('ArrowRight');await page.keyboard.press('Enter');
  assert.equal(await page.evaluate(()=>__calls.filter(x=>x==='reset').length),count+1);
 }
 await page.evaluate(()=>{__hdmi.simulated=false;__hdmi.receiver='<img src=x onerror=alert(1)>';window.dispatchEvent(new CustomEvent('cleanframe:hdmi-audio',{detail:__hdmi}));});
 assert.equal(await page.locator('#setting-hdmi-actions img').count(),0);
 assert.match(await page.locator('#setting-hdmi-actions').textContent(),/<img src=x/);
 await page.evaluate(()=>{__hdmi.busy=true;__hdmi.phase='reconnecting';window.dispatchEvent(new CustomEvent('cleanframe:hdmi-audio',{detail:__hdmi}));});
 assert.equal(await page.locator('[data-action="hdmi.reset"]').getAttribute('aria-disabled'),'true');
 assert.deepEqual(errors,[]);
 console.log('HDMI confirmation, cancellation, busy state and six Settings cards checked in both languages at 720p/1080p/4K.');
}finally{await preview.close();}
