package com.cleanframe.philips;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.IBinder;

/** Exists only for the bounded connection/reset operation; no persistent watchdog. */
public final class HdmiAudioService extends Service {
    @Override public void onCreate() {
        super.onCreate();
        NotificationManager notifications = getSystemService(NotificationManager.class);
        notifications.createNotificationChannel(new NotificationChannel("hdmi-audio", "HDMI audio", NotificationManager.IMPORTANCE_LOW));
        startForeground(781, new Notification.Builder(this, "hdmi-audio").setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
                .setContentTitle("CleanTV · HDMI").setContentText(getString(R.string.hdmi_working)).setOngoing(true).build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
    }
    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String operation = intent == null ? null : intent.getStringExtra("operation");
        if (operation == null || !operation.matches("authorize|refresh|reset")) { stopSelf(startId); return START_NOT_STICKY; }
        HdmiAudio.get(this).execute(operation, () -> { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(startId); });
        return START_NOT_STICKY;
    }
    @Override public IBinder onBind(Intent intent) { return null; }
}
