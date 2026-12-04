package com.aiagent.autonomous;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

import androidx.core.app.RemoteInput;

/**
 * Receives the 6-digit Wireless Debugging pairing code submitted from the notification shade
 * while the user is inside Android's Wireless Debugging settings screen.
 */
public class WirelessPairingReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !LocalShellBridge.ACTION_SUBMIT_PAIRING.equals(intent.getAction())) {
            return;
        }
        Bundle remoteInput = RemoteInput.getResultsFromIntent(intent);
        if (remoteInput == null) {
            return;
        }
        CharSequence codeSeq = remoteInput.getCharSequence(LocalShellBridge.KEY_PAIRING_CODE);
        String code = codeSeq != null ? codeSeq.toString().trim() : "";

        PendingResult pendingResult = goAsync();
        LocalShellBridge.showPairingNotification(context, "Pairing with code " + code + "...");
        LocalShellBridge.pairAndUnlock(context, code, -1, new LocalShellBridge.ShellCallback() {
            @Override
            public void onActivated(String summary) {
                SecurePrefs.emitLog(context, "Wireless Shell Bridge paired: " + summary);
                pendingResult.finish();
            }

            @Override
            public void onNeedsSetup(boolean developerOptionsEnabled) {
                LocalShellBridge.showPairingNotification(context, "Keep Wireless Debugging ON and try entering the pairing code again.");
                pendingResult.finish();
            }

            @Override
            public void onError(String message) {
                SecurePrefs.emitLog(context, "Shell Bridge Error: " + message);
                LocalShellBridge.showPairingNotification(context, message);
                pendingResult.finish();
            }
        });
    }
}
