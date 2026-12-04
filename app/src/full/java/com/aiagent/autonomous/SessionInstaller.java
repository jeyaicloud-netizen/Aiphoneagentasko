package com.aiagent.autonomous;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;

import java.io.InputStream;
import java.io.OutputStream;

/**
 * Installs an APK URI or file using Android's official PackageInstaller.Session API.
 * Included strictly in the 'full' flavor so 'standard' remains free of REQUEST_INSTALL_PACKAGES.
 */
public final class SessionInstaller {

    public static final String ACTION_INSTALL_COMMIT = "com.aiagent.autonomous.ACTION_INSTALL_COMMIT";

    private SessionInstaller() {
    }

    public static void installApkFromUri(Context context, Uri apkUri) {
        if (context == null || apkUri == null) {
            return;
        }
        new Thread(() -> {
            PackageInstaller.Session session = null;
            try {
                PackageInstaller packageInstaller = context.getPackageManager().getPackageInstaller();
                PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(
                        PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
                }

                int sessionId = packageInstaller.createSession(params);
                session = packageInstaller.openSession(sessionId);

                try (InputStream in = context.getContentResolver().openInputStream(apkUri);
                     OutputStream out = session.openWrite("agent_package", 0, -1)) {
                    if (in == null) {
                        throw new IllegalStateException("Cannot open APK stream: " + apkUri);
                    }
                    byte[] buffer = new byte[65536];
                    int bytesRead;
                    while ((bytesRead = in.read(buffer)) != -1) {
                        out.write(buffer, 0, bytesRead);
                    }
                    session.fsync(out);
                }

                // Explicit Intent required for FLAG_MUTABLE on Android 14+ (API 34-36)
                Intent callbackIntent = new Intent(context, InstallResultReceiver.class);
                callbackIntent.setAction(ACTION_INSTALL_COMMIT);
                int flags = PendingIntent.FLAG_UPDATE_CURRENT
                        | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ? PendingIntent.FLAG_MUTABLE : 0);

                PendingIntent pendingIntent = PendingIntent.getBroadcast(
                        context,
                        sessionId,
                        callbackIntent,
                        flags
                );

                SecurePrefs.emitLog(context, "SessionInstaller committed session #" + sessionId);
                session.commit(pendingIntent.getIntentSender());
            } catch (Exception e) {
                if (session != null) {
                    session.abandon();
                }
                SecurePrefs.emitLog(context, "SessionInstaller error: " + e.getMessage());
            }
        }).start();
    }
}
