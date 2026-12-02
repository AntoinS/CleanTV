package com.cleanframe.philips;

import android.content.Context;
import android.os.Build;
import io.github.muntashirakon.adb.AdbConnection;
import io.github.muntashirakon.adb.AdbStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Loopback only. No shell bridge, discovery, network listener or externally supplied command. */
final class HdmiAdb implements AutoCloseable {
    private final AdbConnection connection;
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor();
    HdmiAdb(Context context, boolean authorize) throws Exception {
        HdmiAdbKey.Identity identity = HdmiAdbKey.load(context);
        connection = new AdbConnection.Builder("127.0.0.1", 5555).setApi(Build.VERSION.SDK_INT)
                .setDeviceName("CleanTV HDMI").setPrivateKey(identity.key()).setCertificate(identity.certificate()).build();
        try {
            if (!connection.connect(authorize ? 45000 : 4000, TimeUnit.MILLISECONDS, !authorize)) throw new HdmiReset.Failure("authorization");
        } catch (Exception failure) { close(); throw failure; }
    }
    String command(HdmiReset.Command command) throws Exception {
        var timeout = timer.schedule(() -> { try { connection.close(); } catch (Exception ignored) {} }, 6, TimeUnit.SECONDS);
        // The library can report a clean peer close as IOException. A fixed completion
        // marker also distinguishes successful execution from truncated/closed output.
        try (AdbStream stream = connection.open("shell:" + command.shell + "; printf '\\n__CLEANTV_DONE:%s\\n' \"$?\""); InputStream in = stream.openInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096]; int size;
            while ((size = in.read(buffer)) != -1) {
                if (out.size() + size > 524288) throw new HdmiReset.Failure("state");
                out.write(buffer, 0, size);
                String value = new String(out.toByteArray(), StandardCharsets.UTF_8).replace("\r", "");
                int marker = value.lastIndexOf("\n__CLEANTV_DONE:");
                if (marker >= 0 && value.endsWith("\n")) {
                    if (!value.substring(marker).equals("\n__CLEANTV_DONE:0\n")) throw new HdmiReset.Failure("command");
                    return value.substring(0, marker);
                }
            }
            throw new HdmiReset.Failure("connection");
        } finally { timeout.cancel(false); }
    }
    public void close() { try { connection.close(); } catch (Exception ignored) {} finally { timer.shutdownNow(); } }
}
