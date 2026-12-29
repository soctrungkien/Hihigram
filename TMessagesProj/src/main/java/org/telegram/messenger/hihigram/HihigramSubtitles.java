package org.telegram.messenger.hihigram;

import android.text.TextUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/**
 * Speech &amp; Subtitles offline (new idea 13): offline/online subtitle mode,
 * language, provider, auto-transcribe/translate and SRT/VTT cue parsing.
 */
public final class HihigramSubtitles {
    public static final String MODE_OFFLINE = "offline";
    public static final String MODE_SYSTEM = "system";
    public static final String MODE_ONLINE = "online";
    public static final String PROVIDER_SYSTEM = "system";
    public static final String PROVIDER_AI = "ai";
    public static final String PROVIDER_VOSK = "vosk";

    public static final class Cue {
        public long startMs;
        public long endMs;
        public String text = "";
    }

    private HihigramSubtitles() {
    }

    public static boolean isEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SUB2_ENABLED, false);
    }

    public static String mode() {
        String value = HihigramPrefs.getString(HihigramFeatureKeys.SUB2_MODE, MODE_OFFLINE);
        if (MODE_SYSTEM.equals(value) || MODE_ONLINE.equals(value)) {
            return value;
        }
        return MODE_OFFLINE;
    }

    public static String language() {
        String value = HihigramPrefs.getString(HihigramFeatureKeys.SUB2_LANGUAGE, "");
        return TextUtils.isEmpty(value) ? "auto" : value;
    }

    public static boolean autoTranscribe() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SUB2_AUTO_TRANSCRIBE, false);
    }

    public static String provider() {
        String value = HihigramPrefs.getString(HihigramFeatureKeys.SUB2_PROVIDER, PROVIDER_SYSTEM);
        if (PROVIDER_AI.equals(value) || PROVIDER_VOSK.equals(value)) {
            return value;
        }
        return PROVIDER_SYSTEM;
    }

    public static boolean autoTranslate() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SUB2_AUTO_TRANSLATE, false);
    }

    public static int fontSize() {
        try {
            return Math.max(10, Math.min(42, Integer.parseInt(
                    HihigramPrefs.getString(HihigramFeatureKeys.SUB2_FONT_SIZE, "16").trim())));
        } catch (Exception e) {
            return 16;
        }
    }

    private static final Pattern TIME_LINE = Pattern.compile(
            "(\\d{1,2}:\\d{2}(?::\\d{2})?(?:[.,]\\d{1,3})?)\\s*-->\\s*(\\d{1,2}:\\d{2}(?::\\d{2})?(?:[.,]\\d{1,3})?)");

    public static long parseTime(String value) {
        if (value == null) {
            return 0;
        }
        String normalized = value.trim().replace(',', '.');
        String[] parts = normalized.split(":");
        try {
            long ms = 0;
            if (parts.length == 3) {
                ms += Long.parseLong(parts[0]) * 3600000L;
                ms += Long.parseLong(parts[1]) * 60000L;
                ms += (long) (Double.parseDouble(parts[2]) * 1000.0);
            } else if (parts.length == 2) {
                ms += Long.parseLong(parts[0]) * 60000L;
                ms += (long) (Double.parseDouble(parts[1]) * 1000.0);
            }
            return ms;
        } catch (Exception e) {
            return 0;
        }
    }

    /** Parses a small SRT or WebVTT document into timed cues. */
    public static List<Cue> parseSrt(String raw) {
        List<Cue> cues = new ArrayList<>();
        if (TextUtils.isEmpty(raw)) {
            return cues;
        }
        String[] lines = raw.replace("\r\n", "\n").replace('\r', '\n').split("\n");
        int i = 0;
        while (i < lines.length) {
            Matcher matcher = TIME_LINE.matcher(lines[i]);
            if (!matcher.find()) {
                i++;
                continue;
            }
            Cue cue = new Cue();
            cue.startMs = parseTime(matcher.group(1));
            cue.endMs = parseTime(matcher.group(2));
            i++;
            StringBuilder text = new StringBuilder();
            while (i < lines.length && !lines[i].trim().isEmpty() && !TIME_LINE.matcher(lines[i]).find()) {
                if (text.length() > 0) {
                    text.append('\n');
                }
                text.append(lines[i].trim());
                i++;
            }
            cue.text = text.toString();
            if (cue.endMs >= cue.startMs && !cue.text.isEmpty()) {
                cues.add(cue);
            }
        }
        return cues;
    }

    public static String cueAt(List<Cue> cues, long positionMs) {
        if (cues == null) {
            return "";
        }
        for (Cue cue : cues) {
            if (positionMs >= cue.startMs && positionMs <= cue.endMs) {
                return cue.text;
            }
        }
        return "";
    }

    public static String cuesToSrt(List<Cue> cues) {
        if (cues == null || cues.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < cues.size(); i++) {
            Cue cue = cues.get(i);
            builder.append(i + 1).append('\n')
                    .append(formatTime(cue.startMs)).append(" --> ").append(formatTime(cue.endMs))
                    .append('\n').append(cue.text).append("\n\n");
        }
        return builder.toString();
    }

    public static String formatTime(long ms) {
        long safe = Math.max(0, ms);
        long hours = safe / 3600000L;
        long minutes = (safe / 60000L) % 60;
        long seconds = (safe / 1000L) % 60;
        long millis = safe % 1000L;
        return String.format(java.util.Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, seconds, millis);
    }
}
