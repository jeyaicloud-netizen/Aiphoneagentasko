package com.aiagent.autonomous;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.telecom.PhoneAccount;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;
import android.telephony.SmsManager;
import android.telephony.SubscriptionInfo;
import android.telephony.SubscriptionManager;

import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Dual-SIM resolution helper for Android 11+ (API 30-36).
 * Matches explicit SIM slot (SIM 1 / SIM 2), carrier hints (Safaricom / Ethio Telecom / ETC),
 * Ethiopian USSD carrier defaults (*704# Safaricom, *804#/*999# Ethio), or the saved user preference.
 */
public final class SimSelectorHelper {

    public static final int SIM_AUTO = 0;
    public static final int SIM_1 = 1;
    public static final int SIM_2 = 2;

    public static class SimChoice {
        public int slotNumber; // 1 or 2, or 0 if unresolved
        public int subscriptionId = SubscriptionManager.INVALID_SUBSCRIPTION_ID;
        public String label = "";
        public PhoneAccountHandle phoneAccountHandle;
    }

    private SimSelectorHelper() {
    }

    public static boolean hasPhoneStatePermission(Context context) {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE)
                == PackageManager.PERMISSION_GRANTED;
    }

    /**
     * Parses SIM hints from natural language prompts or AI output.
     * Examples: "sim 1", "safari", "safaricom", "sim 2", "etc", "ethio", "ethiotel".
     */
    public static String detectSimHintFromText(String... texts) {
        StringBuilder sb = new StringBuilder();
        if (texts != null) {
            for (String t : texts) {
                if (t != null) {
                    sb.append(' ').append(t);
                }
            }
        }
        String lower = sb.toString().toLowerCase(Locale.US);

        if (lower.contains("safaricom") || lower.contains("safari")
                || lower.matches(".*\\bsim\\s*1\\b.*")
                || lower.contains("sim1")
                || lower.contains("ሲም 1")
                || lower.contains("ሲም1")) {
            return "SIM1_OR_SAFARI";
        }

        if (lower.contains("ethiotel") || lower.contains("ethio") || lower.matches(".*\\betc\\b.*")
                || lower.matches(".*\\bsim\\s*2\\b.*")
                || lower.contains("sim2")
                || lower.contains("ሲም 2")
                || lower.contains("ሲም2")
                || lower.contains("hulet")) {
            return "SIM2_OR_ETC";
        }

        // Smart carrier defaults for well-known Ethiopian USSD codes when no SIM is specified
        if (lower.contains("*704#") || lower.contains("*700#") || lower.contains("*777#")) {
            return "CARRIER_SAFARI";
        }
        if (lower.contains("*804#") || lower.contains("*805#") || lower.contains("*999#") || lower.contains("*806#")) {
            return "CARRIER_ETC";
        }

        return "";
    }

    @SuppressLint("MissingPermission")
    public static List<SubscriptionInfo> getActiveSubscriptions(Context context) {
        List<SubscriptionInfo> result = new ArrayList<>();
        if (!hasPhoneStatePermission(context)) {
            return result;
        }
        SubscriptionManager sm = context.getSystemService(SubscriptionManager.class);
        if (sm == null) {
            return result;
        }
        List<SubscriptionInfo> list = sm.getActiveSubscriptionInfoList();
        if (list != null) {
            result.addAll(list);
        }
        return result;
    }

    public static String getSlotDisplayLabel(Context context, int oneBasedSlot) {
        List<SubscriptionInfo> subs = getActiveSubscriptions(context);
        for (SubscriptionInfo info : subs) {
            if (info.getSimSlotIndex() == oneBasedSlot - 1) {
                CharSequence name = info.getDisplayName();
                if (name == null || name.toString().trim().isEmpty()) {
                    name = info.getCarrierName();
                }
                if (name != null && !name.toString().trim().isEmpty()) {
                    return "SIM " + oneBasedSlot + " (" + name.toString().trim() + ")";
                }
            }
        }
        return "SIM " + oneBasedSlot;
    }

    @SuppressLint("MissingPermission")
    public static SimChoice resolveSimChoice(Context context, String explicitHint, String dialTarget) {
        SimChoice choice = new SimChoice();
        if (!hasPhoneStatePermission(context)) {
            return choice;
        }

        List<SubscriptionInfo> subs = getActiveSubscriptions(context);
        if (subs.isEmpty()) {
            return choice;
        }

        String hint = detectSimHintFromText(explicitHint, dialTarget);
        int savedPrefSlot = SecurePrefs.getPreferredSimSlot(context);

        SubscriptionInfo matchedSub = null;

        // 1. Match explicit carrier keyword in hint first (e.g. "safari" or "etc"/"ethio")
        if (hint.contains("SAFARI")) {
            matchedSub = findSubscriptionByCarrierKeyword(subs, "safari");
        } else if (hint.contains("ETC")) {
            matchedSub = findSubscriptionByCarrierKeyword(subs, "ethio", "etc");
        }

        // 2. Match explicit SIM slot from prompt ("sim 1" / "sim 2")
        if (matchedSub == null) {
            if (hint.startsWith("SIM1")) {
                matchedSub = findSubscriptionBySlot(subs, 0);
            } else if (hint.startsWith("SIM2")) {
                matchedSub = findSubscriptionBySlot(subs, 1);
            }
        }

        // 3. Fall back to user's saved Preferred SIM in the app (SIM 1 or SIM 2)
        if (matchedSub == null && (savedPrefSlot == SIM_1 || savedPrefSlot == SIM_2)) {
            matchedSub = findSubscriptionBySlot(subs, savedPrefSlot - 1);
        }

        // 4. In Auto mode, smart-match Ethiopian carrier prefixes (07 -> Safaricom, 09 -> Ethio) or default to first active SIM
        if (matchedSub == null) {
            String cleanDial = dialTarget != null ? dialTarget.replaceAll("[\\s()-]", "") : "";
            if (cleanDial.startsWith("07") || cleanDial.startsWith("+2517") || cleanDial.startsWith("2517")) {
                matchedSub = findSubscriptionByCarrierKeyword(subs, "safari");
            } else if (cleanDial.startsWith("09") || cleanDial.startsWith("+2519") || cleanDial.startsWith("2519")) {
                matchedSub = findSubscriptionByCarrierKeyword(subs, "ethio", "etc");
            }
        }
        if (matchedSub == null) {
            matchedSub = subs.get(0);
        }

        choice.slotNumber = matchedSub.getSimSlotIndex() + 1;
        choice.subscriptionId = matchedSub.getSubscriptionId();
        CharSequence disp = matchedSub.getDisplayName() != null ? matchedSub.getDisplayName() : matchedSub.getCarrierName();
        choice.label = disp != null && !disp.toString().trim().isEmpty()
                ? "SIM " + choice.slotNumber + " (" + disp.toString().trim() + ")"
                : "SIM " + choice.slotNumber;
        choice.phoneAccountHandle = findPhoneAccountHandleForSub(context, matchedSub);
        return choice;
    }

    @SuppressLint("MissingPermission")
    private static PhoneAccountHandle findPhoneAccountHandleForSub(Context context, SubscriptionInfo sub) {
        if (!hasPhoneStatePermission(context)) {
            return null;
        }
        TelecomManager tm = context.getSystemService(TelecomManager.class);
        if (tm == null) {
            return null;
        }
        List<PhoneAccountHandle> handles = tm.getCallCapablePhoneAccounts();
        if (handles == null || handles.isEmpty()) {
            return null;
        }

        String subIdStr = String.valueOf(sub.getSubscriptionId());
        String iccId = sub.getIccId() != null ? sub.getIccId().toLowerCase(Locale.US) : "";
        String carrierLower = sub.getCarrierName() != null ? sub.getCarrierName().toString().toLowerCase(Locale.US) : "";
        String dispLower = sub.getDisplayName() != null ? sub.getDisplayName().toString().toLowerCase(Locale.US) : "";

        // 1. Match handle ID with subscriptionId or ICCID
        for (PhoneAccountHandle handle : handles) {
            String id = handle.getId() != null ? handle.getId().toLowerCase(Locale.US) : "";
            if (id.equals(subIdStr) || (!iccId.isEmpty() && id.contains(iccId))) {
                return handle;
            }
        }

        // 2. Match PhoneAccount label with carrier / display name
        for (PhoneAccountHandle handle : handles) {
            PhoneAccount account = tm.getPhoneAccount(handle);
            if (account != null && account.getLabel() != null) {
                String labelLower = account.getLabel().toString().toLowerCase(Locale.US);
                if ((!carrierLower.isEmpty() && labelLower.contains(carrierLower))
                        || (!dispLower.isEmpty() && labelLower.contains(dispLower))) {
                    return handle;
                }
            }
        }

        // 3. Fallback by slot index ordering when handles match SIM slot count
        int slotIdx = sub.getSimSlotIndex();
        if (slotIdx >= 0 && slotIdx < handles.size()) {
            return handles.get(slotIdx);
        }
        return handles.get(0);
    }

    private static SubscriptionInfo findSubscriptionByCarrierKeyword(List<SubscriptionInfo> subs, String... keywords) {
        for (SubscriptionInfo info : subs) {
            String carrier = info.getCarrierName() != null ? info.getCarrierName().toString().toLowerCase(Locale.US) : "";
            String display = info.getDisplayName() != null ? info.getDisplayName().toString().toLowerCase(Locale.US) : "";
            for (String kw : keywords) {
                if (carrier.contains(kw) || display.contains(kw)) {
                    return info;
                }
            }
        }
        return null;
    }

    private static SubscriptionInfo findSubscriptionBySlot(List<SubscriptionInfo> subs, int slotIndex) {
        for (SubscriptionInfo info : subs) {
            if (info.getSimSlotIndex() == slotIndex) {
                return info;
            }
        }
        return null;
    }

    @SuppressLint("MissingPermission")
    public static boolean tryPlaceDirectCall(Context context, android.net.Uri telUri, SimChoice simChoice) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE)
                != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        TelecomManager tm = context.getSystemService(TelecomManager.class);
        if (tm != null && simChoice != null && simChoice.phoneAccountHandle != null) {
            try {
                Bundle extras = new Bundle();
                extras.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, simChoice.phoneAccountHandle);
                tm.placeCall(telUri, extras);
                return true;
            } catch (Exception ignored) {
            }
        }
        return false;
    }

    @SuppressWarnings("deprecation")
    public static SmsManager getSmsManagerForChoice(Context context, SimChoice simChoice) {
        int subId = simChoice != null ? simChoice.subscriptionId : SubscriptionManager.INVALID_SUBSCRIPTION_ID;
        if (subId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SmsManager base = context.getSystemService(SmsManager.class);
                if (base != null) {
                    return base.createForSubscriptionId(subId);
                }
            } else {
                return SmsManager.getSmsManagerForSubscriptionId(subId);
            }
        }
        return (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                ? context.getSystemService(SmsManager.class)
                : SmsManager.getDefault();
    }
}
