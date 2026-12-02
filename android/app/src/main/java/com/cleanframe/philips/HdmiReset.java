package com.cleanframe.philips;

import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Fixed Philips operation. No shell text, address or setting name comes from the UI. */
final class HdmiReset {
    enum Command {
        IDENTITY("id -u; getprop ro.adb.secure; getprop ro.product.model; getprop ro.build.display.id"),
        SNAPSHOT("settings get global hdmi_control_enabled; settings get global hdmi_system_audio_control_enabled; dumpsys hdmi_control"),
        CEC_OFF("cmd hdmi_control cec_setting set hdmi_cec_enabled 0"),
        CEC_ON("cmd hdmi_control cec_setting set hdmi_cec_enabled 1"),
        SAM_OFF("cmd hdmi_control setsam off"), SAM_ON("cmd hdmi_control setsam on");
        final String shell;
        Command(String shell) { this.shell = shell; }
    }
    interface IO {
        String command(Command command) throws Exception;
        boolean audioConnected();
        long now();
        void sleep(long millis) throws Exception;
        void phase(String phase);
    }
    interface Journal {
        Baseline load() throws Exception;
        void save(Baseline baseline) throws Exception;
        void clear() throws Exception;
    }
    record Baseline(int cec, int sam) {
        Baseline { if ((cec != 0 && cec != 1) || (sam != 0 && sam != 1)) throw new IllegalArgumentException("baseline"); }
    }
    record Snapshot(Baseline baseline, boolean arc, boolean systemAudio, boolean audio, String receiver, int port) {
        boolean ready() { return baseline.cec == 1 && baseline.sam == 1 && arc && systemAudio && audio && !receiver.isEmpty(); }
    }
    static final class Failure extends IOException {
        final String code;
        Failure(String code) { super(code); this.code = code; }
    }
    private final IO io;
    private final Journal journal;
    HdmiReset(IO io, Journal journal) { this.io = io; this.journal = journal; }

    static void validateIdentity(String identity) throws Failure {
        // This backend was traced and tested on this exact Philips firmware only.
        if (!identity.replace("\r", "").trim().equals("2000\n1\nTPM191E\nSTT2.230526.001 release-keys")) throw new Failure("unsupported");
    }
    static Snapshot parse(String raw, boolean audio) throws Failure {
        String[] parts = raw.replace("\r", "").split("\n", 3);
        if (parts.length != 3 || !parts[0].matches("[01]") || !parts[1].matches("[01]")) throw new Failure("state");
        // Ignore the historical CEC log: only the current inventory is evidence.
        String dump = parts[2].split("mCecController:", 2)[0];
        Matcher arc = Pattern.compile("mArcEstablished: (true|false)").matcher(dump);
        Matcher sam = Pattern.compile("mSystemAudioActivated: (true|false)").matcher(dump);
        if (!arc.find() || !sam.find()) throw new Failure("state");
        Matcher receiver = Pattern.compile("logical_address: 0x05 device_type: 5[^\n]*?display_name: ([^\n]*?) power_status: [^\n]*?port_id: ([1-4])(?:\\s|$)").matcher(dump);
        String name = ""; int port = 0;
        if (receiver.find()) { name = receiver.group(1).trim(); if (name.length() > 80) name = name.substring(0, 80); port = Integer.parseInt(receiver.group(2)); }
        return new Snapshot(new Baseline(Integer.parseInt(parts[0]), Integer.parseInt(parts[1])), Boolean.parseBoolean(arc.group(1)), Boolean.parseBoolean(sam.group(1)), audio, name, port);
    }
    Snapshot read() throws Exception { return parse(io.command(Command.SNAPSHOT), io.audioConnected()); }
    Snapshot reset() throws Exception {
        validateIdentity(io.command(Command.IDENTITY));
        if (journal.load() != null) recover();
        Snapshot before = read();
        // Do not turn on a deliberately disabled HDMI output or change its routing preference.
        if (before.baseline.cec != 1 || before.baseline.sam != 1 || before.receiver.isEmpty()) throw new Failure("no-receiver");
        journal.save(before.baseline); // Durable before the first mutation.
        try {
            io.phase("disconnecting"); io.command(Command.CEC_OFF);
            long end = io.now() + 7000;
            Snapshot state;
            do { state = read(); if (!state.arc && !state.audio && state.baseline.cec == 0) break; io.sleep(400); } while (io.now() < end);
            if (state.arc || state.audio || state.baseline.cec != 0) throw new Failure("not-disconnected");
            io.sleep(2000);
            io.phase("reconnecting"); io.command(Command.CEC_ON);
            end = io.now() + 30000;
            do {
                state = read();
                if (state.ready() && state.port == before.port && state.receiver.equals(before.receiver)) return state;
                io.sleep(700);
            } while (io.now() < end);
            throw new Failure("no-audio");
        } finally { recover(); }
    }
    void recover() throws Exception {
        Baseline saved = journal.load();
        if (saved == null) return;
        validateIdentity(io.command(Command.IDENTITY));
        io.phase("restoring");
        // Idempotent and safe after process death or a lost transport. Never clear a failed journal.
        io.command(saved.cec == 1 ? Command.CEC_ON : Command.CEC_OFF);
        Snapshot state = read();
        if (state.baseline.sam != saved.sam) io.command(saved.sam == 1 ? Command.SAM_ON : Command.SAM_OFF);
        state = read();
        if (!state.baseline.equals(saved)) throw new Failure("restore");
        journal.clear();
    }
}
