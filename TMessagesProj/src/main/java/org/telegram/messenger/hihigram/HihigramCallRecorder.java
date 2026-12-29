package org.telegram.messenger.hihigram;

import android.media.MediaRecorder;
import android.text.TextUtils;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/**
 * P2-7 Call Recording. Captures the microphone (VOICE_COMMUNICATION when
 * available) while a VoIP call is established. Disabled by default because
 * recording laws differ by country; the UI shows a local-law notice.
 */
public final class HihigramCallRecorder {
    private static final Object LOCK = new Object();
    private static MediaRecorder recorder;
    private static File currentFile;
    private static boolean recording;

    private HihigramCallRecorder() {
    }

    public static boolean isEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.CALL_RECORD_ENABLED, false);
    }

    public static String mode() {
        String value = HihigramPrefs.getString(HihigramFeatureKeys.CALL_RECORD_MODE, "voice_communication");
        if ("mic".equals(value)) {
            return "mic";
        }
        return "voice_communication";
    }

    public static String format() {
        String value = HihigramPrefs.getString(HihigramFeatureKeys.CALL_RECORD_FORMAT, "m4a");
        return "3gp".equals(value) ? "3gp" : "m4a";
    }

    public static boolean isRecording() {
        return recording;
    }

    public static String lastPath() {
        return HihigramPrefs.getString(HihigramFeatureKeys.CALL_RECORD_LAST_PATH, "");
    }

    private static File outputDir() {
        File base = null;
        try {
            base = ApplicationLoader.applicationContext.getExternalFilesDir("call_recordings");
        } catch (Throwable ignored) {
        }
        if (base == null && ApplicationLoader.applicationContext != null) {
            base = new File(ApplicationLoader.applicationContext.getFilesDir(), "call_recordings");
        }
        if (base != null && !base.exists()) {
            //noinspection ResultOfMethodCallIgnored
            base.mkdirs();
        }
        return base;
    }

    public static boolean startIfEnabled() {
        if (!isEnabled()) {
            return false;
        }
        synchronized (LOCK) {
            if (recording) {
                return false;
            }
            File dir = outputDir();
            if (dir == null) {
                return false;
            }
            try {
                String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
                boolean is3gp = "3gp".equals(format());
                File file = new File(dir, "call_" + stamp + (is3gp ? ".3gp" : ".m4a"));
                MediaRecorder r = new MediaRecorder();
                r.setAudioSource("mic".equals(mode())
                        ? MediaRecorder.AudioSource.MIC : MediaRecorder.AudioSource.VOICE_COMMUNICATION);
                r.setOutputFormat(is3gp ? MediaRecorder.OutputFormat.THREE_GPP : MediaRecorder.OutputFormat.MPEG_4);
                r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
                r.setAudioEncodingBitRate(64000);
                r.setAudioSamplingRate(44100);
                r.setOutputFile(file.getAbsolutePath());
                r.prepare();
                r.start();
                recorder = r;
                currentFile = file;
                recording = true;
                HihigramPrefs.setString(HihigramFeatureKeys.CALL_RECORD_LAST_PATH, file.getAbsolutePath());
                return true;
            } catch (Throwable t) {
                FileLog.e("HihigramCallRecorder start failed", t);
                cleanup();
                return false;
            }
        }
    }

    public static void stop() {
        synchronized (LOCK) {
            if (!recording) {
                return;
            }
            try {
                if (recorder != null) {
                    recorder.stop();
                }
            } catch (Throwable t) {
                FileLog.e("HihigramCallRecorder stop failed", t);
            } finally {
                cleanup();
            }
        }
    }

    private static void cleanup() {
        try {
            if (recorder != null) {
                recorder.reset();
                recorder.release();
            }
        } catch (Throwable ignored) {
        }
        recorder = null;
        recording = false;
    }

    /** Deletes recordings older than the configured retention (0 keeps forever). */
    public static int cleanupOldRecordings() {
        int days;
        try {
            days = Integer.parseInt(HihigramPrefs.getString(HihigramFeatureKeys.CALL_RECORD_KEEP_DAYS, "30").trim());
        } catch (Exception e) {
            days = 30;
        }
        if (days <= 0) {
            return 0;
        }
        File dir = outputDir();
        if (dir == null) {
            return 0;
        }
        long cutoff = System.currentTimeMillis() - days * 86400000L;
        File[] files = dir.listFiles();
        int removed = 0;
        if (files != null) {
            for (File file : files) {
                if (file.isFile() && file.lastModified() < cutoff && file.delete()) {
                    removed++;
                }
            }
        }
        return removed;
    }

    public static String summary() {
        String path = lastPath();
        if (TextUtils.isEmpty(path)) {
            return "No recordings yet";
        }
        return (isRecording() ? "Recording: " : "Last: ") + path;
    }
}
