package com.aiagent.autonomous;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;

import androidx.annotation.NonNull;
import androidx.work.Data;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

public class TaskReceiver extends BroadcastReceiver {

    public static final String ACTION_EXECUTE_TASK = "com.aiagent.autonomous.ACTION_EXECUTE_TASK";
    public static final String EXTRA_TASK_ID = "task_id";
    public static final String EXTRA_TIME_24 = "time_24";
    public static final String EXTRA_ACTION = "task_action";
    public static final String EXTRA_TARGET = "task_target";
    public static final String EXTRA_PAYLOAD = "task_payload";
    public static final String EXTRA_DESCRIPTION = "task_description";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;

        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            AlarmScheduler.reschedulePersistedTasks(context);
            return;
        }

        if (!ACTION_EXECUTE_TASK.equals(intent.getAction())) {
            return;
        }

        PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        PowerManager.WakeLock wakeLock = null;
        if (pm != null) {
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AutonomousAgent:StandardTaskWakeLock");
            wakeLock.acquire(20_000L);
        }

        try {
            int taskId = intent.getIntExtra(EXTRA_TASK_ID, 5000);
            String time24 = intent.getStringExtra(EXTRA_TIME_24);
            String action = intent.getStringExtra(EXTRA_ACTION);
            String target = intent.getStringExtra(EXTRA_TARGET);
            String payload = intent.getStringExtra(EXTRA_PAYLOAD);
            String desc = intent.getStringExtra(EXTRA_DESCRIPTION);

            if (time24 != null && !time24.isEmpty()) {
                AlarmScheduler.scheduleSingleTask(context, taskId, time24, action, target, payload, desc);
            }

            if (!SecurePrefs.isAgentEnabled(context)) {
                return;
            }

            Data inputData = new Data.Builder()
                    .putString(EXTRA_ACTION, action != null ? action : "GOAL")
                    .putString(EXTRA_TARGET, target != null ? target : "")
                    .putString(EXTRA_PAYLOAD, payload != null ? payload : "")
                    .putString(EXTRA_DESCRIPTION, desc != null ? desc : "")
                    .build();

            OneTimeWorkRequest work = new OneTimeWorkRequest.Builder(TaskWorker.class)
                    .setInputData(inputData)
                    .build();

            WorkManager.getInstance(context.getApplicationContext()).enqueue(work);
        } finally {
            if (wakeLock != null && wakeLock.isHeld()) {
                wakeLock.release();
            }
        }
    }

    public static void executeSafeIntentAction(Context context, String action, String target, String payload) {
        Intent launch = null;
        String act = action != null ? action.toUpperCase() : "GOAL";

        switch (act) {
            case "CALL": {
                String cleanTarget = QuantumCryptoEngine.extractDialOrUssdTarget(target);
                launch = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(cleanTarget)));
                SecurePrefs.emitLog(context, "Standard Mode opened Dialer for " + cleanTarget + " (install Direct Mode for auto-call).");
                break;
            }

            case "SEND_SMS": {
                String cleanTarget = QuantumCryptoEngine.extractDialOrUssdTarget(target);
                launch = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(cleanTarget)));
                launch.putExtra("sms_body", payload != null ? payload : "");
                break;
            }

            case "OPEN_URL": {
                String cleanUrl = target != null ? target.trim() : "";
                if (!cleanUrl.isEmpty() && !cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
                    cleanUrl = "https://" + cleanUrl;
                }
                if (!cleanUrl.isEmpty()) {
                    launch = new Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl));
                }
                break;
            }

            case "SEARCH_APP": {
                String resolved = QuantumCryptoEngine.resolveKnownPackageOrName(target);
                boolean looksLikePackage = resolved.contains(".") && !resolved.contains(" ");
                Uri playUri = looksLikePackage
                        ? Uri.parse("market://details?id=" + Uri.encode(resolved))
                        : Uri.parse("market://search?q=" + Uri.encode(resolved) + "&c=apps");
                launch = new Intent(Intent.ACTION_VIEW, playUri);
                launch.setPackage("com.android.vending");
                break;
            }

            case "TOGGLE_DATA":
                launch = new Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY);
                break;

            default:
                break;
        }

        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                context.startActivity(launch);
                if (!"CALL".equals(act)) {
                    SecurePrefs.emitLog(context, "Executed standard action: " + act + " -> " + target);
                }
            } catch (Exception e) {
                if ("SEARCH_APP".equals(act)) {
                    String resolved = QuantumCryptoEngine.resolveKnownPackageOrName(target);
                    boolean looksLikePackage = resolved.contains(".") && !resolved.contains(" ");
                    String webUrl = looksLikePackage
                            ? "https://play.google.com/store/apps/details?id=" + Uri.encode(resolved)
                            : "https://play.google.com/store/search?q=" + Uri.encode(resolved) + "&c=apps";
                    Intent fallback = new Intent(Intent.ACTION_VIEW, Uri.parse(webUrl));
                    fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    try {
                        context.startActivity(fallback);
                        SecurePrefs.emitLog(context, "Opened Play Store web page for " + resolved);
                        return;
                    } catch (Exception ignored) {
                    }
                }
                SecurePrefs.emitLog(context, "Could not launch " + act + ": " + e.getMessage());
            }
        }
    }

    public static class TaskWorker extends Worker {
        public TaskWorker(@NonNull Context context, @NonNull WorkerParameters params) {
            super(context, params);
        }

        @NonNull
        @Override
        public Result doWork() {
            Context context = getApplicationContext();
            String action = getInputData().getString(EXTRA_ACTION);
            String target = getInputData().getString(EXTRA_TARGET);
            String payload = getInputData().getString(EXTRA_PAYLOAD);

            new Handler(Looper.getMainLooper()).post(() ->
                    executeSafeIntentAction(context, action, target, payload));

            return Result.success();
        }
    }
}
