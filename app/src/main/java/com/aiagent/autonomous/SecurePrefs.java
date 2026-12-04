package com.aiagent.autonomous;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;

public final class SecurePrefs {

    public static final String ACTION_AGENT_LOG = "com.aiagent.autonomous.ACTION_AGENT_LOG";
    public static final String EXTRA_LOG_MESSAGE = "log_message";

    private static final String PREF_FILE = "autonomous_agent_secure_prefs";
    private static final String KEY_API_KEY = "gemini_api_key";
    private static final String KEY_AGENT_ENABLED = "agent_enabled";
    private static final String KEY_SAVED_SCHEDULE = "saved_schedule_prompt";
    private static final String KEY_SCHEDULED_TASKS_JSON = "scheduled_tasks_json";

    private SecurePrefs() {}

    private static SharedPreferences getPrefs(Context context) {
        try {
            MasterKey masterKey = new MasterKey.Builder(context.getApplicationContext())
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build();

            return EncryptedSharedPreferences.create(
                    context.getApplicationContext(),
                    PREF_FILE,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            );
        } catch (Exception e) {
            throw new IllegalStateException("Failed to initialize EncryptedSharedPreferences", e);
        }
    }

    public static void saveApiKey(Context context, String apiKey) {
        getPrefs(context).edit().putString(KEY_API_KEY, apiKey.trim()).apply();
    }

    public static String getApiKey(Context context) {
        return getPrefs(context).getString(KEY_API_KEY, "");
    }

    public static void setAgentEnabled(Context context, boolean enabled) {
        getPrefs(context).edit().putBoolean(KEY_AGENT_ENABLED, enabled).apply();
    }

    public static boolean isAgentEnabled(Context context) {
        return getPrefs(context).getBoolean(KEY_AGENT_ENABLED, false);
    }

    public static void saveSchedulePrompt(Context context, String prompt) {
        getPrefs(context).edit().putString(KEY_SAVED_SCHEDULE, prompt).apply();
    }

    public static String getSchedulePrompt(Context context) {
        return getPrefs(context).getString(KEY_SAVED_SCHEDULE, "");
    }

    public static void saveScheduledTasksJson(Context context, String json) {
        getPrefs(context).edit().putString(KEY_SCHEDULED_TASKS_JSON, json).apply();
    }

    public static String getScheduledTasksJson(Context context) {
        return getPrefs(context).getString(KEY_SCHEDULED_TASKS_JSON, "[]");
    }

    public static void emitLog(Context context, String message) {
        Intent logIntent = new Intent(ACTION_AGENT_LOG);
        logIntent.setPackage(context.getPackageName());
        logIntent.putExtra(EXTRA_LOG_MESSAGE, message);
        context.sendBroadcast(logIntent);
    }
}
