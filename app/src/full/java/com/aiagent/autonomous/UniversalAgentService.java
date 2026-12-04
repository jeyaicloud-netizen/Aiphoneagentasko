package com.aiagent.autonomous;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Path;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.ContactsContract;
import android.provider.Settings;
import android.telecom.TelecomManager;
import android.telephony.SmsManager;
import android.text.InputType;
import android.util.DisplayMetrics;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

public class UniversalAgentService extends AccessibilityService {

    private static final int MAX_STEPS_PER_GOAL = 15;
    private static final long STEP_DELAY_MS = 1800L;

    // =========================================================================
    // CRITICAL LOCAL PRIVACY GUARDRAILS (HARDCODED — NEVER SENT TO CLOUD)
    // =========================================================================
    private static final Set<String> EXACT_BLOCKED_PACKAGES = new HashSet<>(Arrays.asList(
            "com.combanketh.mobilebanking",
            "cn.tydic.ethiopay"
    ));

    private static final String[] BLOCKED_PACKAGE_KEYWORDS = new String[]{
            "bank", "wallet", "pay", "authenticator", "settings"
    };

    private static final Pattern OTP_PIN_PATTERN = Pattern.compile("(?<![:\\d])\\d{4,8}(?!\\d)");
    // =========================================================================

    private static WeakReference<UniversalAgentService> instanceRef = new WeakReference<>(null);

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final GeminiAgentController geminiController = new GeminiAgentController();

    private final List<AccessibilityNodeInfo> indexedNodes = new ArrayList<>();
    private final List<String> actionHistory = new ArrayList<>();

    private volatile boolean isRunningGoal = false;
    private volatile boolean stepInFlight = false;
    private String activeGoal = "";
    private int currentStepCount = 0;

