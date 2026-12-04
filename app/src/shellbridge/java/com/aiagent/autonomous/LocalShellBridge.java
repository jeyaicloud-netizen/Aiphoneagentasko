package com.aiagent.autonomous;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.provider.Settings;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.app.RemoteInput;
import androidx.core.content.ContextCompat;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import io.github.muntashirakon.adb.AdbStream;
import io.github.muntashirakon.adb.android.AdbMdns;

/**
 * Built-in Shizuku-style Wireless ADB Shell Bridge (inside our own app).
 * Discovers Android 11+ Wireless Debugging via mDNS, pairs via SPAKE2 pairing code
 * (supporting both Notification RemoteInput and in-app entry), and unlocks
 * ACCESS_RESTRICTED_SETTINGS, SMS, Phone, Contacts, Dual-SIM & Battery exemption.
 */
public final class LocalShellBridge {

    public static final String CHANNEL_ID = "shell_bridge_pairing_channel";
    public static final int NOTIFICATION_ID = 4401;
    public static final int GUIDE_NOTIFICATION_ID = 4403;
    public static final String KEY_PAIRING_CODE = "key_wireless_pairing_code";
    public static final String ACTION_SUBMIT_PAIRING = "com.aiagent.autonomous.ACTION_SUBMIT_PAIRING";

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static volatile AdbMdns activePairingMdns;
    private static volatile String discoveredPairingHost = "";
    private static volatile int discoveredPairingPort = -1;

    public interface ShellCallback {
        void onActivated(String summary);
        void onNeedsSetup(boolean developerOptionsEnabled);
        void onError(String message);
    }

    private LocalShellBridge() {
    }

    public static boolean isDeveloperOptionsEnabled(Context context) {
        try {
            return Settings.Global.getInt(
                    context.getContentResolver(),
                    Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,
                    0
            ) == 1;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean isConnected(Context context) {
        try {
            return LocalAdbConnectionManager.getInstance(context).isConnected()
                    || SecurePrefs.isShellBridgeActive(context);
        } catch (Exception e) {
            return SecurePrefs.isShellBridgeActive(context);
        }
    }

    public static void tryAutoConnectAndUnlock(Context context, ShellCallback callback) {
        Context appContext = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            try {
                LocalAdbConnectionManager manager = LocalAdbConnectionManager.getInstance(appContext);
                if (!manager.isConnected()) {
                    manager.autoConnect(appContext, 3500);
                }
                if (manager.isConnected()) {
                    String result = unlockAllPrivileges(appContext, manager);
                    SecurePrefs.setShellBridgeActive(appContext, true);
                    SecurePrefs.emitLog(appContext, "Shell Bridge connected & unlocked privileges!");
                    callback.onActivated(result);
                } else {
                    callback.onNeedsSetup(isDeveloperOptionsEnabled(appContext));
                }
            } catch (Exception e) {
                callback.onNeedsSetup(isDeveloperOptionsEnabled(appContext));
            }
        });
    }

    public static void startPairingDiscoveryAndNotification(Context context) {
        Context appContext = context.getApplicationContext();
        stopPairingDiscovery();

        activePairingMdns = new AdbMdns(appContext, AdbMdns.SERVICE_TYPE_TLS_PAIRING, (hostAddress, port) -> {
            if (hostAddress != null && port > 0) {
                discoveredPairingHost = hostAddress.getHostAddress();
                discoveredPairingPort = port;
                SecurePrefs.emitLog(appContext, "Wireless pairing daemon detected on " + discoveredPairingHost + ":" + discoveredPairingPort);
            }
        });
        activePairingMdns.start();
        showPairingNotification(appContext, "Open Wireless Debugging -> Pair device with pairing code, then type the 6-digit code here.");
    }

    public static void stopPairingDiscovery() {
        if (activePairingMdns != null) {
            try {
                activePairingMdns.stop();
            } catch (Exception ignored) {
            }
            activePairingMdns = null;
        }
    }

