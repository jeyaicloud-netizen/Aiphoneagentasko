package com.aiagent.autonomous;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Telephony;
import android.telephony.SmsManager;
import android.telephony.SmsMessage;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

public class SmsReceiver extends BroadcastReceiver {

    // =========================================================================
    // CRITICAL LOCAL PRIVACY GUARDRAILS (HARDCODED — NEVER SENT TO CLOUD)
    // =========================================================================
    private static final String[] SENSITIVE_SMS_BLACKLIST = new String[]{
            "com.combanketh.mobilebanking",
            "cn.tydic.ethiopay",
            "telebirr",
            "combank",
            "cbe",
            "bank",
            "wallet",
            "pay",
            "authenticator",
            "otp",
            "verification code",
            "passcode",
            "pin"
    };

    private static final Pattern OTP_PIN_PATTERN = Pattern.compile("(?<![:\\d])\\d{4,8}(?!\\d)");
    // =========================================================================

    private static final ExecutorService SMS_EXECUTOR = Executors.newSingleThreadExecutor();

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(intent.getAction())) {
            return;
        }
        if (!SecurePrefs.isAgentEnabled(context)) {
            return;
        }

        String apiKey = SecurePrefs.getApiKey(context);
        if (apiKey.isEmpty()) {
            return;
        }

        Bundle extras = intent.getExtras();
        if (extras == null) {
            return;
        }

        Object[] pdus = (Object[]) extras.get("pdus");
        String format = extras.getString("format");
        if (pdus == null || pdus.length == 0) {
            return;
        }

        Map<String, StringBuilder> messagesBySender = new HashMap<>();
        for (Object pdu : pdus) {
            SmsMessage sms = SmsMessage.createFromPdu((byte[]) pdu, format);
            if (sms == null) continue;
            String sender = sms.getDisplayOriginatingAddress();
            String body = sms.getMessageBody();
            if (sender == null || body == null) continue;
            messagesBySender.computeIfAbsent(sender, k -> new StringBuilder()).append(body);
        }

        PendingResult pendingResult = goAsync();
        final Context appContext = context.getApplicationContext();

        SMS_EXECUTOR.execute(() -> {
            try {
                GeminiAgentController controller = new GeminiAgentController();
                for (Map.Entry<String, StringBuilder> entry : messagesBySender.entrySet()) {
                    String sender = entry.getKey();
                    String rawBody = entry.getValue().toString();

                    if (isSensitiveOrBlacklistedSms(sender, rawBody)) {
                        broadcastLog(appContext, "PRIVACY GUARD: Blocked sensitive SMS from " + sender + " locally.");
                        continue;
                    }

                    String sanitizedBody = OTP_PIN_PATTERN.matcher(rawBody).replaceAll("[REDACTED_OTP]");
                    if (!sanitizedBody.equals(rawBody)) {
                        broadcastLog(appContext, "PRIVACY GUARD: Redacted numeric code in SMS from " + sender + ".");
                    }

                    GeminiAgentController.SmsDecision decision =
                            controller.analyzeSms(apiKey, sender, sanitizedBody);

                    if (decision.shouldReply && !decision.replyMessage.isEmpty()
                            && isStandardPhoneNumber(sender)) {
                        sendReplySms(appContext, sender, decision.replyMessage);
                        broadcastLog(appContext, "Auto-replied to " + sender + ": " + decision.replyMessage);
                    }

                    if (!decision.urlToVerify.isEmpty()) {
                        UniversalAgentService service = UniversalAgentService.getInstance();
                        if (service != null) {
                            new Handler(Looper.getMainLooper()).post(() ->
                                    service.startGoal("Open " + decision.urlToVerify + " and verify if the page is safe and summarize it."));
                        }
                    }
                }
            } catch (Exception e) {
                broadcastLog(appContext, "SMS Agent error: " + e.getMessage());
            } finally {
                pendingResult.finish();
            }
        });
    }

    private boolean isSensitiveOrBlacklistedSms(String sender, String body) {
        String combined = (sender + " " + body).toLowerCase(Locale.US);
        for (String keyword : SENSITIVE_SMS_BLACKLIST) {
            if (combined.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private boolean isStandardPhoneNumber(String sender) {
        return sender != null && sender.replaceAll("[\\s()-]", "").matches("^\\+?\\d{7,15}$");
    }

    private void sendReplySms(Context context, String destination, String message) {
        if (context.checkSelfPermission(android.Manifest.permission.SEND_SMS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return;
        }
        SmsManager smsManager = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                ? context.getSystemService(SmsManager.class)
                : SmsManager.getDefault();
        if (smsManager != null) {
            ArrayList<String> parts = smsManager.divideMessage(message);
            smsManager.sendMultipartTextMessage(destination, null, parts, null, null);
        }
    }

    private void broadcastLog(Context context, String msg) {
        Intent logIntent = new Intent(UniversalAgentService.ACTION_AGENT_LOG);
        logIntent.setPackage(context.getPackageName());
        logIntent.putExtra(UniversalAgentService.EXTRA_LOG_MESSAGE, msg);
        context.sendBroadcast(logIntent);
    }
}
