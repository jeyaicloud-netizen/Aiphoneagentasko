package com.aiagent.autonomous;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;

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
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AutonomousAgent:TaskWakeLock");
            wakeLock.acquire(30_000L);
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

    public static class TaskWorker extends Worker {
        public TaskWorker(@NonNull Context context, @NonNull WorkerParameters params) {
            super(context, params);
        }

        @NonNull
        @Override
        public Result doWork() {
            String action = getInputData().getString(EXTRA_ACTION);
            String target = getInputData().getString(EXTRA_TARGET);
            String payload = getInputData().getString(EXTRA_PAYLOAD);
            String desc = getInputData().getString(EXTRA_DESCRIPTION);
            String simHint = getInputData().getString(AlarmScheduler.EXTRA_SIM_HINT);

            UniversalAgentService agent = UniversalAgentService.getInstance();
            if (agent == null) {
                return Result.failure();
            }

            new Handler(Looper.getMainLooper()).post(() -> {
                switch (action != null ? action : "GOAL") {
                    case "CALL":
                        agent.placePhoneCall(target, simHint);
                        break;
                    case "SEND_SMS":
                        agent.sendAutomatedSms(target, payload, simHint);
                        break;
                    case "OPEN_URL":
                        agent.openUrlInBrowser(target);
                        break;
                    case "SEARCH_APP":
                        agent.startGoal("Install " + target + " from Google Play Store");
                        break;
                    case "TOGGLE_DATA":
                        agent.openInternetPanel();
                        break;
                    default:
                        agent.startGoal(desc != null && !desc.isEmpty() ? desc : target);
                        break;
                }
            });

            return Result.success();
        }
    }
}
