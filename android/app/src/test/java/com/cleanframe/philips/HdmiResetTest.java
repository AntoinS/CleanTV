package com.cleanframe.philips;

import org.junit.Test;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

public final class HdmiResetTest {
    static final String ID = "2000\n1\nTPM191E\nSTT2.230526.001 release-keys\n";
    static String dump(int cec, int sam, boolean arc, boolean receiver) {
        return cec + "\n" + sam + "\nmSystemAudioActivated: " + (arc && sam == 1) + "\nmArcEstablished: " + arc + "\nmDeviceInfos:\n"
                + (receiver ? "CEC: logical_address: 0x05 device_type: 5 display_name: Test Soundbar power_status: 0 physical_address: 0x1000 port_id: 1\n" : "")
                + "mCecController:\nCEC message history:\n";
    }
    static class Fake implements HdmiReset.IO, HdmiReset.Journal {
        int cec = 1, sam = 1, reads; long time; boolean arc = true, receiver = true, stuck, noReconnect, failOff, failRestore;
        HdmiReset.Baseline saved; String identity = ID;
        List<HdmiReset.Command> commands = new ArrayList<>();
        public String command(HdmiReset.Command command) throws Exception {
            commands.add(command);
            switch (command) {
                case IDENTITY: return identity;
                case SNAPSHOT: reads++; return dump(cec, sam, arc, receiver);
                case CEC_OFF: assertNotNull("Journal must exist before mutation", saved); cec = 0; if (!stuck) { arc = false; receiver = false; } if (failOff) throw new IOException(); break;
                case CEC_ON: if (failRestore) throw new IOException(); cec = 1; if (!noReconnect) { arc = true; receiver = true; } break;
                case SAM_ON: sam = 1; break;
                case SAM_OFF: sam = 0; break;
            }
            return "";
        }
        public boolean audioConnected() { return arc; }
        public long now() { return time; }
        public void sleep(long millis) { time += millis; }
        public void phase(String phase) {}
        public HdmiReset.Baseline load() { return saved; }
        public void save(HdmiReset.Baseline baseline) { saved = baseline; }
        public void clear() { saved = null; }
        HdmiReset engine() { return new HdmiReset(this, this); }
    }
    @Test public void resetRequiresDisconnectAndReconnectAndRetainsPreferences() throws Exception {
        Fake io = new Fake(); assertTrue(io.engine().reset().ready());
        assertEquals(1, io.cec); assertEquals(1, io.sam); assertNull(io.saved); assertTrue(io.time >= 2000);
        assertFalse(io.commands.contains(HdmiReset.Command.SAM_OFF));
    }
    @Test public void rejectsUnknownFirmwareOrUnsecuredDaemonBeforeMutation() throws Exception {
        for (String id : new String[]{ID.replace("2000", "0"), ID.replace("\n1\n", "\n0\n"), ID.replace("TPM191E", "Other")}) {
            Fake io = new Fake(); io.identity = id;
            assertThrows(HdmiReset.Failure.class, () -> io.engine().reset());
            assertFalse(io.commands.contains(HdmiReset.Command.CEC_OFF)); assertNull(io.saved);
        }
    }
    @Test public void respectsDeliberatelyDisabledAudioAndMissingReceiver() throws Exception {
        for (int mode = 0; mode < 3; mode++) {
            Fake io = new Fake(); if (mode == 0) io.cec = 0; if (mode == 1) io.sam = 0; if (mode == 2) io.receiver = false;
            assertThrows(HdmiReset.Failure.class, () -> io.engine().reset()); assertFalse(io.commands.contains(HdmiReset.Command.CEC_OFF));
        }
    }
    @Test public void missingDisconnectIsAnErrorEvenWhenCommandReturnsSuccess() throws Exception {
        Fake io = new Fake(); io.stuck = true;
        assertEquals("not-disconnected", assertThrows(HdmiReset.Failure.class, () -> io.engine().reset()).code);
        assertEquals(1, io.cec); assertNull(io.saved); assertTrue(io.time < 9000);
    }
    @Test public void timeoutRestoresSettingsWithoutClaimingAudioSuccess() throws Exception {
        Fake io = new Fake(); io.noReconnect = true;
        assertEquals("no-audio", assertThrows(HdmiReset.Failure.class, () -> io.engine().reset()).code);
        assertEquals(1, io.cec); assertNull(io.saved); assertTrue(io.time < 34000);
    }
    @Test public void interruptedWriteStillRestoresAndFailedRestoreRetainsJournal() throws Exception {
        Fake io = new Fake(); io.failOff = true;
        assertThrows(IOException.class, () -> io.engine().reset()); assertEquals(1, io.cec); assertNull(io.saved);
        io.failRestore = true;
        assertThrows(IOException.class, () -> io.engine().reset()); assertNotNull(io.saved);
        io.failRestore = false; io.engine().recover(); assertEquals(1, io.cec); assertNull(io.saved);
    }
    @Test public void recoveryAfterProcessDeathDoesNotRepeatReset() throws Exception {
        Fake io = new Fake(); io.saved = new HdmiReset.Baseline(1, 0); io.cec = 0;
        io.engine().recover(); assertEquals(1, io.cec); assertEquals(0, io.sam); assertNull(io.saved);
        assertFalse(io.commands.contains(HdmiReset.Command.CEC_OFF));
    }
    @Test public void ignoresHistoricalDevicesAndRejectsMalformedStatus() throws Exception {
        assertTrue(HdmiReset.parse(dump(1, 1, true, true), true).ready());
        assertFalse(HdmiReset.parse(dump(1, 1, false, false) + dump(1, 1, true, true), false).ready());
        for (String value : new String[]{"", "null\n1\n", "1\n1\nPermission denied", dump(1, 1, true, true).replace("mArcEstablished:", "unknown:")})
            assertThrows(HdmiReset.Failure.class, () -> HdmiReset.parse(value, true));
    }
}
