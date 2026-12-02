# Local HDMI audio reset

CleanTV 0.11.0 adds **Settings → Sound → HDMI audio**. The first setup requires
USB debugging and Android's authorization dialog on the TV. Select “Always
allow”. The reset itself then runs on the television, without a Mac.

This experimental backend is limited to the inspected Philips TPM191E firmware
`STT2.230526.001 release-keys` (reference device: 58PUS7304/12, Android 12).
Other firmware reports unsupported rather than guessing vendor commands.
The reference receiver is a Sonos Beam connected through ARC on HDMI 1.
No eARC capability or electrical hot-plug equivalence is claimed.

## Operation and recovery

The host uses pinned LibADB Android 3.1.1 over `127.0.0.1:5555` only. It creates
its own RSA identity, encrypted with an Android Keystore AES key in no-backup
storage. It does not import the Mac's key, expose a shell bridge, discover LAN
hosts, listen on a socket, or change the TV's debugging configuration. Android
must already have secure debugging enabled. Only a fixed list of read/CEC/SAM
commands exists in native code; no UI parameter becomes a command.

The native worker first verifies shell identity, secure ADB and exact firmware.
It reads current CEC/system-audio preferences and receiver identity, writes a
durable recovery journal, turns HDMI control off and confirms ARC and the
Android audio output have actually disconnected. After two seconds it turns
HDMI control on and waits up to 30 seconds for the same receiver and port,
ARC, system audio and the native audio output. Commands have a six-second
read deadline, bounded output and an explicit completion marker.

A short foreground service owns the operation independently of the Settings
page. A second reset is rejected while busy. Every exit restores the original
CEC and system-audio preferences. If transport fails, one fresh connection
attempts restoration, never another reset. A failed restoration retains the
journal and shows a recovery message. Opening CleanTV after process death or
reboot retries that pending restoration. No background reset loop is installed.

The operation leaves volume, audio format, Home, autostart, keyboard, apps and
Spotify/iPhone credentials alone. Existing deliberately disabled EasyLink or
system audio is not enabled by a reset. Unsupported devices, missing receiver,
revoked authorization and offline debugging are reported as failures.

## Evidence and limits

The actual firmware's `setArcMode` binder implementation is empty. Therefore
`cmd hdmi_control setarc off/on` cannot implement this feature. REA inspection
of the Philips settings package and direct JADX inspection of this TV's
`services.jar` identified the working path: HDMI control disable invokes
`setArcStatus(false)`, the HDMI HAL return-channel switch and Android's wired
HDMI ARC disconnection. Re-enable discovers the receiver and renegotiates ARC.
The same ARC functions also occur in the manufacturer's unplug handling.
It does not drive HDMI hot-plug voltage or reset the soundbar's hardware.

A controlled device probe confirmed disconnection and reconnection in about
14 seconds; the owner confirmed normal audio afterwards, with no dropout
present before that test. Recovery of a real intermittent fault therefore
remains unproven. Unit tests cover rejected identities, malformed/stale state,
failed disconnect, reconnect timeout, write failure, retained recovery journal
and restoration after process death. Editor status is explicitly simulated.

Raw vendor artifacts, personal keys, device backups and screenshots are local
and excluded from source and release packages. To reverse this update, install
the saved previous APK with the same signer and restore only the intended UI
preferences. Check there is no pending HDMI recovery before downgrading. Android
can revoke debugging authorizations; its global revocation also affects other
ADB clients and is not triggered by CleanTV.
