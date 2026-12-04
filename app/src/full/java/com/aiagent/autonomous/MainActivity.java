package com.aiagent.autonomous;

import android.Manifest;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.AlarmManager;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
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
import android.text.InputType;
import android.view.View;
import android.view.accessibility.AccessibilityManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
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
    private RadioButton rbSimAuto;
    private RadioButton rbSim1;
    private RadioButton rbSim2;
    private MaterialButton btnShellBridge;
    private MaterialCardView cardDevSetupGuide;
    private TextView tvDevGuideBody;

    private final ActivityResultLauncher<String[]> smsPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                updateStatusHeader();
                boolean allSmsGranted = Boolean.TRUE.equals(result.get(Manifest.permission.SEND_SMS));
                if (!allSmsGranted) {
                    appendLog("SMS blocked by Android Restricted Settings. Open App Info -> ⋮ -> Allow restricted settings.");
                    showRestrictedSettingsDialog();
                } else {
                    appendLog("SMS & all agent permissions granted.");
                }
            });

    private final ActivityResultLauncher<String[]> permissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                appendLog("Phone, Contacts & Dual-SIM permissions updated.");
                updateStatusHeader();
                requestMissingSmsPermissions();
            });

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

        LinearLayout layoutSimSelector = findViewById(R.id.layoutSimSelector);
        RadioGroup rgSimPreference = findViewById(R.id.rgSimPreference);
        rbSimAuto = findViewById(R.id.rbSimAuto);
        rbSim1 = findViewById(R.id.rbSim1);
        rbSim2 = findViewById(R.id.rbSim2);
        layoutSimSelector.setVisibility(View.VISIBLE);

        int savedSlot = SecurePrefs.getPreferredSimSlot(this);
        if (savedSlot == SimSelectorHelper.SIM_1) {
            rbSim1.setChecked(true);
        } else if (savedSlot == SimSelectorHelper.SIM_2) {
            rbSim2.setChecked(true);
        } else {
            rbSimAuto.setChecked(true);
        }

        rgSimPreference.setOnCheckedChangeListener((group, checkedId) -> {
            int slot = SimSelectorHelper.SIM_AUTO;
            if (checkedId == R.id.rbSim1) {
                slot = SimSelectorHelper.SIM_1;
            } else if (checkedId == R.id.rbSim2) {
                slot = SimSelectorHelper.SIM_2;
            }
            SecurePrefs.setPreferredSimSlot(this, slot);
            appendLog("Preferred SIM updated: " + (slot == 0 ? "Auto (Smart Carrier/Prompt)" : SimSelectorHelper.getSlotDisplayLabel(this, slot)));
        });

        MaterialButton btnSaveApiKey = findViewById(R.id.btnSaveApiKey);
        MaterialButton btnRunGoalNow = findViewById(R.id.btnRunGoalNow);
        MaterialButton btnScheduleTasks = findViewById(R.id.btnScheduleTasks);
        MaterialButton btnAccessibilitySetup = findViewById(R.id.btnAccessibilitySetup);
        MaterialButton btnBatterySetup = findViewById(R.id.btnBatterySetup);
        MaterialButton btnRuntimePerms = findViewById(R.id.btnRuntimePerms);
        btnShellBridge = findViewById(R.id.btnShellBridge);
        btnShellBridge.setVisibility(View.VISIBLE);
        btnShellBridge.setOnClickListener(v -> activateShellBridgeFlow());

        cardDevSetupGuide = findViewById(R.id.cardDevSetupGuide);
        tvDevGuideBody = findViewById(R.id.tvDevGuideBody);
        MaterialButton btnOpenAboutPhoneGuide = findViewById(R.id.btnOpenAboutPhoneGuide);
        MaterialButton btnDismissDevGuide = findViewById(R.id.btnDismissDevGuide);
        btnOpenAboutPhoneGuide.setOnClickListener(v -> openAboutPhoneWithGuide());
        btnDismissDevGuide.setOnClickListener(v -> {
            SecurePrefs.setAwaitingDevOptionsSetup(this, false);
            LocalShellBridge.cancelDeveloperGuideNotification(this);
            cardDevSetupGuide.setVisibility(View.GONE);
        });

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
        checkDevOptionsResumeProgress();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        LocalShellBridge.stopPairingDiscovery();
        unregisterReceiver(logReceiver);
    }

    private void updateStatusHeader() {
        boolean active = SecurePrefs.isAgentEnabled(this);
        boolean accessEnabled = isAccessibilityServiceEnabled();
        boolean bridgeActive = LocalShellBridge.isConnected(this);
        tvAgentStatus.setText("Full Agent: " + (active ? "Enabled" : "Stopped")
                + " | Accessibility: " + (accessEnabled ? "Connected" : "Disabled")
                + " | Bridge: " + (bridgeActive ? "Active" : "Ready"));
        btnShellBridge.setText(bridgeActive
                ? "4. Shell Bridge: Active (SMS, Access & Battery Unlocked)"
                : "4. Activate Built-in Shell Bridge (Auto-Unlock)");
        rbSim1.setText(SimSelectorHelper.getSlotDisplayLabel(this, SimSelectorHelper.SIM_1));
        rbSim2.setText(SimSelectorHelper.getSlotDisplayLabel(this, SimSelectorHelper.SIM_2));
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
        List<String> corePerms = new ArrayList<>();
        corePerms.add(Manifest.permission.CALL_PHONE);
        corePerms.add(Manifest.permission.READ_CONTACTS);
        corePerms.add(Manifest.permission.READ_PHONE_STATE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            corePerms.add(Manifest.permission.POST_NOTIFICATIONS);
        }

        List<String> missingCore = new ArrayList<>();
        for (String p : corePerms) {
            if (ContextCompat.checkSelfPermission(this, p) != PackageManager.PERMISSION_GRANTED) {
                missingCore.add(p);
            }
        }
        if (!missingCore.isEmpty()) {
            permissionLauncher.launch(missingCore.toArray(new String[0]));
        } else {
            requestMissingSmsPermissions();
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

    private void requestMissingSmsPermissions() {
        List<String> smsPerms = new ArrayList<>();
        smsPerms.add(Manifest.permission.RECEIVE_SMS);
        smsPerms.add(Manifest.permission.READ_SMS);
        smsPerms.add(Manifest.permission.SEND_SMS);

        List<String> missingSms = new ArrayList<>();
        for (String p : smsPerms) {
            if (ContextCompat.checkSelfPermission(this, p) != PackageManager.PERMISSION_GRANTED) {
                missingSms.add(p);
            }
        }
        if (!missingSms.isEmpty()) {
            smsPermissionLauncher.launch(missingSms.toArray(new String[0]));
        } else {
            appendLog("All Phone, SMS & Dual-SIM permissions already granted.");
        }
    }

    private void showRestrictedSettingsDialog() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Unlock Restricted Settings")
                .setMessage("To enable SMS and Accessibility on Android 15+, choose:\n\n"
                        + "• Option A: Tap 'Open App Info' -> ⋮ (top-right) -> 'Allow restricted settings'\n"
                        + "• Option B: Use Built-in Shell Bridge (Wireless Debugging) to unlock everything automatically.")
                .setPositiveButton("Open App Info", (dialog, which) -> {
                    Intent appInfo = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + getPackageName()));
                    startActivity(appInfo);
                })
                .setNeutralButton("Activate Shell Bridge", (dialog, which) -> activateShellBridgeFlow())
                .setNegativeButton("Later", null)
                .show();
    }

    private void activateShellBridgeFlow() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            permissionLauncher.launch(new String[]{Manifest.permission.POST_NOTIFICATIONS});
        }

        appendLog("Checking Wireless Debugging Shell Bridge...");
        LocalShellBridge.tryAutoConnectAndUnlock(this, new LocalShellBridge.ShellCallback() {
            @Override
            public void onActivated(String summary) {
                runOnUiThread(() -> {
                    appendLog(summary);
                    updateStatusHeader();
                    Toast.makeText(MainActivity.this, "Shell Bridge Active!", Toast.LENGTH_SHORT).show();
                });
            }

            @Override
            public void onNeedsSetup(boolean developerOptionsEnabled) {
                runOnUiThread(() -> {
                    if (!developerOptionsEnabled) {
                        updateDevGuideCard(false);
                        new MaterialAlertDialogBuilder(MainActivity.this)
                                .setTitle("Enable Developer Options Once")
                                .setMessage("Android security requires tapping 'Build number' yourself once:\n\n"
                                        + "1. Tap 'Open About Phone' below (a reminder notification stays visible in your shade)\n"
                                        + "2. Tecno HiOS: My Phone -> Build number (7x)\n"
                                        + "   Samsung: About phone -> Software info -> Build number (7x)\n"
                                        + "3. Return here — Step 2 will start automatically.")
                                .setPositiveButton("Open About Phone", (d, w) -> openAboutPhoneWithGuide())
                                .setNegativeButton("Cancel", null)
                                .show();
                        return;
                    }

                    LocalShellBridge.startPairingDiscoveryAndNotification(MainActivity.this);
                    new MaterialAlertDialogBuilder(MainActivity.this)
                            .setTitle("Activate Built-in Shell Bridge")
                            .setMessage("Notification ready! Follow 3 quick steps (once per device):\n\n"
                                    + "1. Tap 'Open Developer Options' below\n"
                                    + "2. Turn ON 'Wireless debugging' -> tap 'Pair device with pairing code'\n"
                                    + "3. Pull down the notification shade, type the 6-digit code in our notification & press Send!")
                            .setPositiveButton("Open Developer Options", (d, w) ->
                                    startActivity(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)))
                            .setNeutralButton("Enter Code Here", (d, w) -> showManualPairingCodeDialog())
                            .setNegativeButton("Cancel", (d, w) -> LocalShellBridge.stopPairingDiscovery())
                            .show();
                });
            }

            @Override
            public void onError(String message) {
                runOnUiThread(() -> appendLog("Shell Bridge Error: " + message));
            }
        });
    }

    private void showManualPairingCodeDialog() {
        final EditText input = new EditText(this);
        input.setHint("e.g. 482910 (or PORT CODE)");
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        input.setPadding(pad, pad, pad, pad);

        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null && cm.hasPrimaryClip()) {
            ClipData clip = cm.getPrimaryClip();
            if (clip != null && clip.getItemCount() > 0 && clip.getItemAt(0).getText() != null) {
                String clipText = clip.getItemAt(0).getText().toString().trim();
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\b(\\d{6})\\b").matcher(clipText);
                if (m.find()) {
                    input.setText(m.group(1));
                }
            }
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("Wireless Debugging Pairing Code")
                .setMessage("Enter the 6-digit code shown under 'Pair device with pairing code' (port is auto-detected via mDNS):")
                .setView(input)
                .setPositiveButton("Pair & Unlock", (dialog, which) -> {
                    String raw = input.getText() != null ? input.getText().toString().trim() : "";
                    appendLog("Pairing built-in Shell Bridge...");
                    LocalShellBridge.pairAndUnlock(this, raw, -1, new LocalShellBridge.ShellCallback() {
                        @Override
                        public void onActivated(String summary) {
                            runOnUiThread(() -> {
                                appendLog(summary);
                                updateStatusHeader();
                                Toast.makeText(MainActivity.this, "Shell Bridge Active!", Toast.LENGTH_SHORT).show();
                            });
                        }

                        @Override
                        public void onNeedsSetup(boolean developerOptionsEnabled) {
                            runOnUiThread(() -> appendLog("Ensure Wireless Debugging is ON."));
                        }

                        @Override
                        public void onError(String message) {
                            runOnUiThread(() -> appendLog("Pairing Error: " + message));
                        }
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void openAboutPhoneWithGuide() {
        SecurePrefs.setAwaitingDevOptionsSetup(this, true);
        updateDevGuideCard(false);
        LocalShellBridge.showDeveloperGuideNotification(this);
        appendLog("Opening About Phone — tap 'Build number' 7 times, then return here.");
        try {
            startActivity(new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS));
        } catch (Exception e) {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        }
    }

    private void checkDevOptionsResumeProgress() {
        if (!SecurePrefs.isAwaitingDevOptionsSetup(this)) {
            if (LocalShellBridge.isDeveloperOptionsEnabled(this) && cardDevSetupGuide != null) {
                cardDevSetupGuide.setVisibility(View.GONE);
            }
            return;
        }
        if (LocalShellBridge.isDeveloperOptionsEnabled(this)) {
            SecurePrefs.setAwaitingDevOptionsSetup(this, false);
            LocalShellBridge.cancelDeveloperGuideNotification(this);
            if (cardDevSetupGuide != null) {
                cardDevSetupGuide.setVisibility(View.GONE);
            }
            appendLog("Developer Options enabled! Continuing to Wireless Debugging pairing...");
            activateShellBridgeFlow();
        } else {
            updateDevGuideCard(true);
        }
    }

    private void updateDevGuideCard(boolean returnedIncomplete) {
        if (cardDevSetupGuide == null || tvDevGuideBody == null) return;
        cardDevSetupGuide.setVisibility(View.VISIBLE);
        String prefix = returnedIncomplete
                ? "Status: Developer Options is still OFF (tap 'Build number' 7 times until 'You are now a developer!' appears).\n\n"
                : "Status: Waiting for Developer Options...\n\n";
        tvDevGuideBody.setText(prefix
                + "• Tecno HiOS: My Phone -> tap 'Build number' 7 times\n"
                + "• Samsung One UI: About phone -> Software information -> tap 'Build number' 7 times\n"
                + "• Return here after enabling and Step 2 starts automatically.");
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
