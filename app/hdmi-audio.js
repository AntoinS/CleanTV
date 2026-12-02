/* Fixed local operation; no credentials or shell commands cross this boundary. */
(function () {
  'use strict';
  var state = { phase: 'unchecked', supported: false, authorized: false, busy: false };
  function read() {
    if (FrameDevice.hdmiAudio) try { state = FrameDevice.hdmiAudio('state'); } catch (failure) { state.error = 'connection'; }
    return state;
  }
  function request(operation) { if (FrameDevice.hdmiAudio) { FrameDevice.hdmiAudio(operation); read(); } }
  function status() {
    if (!FrameDevice.hdmiAudio || !state.supported) return 'This HDMI reset is only available on the tested Philips firmware.';
    if (state.recoveryPending && !state.busy) return 'Restoration is pending. Check the connection to restore the previous HDMI settings.';
    if (state.error) return {
      authorization: 'Connection unavailable. Enable USB debugging and allow CleanTV HDMI on this television.',
      unsupported: 'This HDMI reset is only available on the tested Philips firmware.',
      'no-receiver': 'Enable EasyLink and HDMI audio in Android, and connect your soundbar.',
      'not-disconnected': 'The audio output did not disconnect. Previous settings have been restored.',
      'no-audio': 'HDMI settings were restored, but the soundbar did not reconnect. Check the cable and soundbar.',
      restore: 'Restoration is pending. Check the connection to restore the previous HDMI settings.'
    }[state.error] || 'The operation failed. Check the connection and try again.';
    return {
      unchecked: 'Check the connection to read the current HDMI status.', authorization: 'Confirm “Always allow” in the Android USB debugging dialog on this TV.',
      checking: 'Checking the HDMI connection…', disconnecting: 'Disconnecting HDMI audio…', reconnecting: 'Reconnecting the soundbar…', restoring: 'Restoring the previous HDMI settings…',
      complete: 'HDMI audio reconnected. Check that sound is audible on your soundbar.',
      checked: state.ready ? 'HDMI audio is connected.' : 'HDMI audio is not currently connected.'
    }[state.phase] || 'Check the connection to read the current HDMI status.';
  }
  window.CleanFrameHdmi = {
    state: read, request: request,
    sections: function (language) {
      read(); var t = function (value) { return window.CleanFrameI18n.text(language, value); };
      var actions = [{ action: 'hdmi.authorize', label: t(state.authorized ? 'Renew authorization' : 'Set up HDMI reset'), description: t('Allow CleanTV once in the Android dialog. No Mac is needed afterwards.'), disabled: state.busy || !state.supported }];
      actions.push({ action: 'hdmi.refresh', label: t('Check connection'), disabled: state.busy || !state.authorized || !state.supported });
      actions.push({ action: 'hdmi.reset', label: t('Reset HDMI audio'), disabled: state.busy || !state.authorized || !state.supported || state.recoveryPending });
      return [{ id: 'hdmi-actions', title: state.simulated ? t('Simulation — no TV commands') : state.receiver ? state.receiver + ' · HDMI ' + state.port : t('Soundbar connection'), items: actions, reason: t(status()) },
        { id: 'hdmi-help', items: [{ action: 'hdmi.info', label: t('Experimental · Philips ARC'), description: t('Restarts HDMI control and audio negotiation. This is not an electrical cable reset. Audio and HDMI controls are briefly interrupted.'), disabled: true }] }];
    },
    confirm: function (language) {
      var t = function (value) { return window.CleanFrameI18n.text(language, value); };
      return { title: t('Reset HDMI audio?'), line: t('Audio and HDMI controls will stop briefly. Previous HDMI settings are restored automatically. This can take up to a minute.'), actions: [['back', t('Cancel')], ['hdmiReset', t('Reset')]] };
    }
  };
  window.addEventListener('cleanframe:hdmi-audio', function (event) { if (event.detail) state = event.detail; });
}());
