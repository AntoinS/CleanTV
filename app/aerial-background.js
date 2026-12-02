/* One silent video, shared by Home and its small settings preview. */
(function () {
  'use strict';
  var video, current = '', timer = 0, retryTimer = 0, preview = false, endedPreview = false;
  var state = { status: 'idle' };
  function notify() { window.dispatchEvent(new window.CustomEvent('cleanframe:aerial')); }
  function reset() {
    clearTimeout(timer); clearTimeout(retryTimer); timer = 0; retryTimer = 0; current = ''; endedPreview = false;
    if (video) { video.pause(); video.removeAttribute('src'); video.load(); video.hidden = true; }
    document.documentElement.classList.remove('aerial-playing');
  }
  function create() {
    if (video) return;
    video = document.createElement('video'); video.id = 'aerialVideo'; video.className = 'aerial-video';
    video.muted = true; video.defaultMuted = true; video.loop = true; video.playsInline = true; video.preload = 'auto';
    video.setAttribute('aria-hidden', 'true'); video.setAttribute('disablepictureinpicture', '');
    document.getElementById('bg').insertBefore(video, document.getElementById('photo').nextSibling);
    video.addEventListener('playing', function () {
      video.hidden = false; clearTimeout(retryTimer); retryTimer = 0; state.status = 'playing'; document.documentElement.classList.add('aerial-playing'); notify();
      if (preview && !timer) timer = setTimeout(function () { endedPreview = true; video.pause(); }, 12000);
    });
    video.addEventListener('error', function () {
      video.hidden = true; state.status = 'error'; document.documentElement.classList.remove('aerial-playing'); notify();
      clearTimeout(retryTimer);
      retryTimer = setTimeout(function () { if (!current || document.hidden) return; video.load(); video.play().catch(function () {}); }, 15000);
    });
    video.addEventListener('waiting', function () { state.status = 'buffering'; notify(); });
  }
  window.CleanFrameAerial = {
    sync: function (wall, visible, isPreview) {
      if (!wall || !wall.video || !visible || document.hidden) { if (current) reset(); return; }
      create();
      if (wall.id !== current) {
        reset(); current = wall.id; preview = isPreview; state.status = 'loading';
        video.poster = wall.preview ? window.CleanFrameAerial.thumbnail(wall) : '';
        video.src = wall.video; video.hidden = false;
        video.play().catch(function () { state.status = 'error'; notify(); });
      } else if (preview && !isPreview) {
        preview = false; clearTimeout(timer); timer = 0; endedPreview = false;
        video.play().catch(function () { state.status = 'error'; notify(); });
      } else if (!preview && isPreview) { preview = true; timer = setTimeout(function () { endedPreview = true; video.pause(); }, 12000); }
    },
    state: function () { return state; },
    thumbnail: function (wall) { return wall.preview || 'assets/icons/appletv.svg'; },
    pausedPreview: function () { return endedPreview; }
  };
  document.addEventListener('visibilitychange', function () { if (document.hidden) reset(); });
}());
