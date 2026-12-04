package com.aiagent.autonomous;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class AlarmScheduler {

    public static final String EXTRA_SIM_HINT = "task_sim_hint";

    public static void parseAndScheduleFromPrompt(
            Context context,
            String naturalLanguageSchedule,
            ScheduleCallback callback) {

        String apiKey = SecurePrefs.getApiKey(context);
        if (apiKey.isEmpty()) {
            callback.onError("Please save your Gemini API key first.");
            return;
        }

        new Thread(() -> {
            try {
                String now24 = new SimpleDateFormat("HH:mm", Locale.US).format(new Date());
                GeminiAgentController controller = new GeminiAgentController();
                List<GeminiAgentController.ScheduledTask> tasks =
                        controller.parseSchedule(apiKey, naturalLanguageSchedule, now24);
                String promptSimHint = SimSelectorHelper.detectSimHintFromText(naturalLanguageSchedule);

                JSONArray savedArray = new JSONArray();
                for (int i = 0; i < tasks.size(); i++) {
                    GeminiAgentController.ScheduledTask task = tasks.get(i);
                    String simHint = SimSelectorHelper.detectSimHintFromText(task.description, task.target, promptSimHint);
                    JSONObject obj = new JSONObject()
                            .put("id", 5000 + i)
                            .put("time24", task.time24)
                            .put("action", task.action)
                            .put("target", task.target)
                            .put("payload", task.payload)
                            .put("description", task.description)
                            .put("simHint", simHint);
                    savedArray.put(obj);
                    scheduleSingleTask(context, 5000 + i, task.time24, task.action, task.target, task.payload, task.description, simHint);
                }

                SecurePrefs.saveSchedulePrompt(context, naturalLanguageSchedule);
                SecurePrefs.saveScheduledTasksJson(context, savedArray.toString());
                callback.onScheduled(tasks.size());
            } catch (Exception e) {
                callback.onError("Schedule parse failed: " + e.getMessage());
            }
        }).start();
    }

    public static void reschedulePersistedTasks(Context context) {
        try {
            JSONArray arr = new JSONArray(SecurePrefs.getScheduledTasksJson(context));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                scheduleSingleTask(
                        context,
                        obj.optInt("id", 5000 + i),
                        obj.optString("time24"),
                        obj.optString("action"),
                        obj.optString("target"),
                        obj.optString("payload"),
                        obj.optString("description"),
                        obj.optString("simHint", "")
                );
            }
        } catch (Exception ignored) {
        }
    }

    public static void scheduleSingleTask(
            Context context,
            int requestCode,
            String time24,
            String action,
            String target,
            String payload,
            String description) {
        scheduleSingleTask(context, requestCode, time24, action, target, payload, description, "");
    }

    public static void scheduleSingleTask(
            Context context,
            int requestCode,
            String time24,
            String action,
            String target,
            String payload,
            String description,
            String simHint) {

        String[] parts = time24.split(":");
        if (parts.length != 2) return;

        int hour = Integer.parseInt(parts[0]);
        int minute = Integer.parseInt(parts[1]);

        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, hour);
        calendar.set(Calendar.MINUTE, minute);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);

        if (calendar.getTimeInMillis() <= System.currentTimeMillis()) {
            calendar.add(Calendar.DAY_OF_YEAR, 1);
        }

        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) return;

        Intent intent = new Intent(context, TaskReceiver.class);
        intent.setAction(TaskReceiver.ACTION_EXECUTE_TASK);
        intent.putExtra(TaskReceiver.EXTRA_TASK_ID, requestCode);
        intent.putExtra(TaskReceiver.EXTRA_TIME_24, time24);
        intent.putExtra(TaskReceiver.EXTRA_ACTION, action);
        intent.putExtra(TaskReceiver.EXTRA_TARGET, target);
        intent.putExtra(TaskReceiver.EXTRA_PAYLOAD, payload);
        intent.putExtra(TaskReceiver.EXTRA_DESCRIPTION, description);
        intent.putExtra(EXTRA_SIM_HINT, simHint != null ? simHint : "");

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, calendar.getTimeInMillis(), pendingIntent);
        } else {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, calendar.getTimeInMillis(), pendingIntent);
        }
    }

    public interface ScheduleCallback {
        void onScheduled(int count);
        void onError(String message);
    }
}
