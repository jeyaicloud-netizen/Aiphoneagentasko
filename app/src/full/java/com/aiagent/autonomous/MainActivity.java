package com.aiagent.autonomous;

import android.Manifest;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.AlarmManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.accessibility.AccessibilityManager;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private TextView tvAgentStatus;
    private TextView tvActivityLog;
    private TextInputEditText etApiKey;
    private TextInputEditText etPromptSchedule;
    private MaterialSwitch switchAgentActive;

    private final ActivityResultLauncher<String[]> permissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result ->
                    appendLog("Permissions updated. Check exact alarm prompt if on Android 12+."));

    private final ActivityResultLauncher<String[]> apkPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) {
                    appendLog("Starting PackageInstaller.Session for selected APK...");
                    SessionInstaller.installApkFromUri(this, uri);
                }
            });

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
            if (!isChecked) {
                UniversalAgentService service = UniversalAgentService.getInstance();
                if (service != null) {
                    service.stopGoal("Disabled by user.");
                }
            }
            updateStatusHeader();
        });

        btnRunGoalNow.setOnClickListener(v -> {
            String goal = etPromptSchedule.getText() != null ? etPromptSchedule.getText().toString().trim() : "";
            if (goal.isEmpty()) {
                Toast.makeText(this, "Enter a goal first", Toast.LENGTH_SHORT).show();
                return;
            }
            if (goal.toLowerCase(java.util.Locale.US).startsWith("session install")
                    || goal.toLowerCase(java.util.Locale.US).startsWith("install apk")) {
                if (!getPackageManager().canRequestPackageInstalls()) {
                    startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:" + getPackageName())));
                    appendLog("Allow Unknown App Sources first, then re-run SessionInstaller.");
                    return;
                }
                apkPickerLauncher.launch(new String[]{"application/vnd.android.package-archive"});
                return;
            }
            if (!isAccessibilityServiceEnabled()) {
                Toast.makeText(this, "Enable Accessibility Service first", Toast.LENGTH_SHORT).show();
                return;
            }
            SecurePrefs.setAgentEnabled(this, true);
            switchAgentActive.setChecked(true);
            QuantumCryptoEngine.PipelineResult qResult = QuantumCryptoEngine.executeUnifiedPipeline(goal);
            appendLog(qResult.finalBanner);
            UniversalAgentService service = UniversalAgentService.getInstance();
            if (service != null) {
                service.startGoal(goal);
            } else {
                appendLog("Service binding pending. Re-open Accessibility settings if unresponsive.");
            }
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
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));

        btnBatterySetup.setOnClickListener(v -> requestBatteryOptimizationExemption());

        btnRuntimePerms.setOnClickListener(v -> requestAllNeededPermissions());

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
        unregisterReceiver(logReceiver);
    }

    private void updateStatusHeader() {
        boolean active = SecurePrefs.isAgentEnabled(this);
        boolean accessEnabled = isAccessibilityServiceEnabled();
        tvAgentStatus.setText("Full Agent: " + (active ? "Enabled" : "Stopped")
                + " | Accessibility: " + (accessEnabled ? "Connected" : "Disabled"));
    }

    private boolean isAccessibilityServiceEnabled() {
        AccessibilityManager am = (AccessibilityManager) getSystemService(Context.ACCESSIBILITY_SERVICE);
        if (am == null) return false;
        ComponentName expected = new ComponentName(this, UniversalAgentService.class);
        List<AccessibilityServiceInfo> enabled =
                am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK);
        for (AccessibilityServiceInfo info : enabled) {
            if (expected.flattenToString().equals(info.getId())
                    || expected.flattenToShortString().equals(info.getId())) {
                return true;
            }
        }
        return false;
    }

    private void requestBatteryOptimizationExemption() {
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm != null && !pm.isIgnoringBatteryOptimizations(getPackageName())) {
            Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } else {
            appendLog("Battery optimization already ignored. On Tecno HiOS/One UI, also enable Auto-start in Phone Master/Device Care.");
        }
    }

    private void requestAllNeededPermissions() {
        List<String> perms = new ArrayList<>();
        perms.add(Manifest.permission.RECEIVE_SMS);
        perms.add(Manifest.permission.READ_SMS);
        perms.add(Manifest.permission.SEND_SMS);
        perms.add(Manifest.permission.CALL_PHONE);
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

    private void appendLog(String line) {
        String existing = tvActivityLog.getText() != null ? tvActivityLog.getText().toString() : "";
        String updated = "> " + line + "\n" + existing;
        if (updated.length() > 3500) {
            updated = updated.substring(0, 3500);
        }
        tvActivityLog.setText(updated);
    }
}
