/* Local wall-clock phases; no location, network or image processing is required. */
(function () {
  'use strict';
  window.CleanFrameWallpaperTime = {
    resolve: function (wall, date) {
      var result = {}, frames = wall.frames, frame, i, minute;
      Object.keys(wall).forEach(function (key) { result[key] = wall[key]; });
      if (!frames || !frames.length) return result;
      date = date || new Date(); minute = date.getHours() * 60 + date.getMinutes();
      frame = frames[frames.length - 1];
      for (i = 0; i < frames.length; i++) if (frames[i].minute <= minute) frame = frames[i];
      Object.keys(frame).forEach(function (key) { result[key] = frame[key]; });
      return result;
    }
  };
}());
