package org.telegram.messenger.hihigram;

import android.text.TextUtils;

import org.json.JSONObject;
import org.telegram.tgnet.TLRPC;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/**
 * P2-12 Profile/header small features: custom app title, group contacts first,
 * user-id date estimation and observed last-seen fallback store.
 */
public final class HihigramProfileHeader {
    private static final String OBSERVED_KEY = "HihigramObservedLastSeenMap";
    private HihigramProfileHeader() {
    }

    public static String customAppTitle() {
        String value = HihigramPrefs.getString(HihigramFeatureKeys.PROFILE_CUSTOM_APP_TITLE, "");
        if (value == null) {
            return "";
        }
        value = value.trim();
        return value.length() > 32 ? value.substring(0, 32) : value;
    }

    public static String appIdentityName() {
        String value = HihigramPrefs.getString(HihigramFeatureKeys.PROFILE_APP_IDENTITY_NAME, "");
        return value == null ? "" : value.trim();
    }

    public static boolean groupContactsFirst() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.PROFILE_GROUP_CONTACTS_FIRST, false);
    }

    public static boolean idDateEstimator() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.PROFILE_ID_DATE_ESTIMATOR, false);
    }

    public static boolean observedLastSeen() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.PROFILE_OBSERVED_LAST_SEEN, false);
    }

    public static String lastSeenSource() {
        String value = HihigramPrefs.getString(HihigramFeatureKeys.PROFILE_LAST_SEEN_SOURCE, "id_estimate");
        if ("observed".equals(value) || "both".equals(value)) {
            return value;
        }
        return "id_estimate";
    }

    /** Returns an estimated registration date line for a user id, or empty if disabled. */
    public static String estimateRegistrationLine(long userId) {
        if (!idDateEstimator() || userId <= 0) {
            return "";
        }
        try {
            String value = tw.nekomimi.nekogram.helpers.ProfileDateHelper.getUserTime(userId);
            return "ID " + userId + " · " + value;
        } catch (Throwable t) {
            return "";
        }
    }

    /** Records the last time a user was observed online (day precision). */
    public static void observeUser(long userId, int expiresUnix) {
        if (!observedLastSeen() || userId == 0 || expiresUnix <= 0) {
            return;
        }
        try {
            JSONObject map = new JSONObject(HihigramPrefs.getString(OBSERVED_KEY, "{}"));
            long previous = map.optLong(String.valueOf(userId), 0);
            long candidate = expiresUnix * 1000L;
            if (candidate > previous) {
                map.put(String.valueOf(userId), candidate);
                HihigramPrefs.setString(OBSERVED_KEY, map.toString());
            }
        } catch (Throwable ignored) {
        }
    }

    public static long getObservedLastSeen(long userId) {
        try {
            JSONObject map = new JSONObject(HihigramPrefs.getString(OBSERVED_KEY, "{}"));
            return map.optLong(String.valueOf(userId), 0);
        } catch (Throwable t) {
            return 0;
        }
    }

    public static String formatObserved(long millis) {
        if (millis <= 0) {
            return "";
        }
        return new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
                .format(new java.util.Date(millis));
    }

    /** Comparator boost so contacts sort before non-contacts when enabled. */
    public static int contactPriority(TLRPC.User user) {
        if (!groupContactsFirst() || user == null) {
            return 0;
        }
        if (user.self) {
            return 2;
        }
        return user.contact ? 1 : 0;
    }

    public static boolean shouldShowObservedFor(TLRPC.User user) {
        return observedLastSeen() && user != null && user.status != null && user.status.expires <= 0;
    }

    public static String lastSeenFallback(TLRPC.User user) {
        if (user == null) {
            return "";
        }
        if (shouldShowObservedFor(user)) {
            long observed = getObservedLastSeen(user.id);
            if (observed > 0) {
                return formatObserved(observed);
            }
        }
        if (idDateEstimator()) {
            return estimateRegistrationLine(user.id);
        }
        return "";
    }

    public static String sanitizeTitle(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        return trimmed.length() > 32 ? trimmed.substring(0, 32) : trimmed;
    }

    public static String exportObserved() {
        return HihigramPrefs.getString(OBSERVED_KEY, "{}");
    }

    public static boolean clearObserved() {
        HihigramPrefs.setString(OBSERVED_KEY, "{}");
        return true;
    }

    public static boolean hasCustomTitle() {
        return !TextUtils.isEmpty(customAppTitle());
    }
}