    public static UniversalAgentService getInstance() {
        return instanceRef.get();
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instanceRef = new WeakReference<>(this);
        SecurePrefs.emitLog(this, "Accessibility Service connected.");
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) {
            return;
        }
        CharSequence pkgSeq = event.getPackageName();
        String pkg = pkgSeq != null ? pkgSeq.toString() : "";
        if (isPackageSensitiveAndBlocked(pkg) && isRunningGoal) {
            SecurePrefs.emitLog(this, "PRIVACY GUARD: Blocked sensitive app (" + pkg + "). Paused reading & API calls.");
        }
    }

    @Override
    public void onInterrupt() {
        stopGoal("Accessibility service interrupted.");
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        stopGoal("Accessibility service destroyed.");
        executor.shutdownNow();
        instanceRef.clear();
    }

    public void startGoal(String goal) {
        if (!SecurePrefs.isAgentEnabled(this)) {
            SecurePrefs.emitLog(this, "Agent toggle is OFF. Enable the toggle first.");
            return;
        }
        if (goal == null || goal.trim().isEmpty()) {
            SecurePrefs.emitLog(this, "Empty goal ignored.");
            return;
        }
        mainHandler.removeCallbacksAndMessages(null);
        this.activeGoal = goal.trim();
        this.currentStepCount = 0;
        this.actionHistory.clear();
        this.isRunningGoal = true;
        this.stepInFlight = false;
        SecurePrefs.emitLog(this, "Started goal: " + this.activeGoal);
        scheduleNextStep(400L);
    }

    public void stopGoal(String reason) {
        isRunningGoal = false;
        stepInFlight = false;
        mainHandler.removeCallbacksAndMessages(null);
        clearIndexedNodes();
        if (reason != null && !reason.isEmpty()) {
            SecurePrefs.emitLog(this, "Stopped: " + reason);
        }
    }

    private void scheduleNextStep(long delayMs) {
        if (!isRunningGoal) {
            return;
        }
        mainHandler.postDelayed(this::executeSeeThinkActStep, delayMs);
    }

    private void executeSeeThinkActStep() {
        if (!isRunningGoal || stepInFlight || !SecurePrefs.isAgentEnabled(this)) {
            return;
        }
        if (currentStepCount >= MAX_STEPS_PER_GOAL) {
            stopGoal("Reached max step limit (" + MAX_STEPS_PER_GOAL + ").");
            return;
        }

        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) {
            SecurePrefs.emitLog(this, "Waiting for active window...");
            scheduleNextStep(1200L);
            return;
        }

        String foregroundPkg = root.getPackageName() != null ? root.getPackageName().toString() : "";

        if (isPackageSensitiveAndBlocked(foregroundPkg)) {
            SecurePrefs.emitLog(this, "PRIVACY GUARD: Sensitive app detected (" + foregroundPkg + "). Screen reading & Gemini calls blocked.");
            clearIndexedNodes();
            scheduleNextStep(2500L);
            return;
        }

        clearIndexedNodes();
        StringBuilder uiDump = new StringBuilder();
        traverseAndRedactNodes(root, uiDump, 0);
        final String sanitizedUi = uiDump.toString();
        final String apiKey = SecurePrefs.getApiKey(this);

        if (apiKey.isEmpty()) {
            stopGoal("Missing Gemini API Key.");
            return;
        }

        try {
            NativeCryptoBridge.verifyAlgebraicState(foregroundPkg + ":" + sanitizedUi.length(), System.currentTimeMillis());
        } catch (UnsatisfiedLinkError ignored) {
        }

        stepInFlight = true;
        currentStepCount++;

        executor.execute(() -> {
            try {
                GeminiAgentController.AgentAction action = geminiController.decideNextAction(
                        apiKey, activeGoal, foregroundPkg, sanitizedUi, actionHistory
                );
                mainHandler.post(() -> {
                    stepInFlight = false;
                    if (!isRunningGoal) {
                        return;
                    }
                    AccessibilityNodeInfo latestRoot = getRootInActiveWindow();
                    String latestPkg = (latestRoot != null && latestRoot.getPackageName() != null)
                            ? latestRoot.getPackageName().toString() : foregroundPkg;
                    if (isPackageSensitiveAndBlocked(latestPkg)) {
                        SecurePrefs.emitLog(this, "PRIVACY GUARD: Sensitive app opened during inference (" + latestPkg + "). Action aborted.");
                        scheduleNextStep(2500L);
                        return;
                    }
                    performAgentAction(action);
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    stepInFlight = false;
                    SecurePrefs.emitLog(this, "Gemini error: " + e.getMessage());
                    stopGoal("Aborted due to API error.");
                });
            }
        });
    }

    private boolean isPackageSensitiveAndBlocked(String packageName) {
        if (packageName == null || packageName.trim().isEmpty()) {
            return false;
        }
        String lower = packageName.toLowerCase(Locale.US);
        if (EXACT_BLOCKED_PACKAGES.contains(lower)) {
            return true;
        }
        for (String keyword : BLOCKED_PACKAGE_KEYWORDS) {
            if (lower.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private void traverseAndRedactNodes(AccessibilityNodeInfo node, StringBuilder out, int depth) {
        if (node == null || indexedNodes.size() >= 120 || depth > 24) {
            return;
        }
        if (!node.isVisibleToUser()) {
            return;
        }

        boolean isPasswordNode = node.isPassword() || isPasswordInputType(node.getInputType());

        String rawText = node.getText() != null ? node.getText().toString() : "";
        String rawDesc = node.getContentDescription() != null ? node.getContentDescription().toString() : "";
        String rawHint = node.getHintText() != null ? node.getHintText().toString() : "";

        String safeText = isPasswordNode ? "[REDACTED_PASSWORD]" : redactOtpAndPin(rawText);
        String safeDesc = isPasswordNode ? "[REDACTED_PASSWORD]" : redactOtpAndPin(rawDesc);
        String safeHint = isPasswordNode ? "[REDACTED_PASSWORD]" : redactOtpAndPin(rawHint);

        boolean interactive = node.isClickable() || node.isEditable() || node.isScrollable() || node.isCheckable();
        boolean hasText = !safeText.isEmpty() || !safeDesc.isEmpty() || !safeHint.isEmpty();

        if (interactive || hasText) {
            int idx = indexedNodes.size();
            indexedNodes.add(node);

            String cls = node.getClassName() != null ? node.getClassName().toString() : "View";
            int dot = cls.lastIndexOf('.');
            String shortCls = dot >= 0 ? cls.substring(dot + 1) : cls;

            out.append("[").append(idx).append("] ").append(shortCls);
            if (!safeText.isEmpty()) out.append(" text=\"").append(safeText).append("\"");
            if (!safeDesc.isEmpty()) out.append(" desc=\"").append(safeDesc).append("\"");
            if (!safeHint.isEmpty()) out.append(" hint=\"").append(safeHint).append("\"");
            if (node.isClickable()) out.append(" [clickable]");
            if (node.isEditable()) out.append(" [editable]");
            if (node.isScrollable()) out.append(" [scrollable]");
            out.append("\n");
        }

        for (int i = 0; i < node.getChildCount(); i++) {
            traverseAndRedactNodes(node.getChild(i), out, depth + 1);
        }
    }

    private boolean isPasswordInputType(int inputType) {
        int variation = inputType & InputType.TYPE_MASK_VARIATION;
        int klass = inputType & InputType.TYPE_MASK_CLASS;
        if (klass == InputType.TYPE_CLASS_TEXT) {
            return variation == InputType.TYPE_TEXT_VARIATION_PASSWORD
                    || variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    || variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD;
        }
        if (klass == InputType.TYPE_CLASS_NUMBER) {
            return variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD;
        }
        return false;
    }

    private String redactOtpAndPin(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        return OTP_PIN_PATTERN.matcher(input).replaceAll("[REDACTED_OTP]");
    }

    private void performAgentAction(GeminiAgentController.AgentAction action) {
        String act = action.action;
        SecurePrefs.emitLog(this, "Step " + currentStepCount + ": " + act + " (" + action.reason + ")");
        actionHistory.add(act + ":" + action.nodeIndex + ":" + action.target);

        switch (act) {
            case "CLICK":
                performClickOnNode(action.nodeIndex, action.text);
                scheduleNextStep(STEP_DELAY_MS);
                break;

            case "TYPE":
                performTypeOnNode(action.nodeIndex, action.text);
                scheduleNextStep(STEP_DELAY_MS);
                break;

            case "SCROLL":
                performScrollForward(action.nodeIndex);
                scheduleNextStep(STEP_DELAY_MS);
                break;

            case "OPEN_URL":
                openUrlInBrowser(action.target);
                scheduleNextStep(2500L);
                break;

            case "SEARCH_APP":
                openPlayStoreSearch(action.target);
                scheduleNextStep(2500L);
                break;

            case "CALL":
                placePhoneCall(action.target, activeGoal);
                stopGoal("Initiated phone call to " + action.target);
                break;

            case "SEND_SMS":
                sendAutomatedSms(action.target, action.text, activeGoal);
                stopGoal("Sent SMS to " + action.target);
                break;

            case "TOGGLE_DATA":
                openInternetPanel();
                stopGoal("Opened Internet connectivity panel.");
                break;

            case "BACK":
                performGlobalAction(GLOBAL_ACTION_BACK);
                scheduleNextStep(STEP_DELAY_MS);
                break;

            case "HOME":
                performGlobalAction(GLOBAL_ACTION_HOME);
                scheduleNextStep(STEP_DELAY_MS);
                break;

            case "WAIT":
                scheduleNextStep(2000L);
                break;

            case "DONE":
                stopGoal("Completed: " + action.reason);
                break;

            default:
                scheduleNextStep(STEP_DELAY_MS);
                break;
        }
    }

    private void performClickOnNode(int index, String fallbackText) {
        AccessibilityNodeInfo target = (index >= 0 && index < indexedNodes.size()) ? indexedNodes.get(index) : null;
        if (target == null && fallbackText != null && !fallbackText.isEmpty()) {
            for (AccessibilityNodeInfo node : indexedNodes) {
                CharSequence t = node.getText();
                if (t != null && t.toString().equalsIgnoreCase(fallbackText)) {
                    target = node;
                    break;
                }
            }
        }
        if (target == null) {
            SecurePrefs.emitLog(this, "Click target node not found.");
            return;
        }
        AccessibilityNodeInfo clickable = target;
        while (clickable != null && !clickable.isClickable()) {
            clickable = clickable.getParent();
        }
        boolean clicked = clickable != null && clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        if (!clicked) {
            Rect bounds = new Rect();
            target.getBoundsInScreen(bounds);
            dispatchTapGesture(bounds.centerX(), bounds.centerY());
        }
    }

    private void performTypeOnNode(int index, String text) {
        AccessibilityNodeInfo target = (index >= 0 && index < indexedNodes.size()) ? indexedNodes.get(index) : null;
        if (target == null) {
            for (AccessibilityNodeInfo node : indexedNodes) {
                if (node.isEditable()) {
                    target = node;
                    break;
                }
            }
        }
        if (target != null && !target.isPassword()) {
            target.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
            Bundle args = new Bundle();
            args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
            target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args);
        }
    }

    private void performScrollForward(int index) {
        AccessibilityNodeInfo target = (index >= 0 && index < indexedNodes.size()) ? indexedNodes.get(index) : null;
        if (target != null && target.isScrollable()) {
            if (target.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)) {
                return;
            }
        }
        for (AccessibilityNodeInfo node : indexedNodes) {
            if (node.isScrollable() && node.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)) {
                return;
            }
        }
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int x = dm.widthPixels / 2;
        Path path = new Path();
        path.moveTo(x, dm.heightPixels * 0.72f);
        path.lineTo(x, dm.heightPixels * 0.28f);
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, 320))
                .build();
        dispatchGesture(gesture, null, null);
    }

    private void dispatchTapGesture(float x, float y) {
        if (x <= 0 || y <= 0) return;
        Path path = new Path();
        path.moveTo(x, y);
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, 80))
                .build();
        dispatchGesture(gesture, null, null);
    }

    public void openUrlInBrowser(String url) {
        if (url == null || url.trim().isEmpty()) return;
        String cleanUrl = url.trim();
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            cleanUrl = "https://" + cleanUrl;
        }
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
    }

    public void openPlayStoreSearch(String appName) {
        if (appName == null || appName.trim().isEmpty()) return;
        Intent intent = new Intent(Intent.ACTION_VIEW,
                Uri.parse("market://search?q=" + Uri.encode(appName.trim()) + "&c=apps"));
        intent.setPackage("com.android.vending");
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(intent);
        } catch (Exception e) {
            openUrlInBrowser("https://play.google.com/store/search?q=" + Uri.encode(appName.trim()) + "&c=apps");
        }
    }

    public void placePhoneCall(String target) {
        placePhoneCall(target, activeGoal);
    }

    public void placePhoneCall(String target, String simHint) {
        String number = resolvePhoneNumber(target);
        if (number == null || number.isEmpty()) {
            SecurePrefs.emitLog(this, "Could not resolve phone number for: " + target);
            return;
        }
        boolean canCall = checkSelfPermission(android.Manifest.permission.CALL_PHONE)
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
        Uri telUri = Uri.parse("tel:" + Uri.encode(number));
        SimSelectorHelper.SimChoice simChoice = SimSelectorHelper.resolveSimChoice(this, simHint, number);

        if (canCall && SimSelectorHelper.tryPlaceDirectCall(this, telUri, simChoice)) {
            SecurePrefs.emitLog(this, "Auto-called " + number + " via " + simChoice.label);
            return;
        }

        Intent intent = new Intent(canCall ? Intent.ACTION_CALL : Intent.ACTION_DIAL, telUri);
        if (canCall && simChoice.phoneAccountHandle != null) {
            intent.putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, simChoice.phoneAccountHandle);
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        if (!simChoice.label.isEmpty()) {
            SecurePrefs.emitLog(this, "Called " + number + " via " + simChoice.label);
        }
    }

    public void sendAutomatedSms(String target, String message) {
        sendAutomatedSms(target, message, activeGoal);
    }

    public void sendAutomatedSms(String target, String message, String simHint) {
        String number = resolvePhoneNumber(target);
        if (number == null || number.isEmpty() || message == null || message.trim().isEmpty()) {
            SecurePrefs.emitLog(this, "Cannot send SMS: invalid recipient or empty message.");
            return;
        }
        SimSelectorHelper.SimChoice simChoice = SimSelectorHelper.resolveSimChoice(this, simHint, number + " " + message);
        SmsManager smsManager = SimSelectorHelper.getSmsManagerForChoice(this, simChoice);
        if (smsManager != null) {
            ArrayList<String> parts = smsManager.divideMessage(message.trim());
            smsManager.sendMultipartTextMessage(number, null, parts, null, null);
            String via = !simChoice.label.isEmpty() ? " via " + simChoice.label : "";
            SecurePrefs.emitLog(this, "SMS sent to " + number + via);
        }
    }

    public void openInternetPanel() {
        Intent intent = new Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
    }

    private String resolvePhoneNumber(String target) {
        String extracted = QuantumCryptoEngine.extractDialOrUssdTarget(target);
        if (extracted.isEmpty()) return "";
        if (extracted.matches("^[+\\d*#\\s()-]{2,}$")) {
            return extracted.replaceAll("[\\s()-]", "");
        }
        if (checkSelfPermission(android.Manifest.permission.READ_CONTACTS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return "";
        }
        Uri uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI;
        String[] projection = {ContactsContract.CommonDataKinds.Phone.NUMBER};
        String selection = ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " LIKE ?";
        String[] args = {"%" + extracted + "%"};
        try (Cursor cursor = getContentResolver().query(uri, projection, selection, args, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                return cursor.getString(0);
            }
        } catch (Exception ignored) {
        }
        return "";
    }

    private void clearIndexedNodes() {
        indexedNodes.clear();
    }
}
