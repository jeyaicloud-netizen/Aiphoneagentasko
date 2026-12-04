package com.aiagent.autonomous;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.ContactsContract;
import android.provider.Settings;
import android.telecom.TelecomManager;
import android.telephony.SmsManager;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.work.Data;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.util.ArrayList;

/**
 * Direct-flavor TaskReceiver: places phone calls (ACTION_CALL / TelecomManager.placeCall)
 * and sends SMS (SmsManager) automatically with Dual-SIM carrier/slot selection (SIM 1 / SIM 2),
 * falling back to Dialer/Composer if permissions have not yet been granted by the user.
 */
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
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AutonomousAgent:DirectTaskWakeLock");
            wakeLock.acquire(25_000L);
        }

        try {
            int taskId = intent.getIntExtra(EXTRA_TASK_ID, 5000);
            String time24 = intent.getStringExtra(EXTRA_TIME_24);
            String action = intent.getStringExtra(EXTRA_ACTION);
            String target = intent.getStringExtra(EXTRA_TARGET);
            String payload = intent.getStringExtra(EXTRA_PAYLOAD);
            String desc = intent.getStringExtra(EXTRA_DESCRIPTION);
            String simHint = intent.getStringExtra(AlarmScheduler.EXTRA_SIM_HINT);

            if (time24 != null && !time24.isEmpty()) {
                AlarmScheduler.scheduleSingleTask(context, taskId, time24, action, target, payload, desc, simHint);
            }

            if (!SecurePrefs.isAgentEnabled(context)) {
                return;
            }

            Data inputData = new Data.Builder()
                    .putString(EXTRA_ACTION, action != null ? action : "GOAL")
                    .putString(EXTRA_TARGET, target != null ? target : "")
                    .putString(EXTRA_PAYLOAD, payload != null ? payload : "")
                    .putString(EXTRA_DESCRIPTION, desc != null ? desc : "")
                    .putString(AlarmScheduler.EXTRA_SIM_HINT, simHint != null ? simHint : "")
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

    public static void executeDirectAction(Context context, String action, String target, String payload) {
        executeDirectAction(context, action, target, payload, "");
    }

    public static void executeDirectAction(Context context, String action, String target, String payload, String simHint) {
        String act = action != null ? action.toUpperCase() : "GOAL";

        switch (act) {
            case "CALL": {
                String number = resolvePhoneNumber(context, target);
                if (number.isEmpty()) {
                    SecurePrefs.emitLog(context, "Could not resolve phone number for: " + target);
                    return;
                }
                boolean hasCallPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE)
                        == PackageManager.PERMISSION_GRANTED;
                Uri telUri = Uri.parse("tel:" + Uri.encode(number));
                SimSelectorHelper.SimChoice simChoice = SimSelectorHelper.resolveSimChoice(context, simHint, number);

                if (hasCallPerm && SimSelectorHelper.tryPlaceDirectCall(context, telUri, simChoice)) {
                    SecurePrefs.emitLog(context, "Auto-called " + number + " via " + simChoice.label);
                    return;
                }

                Intent intent = new Intent(hasCallPerm ? Intent.ACTION_CALL : Intent.ACTION_DIAL, telUri);
                if (hasCallPerm && simChoice.phoneAccountHandle != null) {
                    intent.putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, simChoice.phoneAccountHandle);
                }
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    context.startActivity(intent);
                    if (!hasCallPerm) {
                        SecurePrefs.emitLog(context,
                                "Opened Dialer for " + number + " — tap Button 3 to grant Phone & Dual-SIM permissions.");
                    } else if (!simChoice.label.isEmpty()) {
                        SecurePrefs.emitLog(context, "Auto-called " + number + " via " + simChoice.label);
                    } else {
                        SecurePrefs.emitLog(context,
                                "Auto-called " + number + " — select SIM 1 / SIM 2 above or grant Dual-SIM permission (Button 3).");
                    }
                } catch (Exception e) {
                    SecurePrefs.emitLog(context, "Call failed: " + e.getMessage());
                }
                break;
            }

            case "SEND_SMS": {
                String number = resolvePhoneNumber(context, target);
                String body = payload != null ? payload.trim() : "";
                if (number.isEmpty() || body.isEmpty()) {
                    SecurePrefs.emitLog(context, "Cannot send SMS: missing recipient number or message text.");
                    return;
                }
                SimSelectorHelper.SimChoice simChoice = SimSelectorHelper.resolveSimChoice(context, simHint, number + " " + body);
                boolean hasSmsPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS)
                        == PackageManager.PERMISSION_GRANTED;
                if (hasSmsPerm) {
                    try {
                        SmsManager smsManager = SimSelectorHelper.getSmsManagerForChoice(context, simChoice);
                        if (smsManager != null) {
                            ArrayList<String> parts = smsManager.divideMessage(body);
                            smsManager.sendMultipartTextMessage(number, null, parts, null, null);
                            String via = !simChoice.label.isEmpty() ? " via " + simChoice.label : "";
                            SecurePrefs.emitLog(context, "Auto-sent SMS to " + number + via + ": " + body);
                            return;
                        }
                    } catch (Exception e) {
                        SecurePrefs.emitLog(context, "Auto SMS error, opening composer: " + e.getMessage());
                    }
                }
                Intent smsIntent = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number)));
                smsIntent.putExtra("sms_body", body);
                smsIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    context.startActivity(smsIntent);
                    SecurePrefs.emitLog(context, "Opened SMS composer for " + number);
                } catch (Exception e) {
                    SecurePrefs.emitLog(context, "SMS composer failed: " + e.getMessage());
                }
                break;
            }

            case "OPEN_URL": {
                String cleanUrl = target != null ? target.trim() : "";
                if (!cleanUrl.isEmpty() && !cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
                    cleanUrl = "https://" + cleanUrl;
                }
                if (!cleanUrl.isEmpty()) {
                    Intent launch = new Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl));
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    try {
                        context.startActivity(launch);
                        SecurePrefs.emitLog(context, "Opened URL: " + cleanUrl);
                    } catch (Exception e) {
                        SecurePrefs.emitLog(context, "Could not open URL: " + e.getMessage());
                    }
                }
                break;
            }

            case "SEARCH_APP": {
                String resolved = QuantumCryptoEngine.resolveKnownPackageOrName(target);
                boolean looksLikePackage = resolved.contains(".") && !resolved.contains(" ");
                Uri playUri = looksLikePackage
                        ? Uri.parse("market://details?id=" + Uri.encode(resolved))
                        : Uri.parse("market://search?q=" + Uri.encode(resolved) + "&c=apps");
                Intent launch = new Intent(Intent.ACTION_VIEW, playUri);
                launch.setPackage("com.android.vending");
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    context.startActivity(launch);
                    SecurePrefs.emitLog(context, "Opened Play Store for " + resolved);
                } catch (Exception e) {
                    String webUrl = looksLikePackage
                            ? "https://play.google.com/store/apps/details?id=" + Uri.encode(resolved)
                            : "https://play.google.com/store/search?q=" + Uri.encode(resolved) + "&c=apps";
                    Intent fallback = new Intent(Intent.ACTION_VIEW, Uri.parse(webUrl));
                    fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    try {
                        context.startActivity(fallback);
                    } catch (Exception ignored) {
                    }
                }
                break;
            }

            case "TOGGLE_DATA": {
                Intent launch = new Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY);
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    context.startActivity(launch);
                    SecurePrefs.emitLog(context, "Opened Internet connectivity panel.");
                } catch (Exception e) {
                    SecurePrefs.emitLog(context, "Could not open connectivity panel: " + e.getMessage());
                }
                break;
            }

            default:
                break;
        }
    }

    private static String resolvePhoneNumber(Context context, String target) {
        String extracted = QuantumCryptoEngine.extractDialOrUssdTarget(target);
        if (extracted.isEmpty()) return "";
        if (extracted.matches("^[+\\d*#\\s()-]{2,}$")) {
            return extracted.replaceAll("[\\s()-]", "");
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
                != PackageManager.PERMISSION_GRANTED) {
            return "";
        }
        Uri uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI;
        String[] projection = {ContactsContract.CommonDataKinds.Phone.NUMBER};
        String selection = ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " LIKE ?";
        String[] args = {"%" + extracted + "%"};
        try (Cursor cursor = context.getContentResolver().query(uri, projection, selection, args, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                return cursor.getString(0);
            }
        } catch (Exception ignored) {
        }
        return "";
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
            String simHint = getInputData().getString(AlarmScheduler.EXTRA_SIM_HINT);

            if ("SEND_SMS".equalsIgnoreCase(action)) {
                executeDirectAction(context, action, target, payload, simHint);
            } else {
                new Handler(Looper.getMainLooper()).post(() ->
                        executeDirectAction(context, action, target, payload, simHint));
            }

            return Result.success();
        }
    }
}