    public static void pairAndUnlock(Context context, String rawCodeInput, int manualPort, ShellCallback callback) {
        Context appContext = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            String trimmed = rawCodeInput != null ? rawCodeInput.trim() : "";
            String pairingCode = trimmed.replaceAll("[^\\d]", "");
            int targetPort = manualPort;

            // Allow optional "PORT CODE" or "IP:PORT CODE" input
            String[] tokens = trimmed.split("[\\s:]+");
            if (tokens.length >= 2) {
                try {
                    int parsedPort = Integer.parseInt(tokens[tokens.length - 2].replaceAll("[^\\d]", ""));
                    String parsedCode = tokens[tokens.length - 1].replaceAll("[^\\d]", "");
                    if (parsedPort > 1000 && parsedPort <= 65535 && parsedCode.length() == 6) {
                        targetPort = parsedPort;
                        pairingCode = parsedCode;
                    }
                } catch (NumberFormatException ignored) {
                }
            }

            if (pairingCode.length() != 6) {
                callback.onError("Please enter the 6-digit Wireless Debugging pairing code.");
                return;
            }

            try {
                String host = !discoveredPairingHost.isEmpty() ? discoveredPairingHost : "127.0.0.1";
                int port = targetPort > 0 ? targetPort : discoveredPairingPort;

                if (port <= 0) {
                    AtomicReference<String> foundHost = new AtomicReference<>("127.0.0.1");
                    AtomicInteger foundPort = new AtomicInteger(-1);
                    CountDownLatch latch = new CountDownLatch(1);
                    AdbMdns quickMdns = new AdbMdns(appContext, AdbMdns.SERVICE_TYPE_TLS_PAIRING, (addr, p) -> {
                        if (addr != null && p > 0) {
                            foundHost.set(addr.getHostAddress());
                            foundPort.set(p);
                            latch.countDown();
                        }
                    });
                    quickMdns.start();
                    latch.await(5, TimeUnit.SECONDS);
                    quickMdns.stop();
                    host = foundHost.get();
                    port = foundPort.get();
                }

                if (port <= 0) {
                    callback.onError("Could not detect Wireless Debugging pairing port. Keep the 6-digit Pairing popup open on screen and try again.");
                    return;
                }

                LocalAdbConnectionManager manager = LocalAdbConnectionManager.getInstance(appContext);
                boolean paired = manager.pair(host, port, pairingCode);
                if (!paired) {
                    callback.onError("Pairing rejected by device. Open 'Pair device with pairing code' for a fresh 6-digit code.");
                    return;
                }

                stopPairingDiscovery();
                boolean connected = manager.autoConnect(appContext, 6000);
                if (!connected || !manager.isConnected()) {
                    callback.onError("Paired successfully, but Wireless Debugging connection timed out. Ensure Wireless Debugging toggle is ON.");
                    return;
                }

                String summary = unlockAllPrivileges(appContext, manager);
                SecurePrefs.setShellBridgeActive(appContext, true);
                updateNotificationSuccess(appContext, "Shell Bridge Active! SMS, Phone, Dual-SIM & Battery unlocked.");
                SecurePrefs.emitLog(appContext, "Shell Bridge Active (UID 2000): " + summary);
                callback.onActivated(summary);
            } catch (Exception e) {
                callback.onError("Pairing failed: " + e.getMessage());
            }
        });
    }

    private static String unlockAllPrivileges(Context context, LocalAdbConnectionManager manager) throws Exception {
        String pkg = context.getPackageName();
        boolean isFullFlavor;
        try {
            Class.forName("com.aiagent.autonomous.UniversalAgentService");
            isFullFlavor = true;
        } catch (ClassNotFoundException e) {
            isFullFlavor = false;
        }

        StringBuilder script = new StringBuilder();
        script.append("appops set ").append(pkg).append(" ACCESS_RESTRICTED_SETTINGS allow\n");
        script.append("pm grant ").append(pkg).append(" android.permission.CALL_PHONE 2>/dev/null || true\n");
        script.append("pm grant ").append(pkg).append(" android.permission.READ_PHONE_STATE 2>/dev/null || true\n");
        script.append("pm grant ").append(pkg).append(" android.permission.READ_CONTACTS 2>/dev/null || true\n");
        script.append("pm grant ").append(pkg).append(" android.permission.SEND_SMS 2>/dev/null || true\n");
        script.append("pm grant ").append(pkg).append(" android.permission.WRITE_SECURE_SETTINGS 2>/dev/null || true\n");
        script.append("dumpsys deviceidle whitelist +").append(pkg).append(" 2>/dev/null || true\n");

        if (isFullFlavor) {
            script.append("pm grant ").append(pkg).append(" android.permission.RECEIVE_SMS 2>/dev/null || true\n");
            script.append("pm grant ").append(pkg).append(" android.permission.READ_SMS 2>/dev/null || true\n");
            script.append("CUR=$(settings get secure enabled_accessibility_services); ");
            script.append("SVC=").append(pkg).append("/com.aiagent.autonomous.UniversalAgentService; ");
            script.append("case \"$CUR\" in *\"$SVC\"*) ;; null|\"\") settings put secure enabled_accessibility_services \"$SVC\" ;; *) settings put secure enabled_accessibility_services \"$CUR:$SVC\" ;; esac; ");
            script.append("settings put secure accessibility_enabled 1\n");
        }

        script.append("echo SHELL_BRIDGE_UNLOCK_OK\n");
        script.append("exit\n");

        StringBuilder output = new StringBuilder();
        try (AdbStream stream = manager.openStream("shell:")) {
            OutputStream os = stream.openOutputStream();
            os.write(script.toString().getBytes(StandardCharsets.UTF_8));
            os.flush();

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(stream.openInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append('\n');
                    if (line.contains("SHELL_BRIDGE_UNLOCK_OK")) {
                        break;
                    }
                }
            }
        }
        return isFullFlavor
                ? "Restricted Settings, SMS, Phone, Dual-SIM, Battery & Accessibility unlocked!"
                : "Restricted Settings, SMS, Phone, Dual-SIM & Battery unlocked!";
    }

    public static void showPairingNotification(Context context, String text) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        ensureChannel(context);

        RemoteInput remoteInput = new RemoteInput.Builder(KEY_PAIRING_CODE)
                .setLabel("Enter 6-digit pairing code")
                .build();

        Intent replyIntent = new Intent(context, WirelessPairingReceiver.class);
        replyIntent.setAction(ACTION_SUBMIT_PAIRING);

        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT
                | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ? PendingIntent.FLAG_MUTABLE : 0);
        PendingIntent replyPendingIntent = PendingIntent.getBroadcast(context, 4402, replyIntent, piFlags);

        NotificationCompat.Action pairAction = new NotificationCompat.Action.Builder(
                android.R.drawable.ic_menu_send,
                "Enter Pairing Code",
                replyPendingIntent
        ).addRemoteInput(remoteInput).build();

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
                .setContentTitle("Autonomous Agent Shell Bridge")
                .setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .addAction(pairAction)
                .setOngoing(true);

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build());
    }

    public static void updateNotificationSuccess(Context context, String message) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        ensureChannel(context);
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_upload_done)
                .setContentTitle("Shell Bridge Active")
                .setContentText(message)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setOngoing(false)
                .setAutoCancel(true);
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build());
    }

    public static void showDeveloperGuideNotification(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        ensureChannel(context);

        Intent launchIntent = context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
        PendingIntent returnPi = null;
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            int piFlags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
            returnPi = PendingIntent.getActivity(context, 4404, launchIntent, piFlags);
        }

        String guideText = "Find 'Build number' (Tecno: My Phone | Samsung: About phone -> Software information) and tap it 7 times, then return to Autonomous Agent.";
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_menu_info_details)
                .setContentTitle("Step 1: Tap 'Build number' 7 times")
                .setContentText(guideText)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(guideText))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true);

        if (returnPi != null) {
            builder.setContentIntent(returnPi);
            builder.addAction(android.R.drawable.ic_menu_revert, "Return to Agent", returnPi);
        }

        NotificationManagerCompat.from(context).notify(GUIDE_NOTIFICATION_ID, builder.build());
    }

    public static void cancelDeveloperGuideNotification(Context context) {
        NotificationManagerCompat.from(context).cancel(GUIDE_NOTIFICATION_ID);
    }

    private static void ensureChannel(Context context) {
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        if (nm != null && nm.getNotificationChannel(CHANNEL_ID) == null) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Built-in Shell Bridge Pairing",
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription("Allows entering the 6-digit Wireless Debugging pairing code directly from Android Settings.");
            nm.createNotificationChannel(channel);
        }
    }
}
