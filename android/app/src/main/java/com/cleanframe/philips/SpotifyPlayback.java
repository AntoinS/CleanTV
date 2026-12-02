package com.cleanframe.philips;

import org.json.JSONObject;

/** Spotify's current device and disallow flags determine every transport request. */
final class SpotifyPlayback {
    /** Normalize account playback independently of the TV app's media session. */
    static JSONObject media(JSONObject playback) throws org.json.JSONException {
        JSONObject item = playback.optJSONObject("item"), result = new JSONObject();
        boolean playing = item != null && playback.optBoolean("is_playing");
        String title = item == null ? "" : item.optString("name"), artist = "", art = "";
        if (item != null) {
            org.json.JSONArray artists = item.optJSONArray("artists");
            if (artists != null) for (int i = 0; i < artists.length(); i++) {
                JSONObject entry = artists.optJSONObject(i);
                if (entry != null) artist += (artist.isEmpty() ? "" : ", ") + entry.optString("name");
            }
            JSONObject album = item.optJSONObject("album"), show = item.optJSONObject("show");
            if (artist.isEmpty() && show != null) artist = show.optString("publisher");
            org.json.JSONArray images = album == null ? item.optJSONArray("images") : album.optJSONArray("images");
            if (images != null) for (int i = 0; i < images.length(); i++) {
                JSONObject image = images.optJSONObject(i);
                if (image != null && (art.isEmpty() || image.optInt("width") >= 256)) art = image.optString("url");
            }
        }
        long duration = item == null ? 0 : Math.max(0, item.optLong("duration_ms"));
        long position = Math.max(0, playback.optLong("progress_ms"));
        JSONObject actions = new JSONObject();
        for (String command : new String[]{"previous", "toggle", "next"}) actions.put(command, allowed(playback, command));
        return result.put("status", title.isEmpty() ? "idle" : playing ? "playing" : "paused")
                .put("title", title).put("artist", artist).put("duration", duration)
                .put("position", duration > 0 ? Math.min(position, duration) : position).put("speed", playing ? 1 : 0)
                .put("mediaId", item == null ? "" : item.optString("id")).put("artUrl", art).put("actions", actions);
    }

    static void apply(JSONObject target, JSONObject media) throws org.json.JSONException {
        for (String key : new String[]{"status", "title", "artist", "duration", "position", "speed", "actions"}) target.put(key, media.get(key));
    }

    static String device(JSONObject playback) {
        JSONObject device = playback.optJSONObject("device");
        if (device == null || device.isNull("id") || !device.optBoolean("is_active") || device.optBoolean("is_restricted")) return "";
        return device.optString("id");
    }

    static boolean allowed(JSONObject playback, String command) {
        if (device(playback).isEmpty() || playback.isNull("item")) return false;
        String action = "previous".equals(command) ? "skipping_prev" : "next".equals(command) ? "skipping_next"
                : "toggle".equals(command) ? playback.optBoolean("is_playing") ? "pausing" : "resuming" : "";
        JSONObject actions = playback.optJSONObject("actions");
        JSONObject disallows = actions == null ? null : actions.optJSONObject("disallows");
        return !action.isEmpty() && (disallows == null || !disallows.optBoolean(action));
    }

    static String endpoint(JSONObject playback, String command) {
        if (!allowed(playback, command)) return "";
        if ("previous".equals(command)) return "previous";
        if ("next".equals(command)) return "next";
        return playback.optBoolean("is_playing") ? "pause" : "play";
    }
}
