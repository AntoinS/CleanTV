package com.cleanframe.philips;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.SystemClock;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import org.json.JSONObject;

/** Process-owned state: leaving Settings never cancels restoration. */
final class HdmiAudio {
    private static HdmiAudio instance;
    static synchronized HdmiAudio get(Context context) {
        if (instance == null) instance = new HdmiAudio(context.getApplicationContext());
        return instance;
    }
    private final Context context;
    private final SharedPreferences storage;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private volatile Runnable listener;
    private boolean busy, authorized, supported;
    private String phase = "unchecked", error = "";
    private HdmiReset.Snapshot snapshot;
    private final HdmiReset.Journal journal;
    private HdmiAudio(Context context) {
        this.context = context;
        storage = context.getSharedPreferences("hdmi-audio", Context.MODE_PRIVATE);
        authorized = storage.getBoolean("authorized", false);
        supported = android.os.Build.MODEL.equals("TPM191E") && android.os.Build.DISPLAY.equals("STT2.230526.001 release-keys");
        journal = new HdmiReset.Journal() {
            public HdmiReset.Baseline load() throws Exception {
                String value = storage.getString("recovery", "");
                if (value.isEmpty()) return null;
                JSONObject data = new JSONObject(value);
                return new HdmiReset.Baseline(data.getInt("cec"), data.getInt("sam"));
            }
            public void save(HdmiReset.Baseline baseline) throws Exception {
                if (!storage.edit().putString("recovery", new JSONObject().put("cec", baseline.cec()).put("sam", baseline.sam()).toString()).commit()) throw new HdmiReset.Failure("journal");
            }
            public void clear() throws Exception { if (!storage.edit().remove("recovery").commit()) throw new HdmiReset.Failure("journal"); }
        };
    }
    void observe(Runnable listener) { this.listener = listener; }
    void recoverPending() { if (storage.contains("recovery")) request("refresh"); }
    private void changed() { Runnable callback = listener; if (callback != null) callback.run(); }
    synchronized String state() {
        try {
            JSONObject data = new JSONObject().put("busy", busy).put("phase", phase).put("error", error)
                    .put("authorized", authorized).put("supported", supported).put("recoveryPending", storage.contains("recovery"));
            if (snapshot != null) data.put("receiver", snapshot.receiver()).put("port", snapshot.port())
                    .put("arc", snapshot.arc()).put("audio", snapshot.audio()).put("ready", snapshot.ready());
            return data.toString();
        } catch (Exception ignored) { return "{\"error\":\"state\"}"; }
    }
    synchronized String request(String operation) {
        if ("state".equals(operation)) return state();
        if (!"authorize".equals(operation) && !"refresh".equals(operation) && !"reset".equals(operation)) return "{\"error\":\"operation\"}";
        if (busy) return state();
        if (!supported) { error = "unsupported"; return state(); }
        if (!authorized && !"authorize".equals(operation)) { phase = "authorization"; return state(); }
        busy = true; error = ""; phase = "authorize".equals(operation) ? "authorization" : "checking";
        try { context.startForegroundService(new Intent(context, HdmiAudioService.class).putExtra("operation", operation)); }
        catch (RuntimeException failure) { busy = false; error = "start"; }
        changed(); return state();
    }
    void execute(String operation, Runnable finished) {
        worker.execute(() -> {
            HdmiAdb adb = null;
            try {
                adb = new HdmiAdb(context, "authorize".equals(operation));
                HdmiReset reset = engine(adb);
                HdmiReset.validateIdentity(adb.command(HdmiReset.Command.IDENTITY));
                synchronized (this) { authorized = true; }
                storage.edit().putBoolean("authorized", true).apply();
                reset.recover();
                HdmiReset.Snapshot result = "reset".equals(operation) ? reset.reset() : reset.read();
                synchronized (this) { snapshot = result; phase = "reset".equals(operation) ? "complete" : "checked"; }
            } catch (Exception failure) {
                synchronized (this) { error = failure instanceof HdmiReset.Failure ? ((HdmiReset.Failure) failure).code : adb == null ? "authorization" : "connection"; }
                // One fresh connection can restore after a transport timeout. Never repeat the reset.
                if (storage.contains("recovery")) {
                    if (adb != null) { adb.close(); adb = null; }
                    try (HdmiAdb recovery = new HdmiAdb(context, false)) { HdmiReset reset = engine(recovery); reset.recover(); synchronized (this) { snapshot = reset.read(); } }
                    catch (Exception ignored) { synchronized (this) { error = "restore"; } }
                }
            } finally {
                if (adb != null) adb.close();
                synchronized (this) { busy = false; if (!error.isEmpty()) phase = "failed"; }
                changed(); finished.run();
            }
        });
    }
    private HdmiReset engine(HdmiAdb connection) {
        return new HdmiReset(new HdmiReset.IO() {
            public String command(HdmiReset.Command command) throws Exception { return connection.command(command); }
            public boolean audioConnected() {
                for (AudioDeviceInfo device : context.getSystemService(AudioManager.class).getDevices(AudioManager.GET_DEVICES_OUTPUTS))
                    if (device.getType() == AudioDeviceInfo.TYPE_HDMI_ARC || device.getType() == AudioDeviceInfo.TYPE_HDMI_EARC) return true;
                return false;
            }
            public long now() { return SystemClock.elapsedRealtime(); }
            public void sleep(long millis) throws InterruptedException { Thread.sleep(millis); }
            public void phase(String value) { synchronized (HdmiAudio.this) { phase = value; } changed(); }
        }, journal);
    }
}
