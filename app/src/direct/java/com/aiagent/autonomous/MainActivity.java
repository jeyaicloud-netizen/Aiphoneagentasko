package com.aiagent.autonomous;

import android.Manifest;
import android.app.AlarmManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private TextView tvAgentStatus;
    private TextView tvActivityLog;
    private TextInputEditText etApiKey;
    private TextInputEditText etPromptSchedule;
    private MaterialSwitch switchAgentActive;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final GeminiAgentController geminiController = new GeminiAgentController();

    private final ActivityResultLauncher<String[]> permissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result ->
                    appendLog("Call, SMS & Contacts permissions updated."));

    private final BroadcastReceiver logReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String msg = intent.getStringExtra(SecurePrefs.EXTRA_LOG_MESSAGE);
            if (msg != null) {
                appendLog(msg);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvAgentStatus = findViewById(R.id.tvAgentStatus);
        tvActivityLog = findViewById(R.id.tvActivityLog);
        etApiKey = findViewById(R.id.etApiKey);
        etPromptSchedule = findViewById(R.id.etPromptSchedule);
        switchAgentActive = findViewById(R.id.switchAgentActive);

        MaterialButton btnSaveApiKey = findViewById(R.id.btnSaveApiKey);
        MaterialButton btnRunGoalNow = findViewById(R.id.btnRunGoalNow);
        MaterialButton btnScheduleTasks = findViewById(R.id.btnScheduleTasks);
        MaterialButton btnAccessibilitySetup = findViewById(R.id.btnAccessibilitySetup);
        MaterialButton btnBatterySetup = findViewById(R.id.btnBatterySetup);
        MaterialButton btnRuntimePerms = findViewById(R.id.btnRuntimePerms);

        btnAccessibilitySetup.setText("1. Direct Auto Call & SMS Mode (No Accessibility)");
        btnRuntimePerms.setText("3. Grant Auto Call, Send SMS, Contacts & Alarm");

        etApiKey.setText(SecurePrefs.getApiKey(this));
        etPromptSchedule.setText(SecurePrefs.getSchedulePrompt(this));
        switchAgentActive.setChecked(SecurePrefs.isAgentEnabled(this));

        btnSaveApiKey.setOnClickListener(v -> {
            String key = etApiKey.getText() != null ? etApiKey.getText().toString().trim() : "";
            if (key.isEmpty()) {
                Toast.makeText(this, "Enter a valid Gemini API key", Toast.LENGTH_SHORT).show();
                return;
            }
            SecurePrefs.saveApiKey(this, key);
            appendLog("API key encrypted and stored locally.");
        });

        switchAgentActive.setOnCheckedChangeListener((buttonView, isChecked) -> {
            SecurePrefs.setAgentEnabled(this, isChecked);
            updateStatusHeader();
        });

        btnRunGoalNow.setOnClickListener(v -> {
            String goal = etPromptSchedule.getText() != null ? etPromptSchedule.getText().toString().trim() : "";
            String apiKey = SecurePrefs.getApiKey(this);
            if (goal.isEmpty()) {
                Toast.makeText(this, "Enter a goal or command (Call / Send / Install)", Toast.LENGTH_SHORT).show();
                return;
            }

            SecurePrefs.setAgentEnabled(this, true);
            switchAgentActive.setChecked(true);

            QuantumCryptoEngine.PipelineResult qResult = QuantumCryptoEngine.executeUnifiedPipeline(goal);
            appendLog(qResult.finalBanner);
            appendLog("Native Proof: " + qResult.nativeProof);

            QuantumCryptoEngine.DirectIntentPlan directPlan = QuantumCryptoEngine.parseDirectCommand(goal);
            if (apiKey.isEmpty()) {
                if (directPlan.matched) {
                    appendLog("Direct Auto Action: " + directPlan.action + " -> " + directPlan.target);
                    dispatchActionWithPopup(directPlan.action, directPlan.target, directPlan.text, qResult);
                } else {
                    Toast.makeText(this, "Save your Gemini API key or type Call / Send / Install", Toast.LENGTH_SHORT).show();
                }
                return;
            }

            appendLog("Thinking with Gemini...");
            executor.execute(() -> {
                try {
                    GeminiAgentController.AgentAction action = geminiController.decideNextAction(
                            apiKey,
                            goal,
                            getPackageName(),
                            "Direct Mode (Auto Call & Auto Send SMS, No Accessibility)",
                            Collections.emptyList()
                    );
                    runOnUiThread(() -> {
                        appendLog("Gemini Action: " + action.action + " — " + action.reason);
                        if (("WAIT".equals(action.action) || "DONE".equals(action.action)) && directPlan.matched) {
                            dispatchActionWithPopup(directPlan.action, directPlan.target, directPlan.text, qResult);
                        } else {
                            dispatchActionWithPopup(action.action, action.target, action.text, qResult);
                        }
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> {
                        appendLog("Gemini Error: " + e.getMessage());
                        if (directPlan.matched) {
                            dispatchActionWithPopup(directPlan.action, directPlan.target, directPlan.text, qResult);
                        }
                    });
                }
            });
        });

        btnScheduleTasks.setOnClickListener(v -> {
            String prompt = etPromptSchedule.getText() != null ? etPromptSchedule.getText().toString().trim() : "";
            if (prompt.isEmpty()) {
                Toast.makeText(this, "Enter a daily schedule prompt", Toast.LENGTH_SHORT).show();
                return;
            }
            appendLog("Parsing daily schedule with Gemini...");
            AlarmScheduler.parseAndScheduleFromPrompt(this, prompt, new AlarmScheduler.ScheduleCallback() {
                @Override
                public void onScheduled(int count) {
                    runOnUiThread(() -> appendLog("Scheduled " + count + " daily task(s) via AlarmManager."));
                }

                @Override
                public void onError(String message) {
                    runOnUiThread(() -> appendLog("Schedule Error: " + message));
                }
            });
        });

        btnAccessibilitySetup.setOnClickListener(v ->
                appendLog("Direct Mode places Calls and sends SMS automatically without AccessibilityService."));

        btnBatterySetup.setOnClickListener(v -> requestBatteryOptimizationExemption());
        btnRuntimePerms.setOnClickListener(v -> requestDirectPermissions());

        ContextCompat.registerReceiver(
                this,
                logReceiver,
                new IntentFilter(SecurePrefs.ACTION_AGENT_LOG),
                ContextCompat.RECEIVER_NOT_EXPORTED
        );
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateStatusHeader();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
        unregisterReceiver(logReceiver);
    }

    private void updateStatusHeader() {
        boolean active = SecurePrefs.isAgentEnabled(this);
        boolean canCall = ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED;
        boolean canSms = ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED;
        tvAgentStatus.setText("Direct Mode: " + (active ? "Enabled" : "Stopped")
                + " | Call: " + (canCall ? "Auto" : "Dialer")
                + " | SMS: " + (canSms ? "Auto" : "Manual"));
    }

    private void requestBatteryOptimizationExemption() {
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm != null && !pm.isIgnoringBatteryOptimizations(getPackageName())) {
            Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } else {
            appendLog("Battery optimization already ignored.");
        }
    }

    private void requestDirectPermissions() {
        List<String> perms = new ArrayList<>();
        perms.add(Manifest.permission.CALL_PHONE);
        perms.add(Manifest.permission.SEND_SMS);
        perms.add(Manifest.permission.READ_CONTACTS);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS);
        }

        List<String> missing = new ArrayList<>();
        for (String p : perms) {
            if (ContextCompat.checkSelfPermission(this, p) != PackageManager.PERMISSION_GRANTED) {
                missing.add(p);
            }
        }
        if (!missing.isEmpty()) {
            permissionLauncher.launch(missing.toArray(new String[0]));
        } else {
            appendLog("Auto Call, Send SMS & Contacts permissions already granted.");
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
            if (am != null && !am.canScheduleExactAlarms()) {
                Intent intent = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
                intent.setData(Uri.parse("package:" + getPackageName()));
                startActivity(intent);
            }
        }
    }

    private void dispatchActionWithPopup(
            String action,
            String target,
            String text,
            QuantumCryptoEngine.PipelineResult qResult) {

        if ("SEARCH_APP".equalsIgnoreCase(action)) {
            String resolvedPkg = QuantumCryptoEngine.resolveKnownPackageOrName(target);
            String message = "Target: " + resolvedPkg
                    + "\n\nSandbox & Play Protect: Play Store Sandbox Install"
                    + "\n\nQuantum/DL: " + qResult.quantumSummary
                    + "\nSHA-256: " + qResult.sha256Base64;

            new MaterialAlertDialogBuilder(this)
                    .setTitle("Play Protect & Sandbox Check")
                    .setMessage(message)
                    .setPositiveButton("Open Play Store", (dialog, which) ->
                            TaskReceiver.executeDirectAction(this, action, target, text))
                    .setNegativeButton("Cancel", null)
                    .show();
            return;
        }

        TaskReceiver.executeDirectAction(this, action, target, text);
    }

    private void appendLog(String line) {
        String existing = tvActivityLog.getText() != null ? tvActivityLog.getText().toString() : "";
        String updated = "> " + line + "\n" + existing;
        if (updated.length() > 3500) {
            updated = updated.substring(0, 3500);
        }
        tvActivityLog.setText(updated);
    }
}
