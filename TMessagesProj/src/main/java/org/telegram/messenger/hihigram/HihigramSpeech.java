package org.telegram.messenger.hihigram;

import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.text.TextUtils;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessageObject;

import java.util.List;
import java.util.Locale;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/**
 * Speech helpers for P1-5: Android text-to-speech control, system/offline speech
 * recognition capability checks and AI transcript post-processing prompts.
 */
public final class HihigramSpeech {
    private HihigramSpeech() {
    }

    public static final String TTS_MODE_SYSTEM = "system";
    public static final String TTS_MODE_DEFAULT = "default";
    public static final String TTS_MODE_GOOGLE = "google";
    public static final String GOOGLE_TTS_ENGINE = "com.google.android.tts";
    public static final float DEFAULT_TTS_RATE = 1.0f;
    public static final float MIN_TTS_RATE = 0.25f;
    public static final float MAX_TTS_RATE = 3.0f;

    private static final String SYSTEM_TTS_ENGINE_SETTING = "tts_default_synth";

    // ---------------------------------------------------------------------
    // Text-to-speech preferences
    // ---------------------------------------------------------------------

    public static boolean isMessageTtsEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.MESSAGE_TTS_ENABLED, false);
    }

    public static String getTtsEngineMode() {
        String raw = HihigramPrefs.getString(HihigramFeatureKeys.TTS_ENGINE_MODE, TTS_MODE_SYSTEM);
        if (TTS_MODE_DEFAULT.equals(raw)) {
            return TTS_MODE_DEFAULT;
        }
        if (TTS_MODE_GOOGLE.equals(raw)) {
            return TTS_MODE_GOOGLE;
        }
        return TTS_MODE_SYSTEM;
    }

    public static float clampRate(float rate) {
        if (Float.isNaN(rate) || Float.isInfinite(rate)) {
            return DEFAULT_TTS_RATE;
        }
        return Math.max(MIN_TTS_RATE, Math.min(MAX_TTS_RATE, rate));
    }

    public static float parseTtsRate(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return DEFAULT_TTS_RATE;
        }
        try {
            return clampRate(Float.parseFloat(raw.trim().replace(',', '.')));
        } catch (NumberFormatException ignored) {
            return DEFAULT_TTS_RATE;
        }
    }

    public static float getTtsRate() {
        String raw = HihigramPrefs.getString(HihigramFeatureKeys.TTS_RATE, "");
        if (raw != null && !raw.trim().isEmpty()) {
            return parseTtsRate(raw);
        }
        // Also accept a value written as a raw float by other clients.
        return clampRate(HihigramPrefs.getFloat(HihigramFeatureKeys.TTS_RATE, DEFAULT_TTS_RATE));
    }

    public static String formatTtsRate(float rate) {
        return String.format(Locale.US, "%.2f", clampRate(rate));
    }

    private static String resolveSystemEnginePackage(Context context) {
        if (context == null) {
            return null;
        }
        try {
            String engine = Settings.Secure.getString(context.getContentResolver(), SYSTEM_TTS_ENGINE_SETTING);
            return TextUtils.isEmpty(engine) ? null : engine;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Small lifecycle-safe Android TextToSpeech controller.
     * Create/use from the main thread; call {@link #shutdown()} when the host screen is destroyed.
     */
    public static final class TtsController {
        public interface InitListener {
            void onInitResult(boolean success, String error);
        }

        private final Context context;
        private TextToSpeech tts;
        private boolean initializing;
        private boolean ready;
        private boolean failed;
        private String initError;
        private String languageTag;
        private String requestedEngine;
        private boolean retriedWithDefault;
        private InitListener initListener;
        private int generation;
        private String pendingText;
        private float pendingRate = DEFAULT_TTS_RATE;
        private boolean pendingSpeak;
        private int utteranceCounter;

        public TtsController() {
            this(ApplicationLoader.applicationContext);
        }

        public TtsController(Context context) {
            this.context = context != null ? context.getApplicationContext() : null;
        }

        public synchronized boolean init(String language) {
            return init(language, null);
        }

        public synchronized boolean init(String language, InitListener listener) {
            releaseInternal();
            initListener = listener;
            languageTag = language;
            initError = null;
            failed = false;
            ready = false;
            pendingSpeak = false;
            pendingText = null;
            retriedWithDefault = false;
            if (context == null) {
                failed = true;
                initializing = false;
                initError = "No application context";
                notifyInit(false);
                return false;
            }
            String engine = null;
            String mode = getTtsEngineMode();
            if (TTS_MODE_SYSTEM.equals(mode)) {
                engine = resolveSystemEnginePackage(context);
            } else if (TTS_MODE_GOOGLE.equals(mode)) {
                engine = GOOGLE_TTS_ENGINE;
            }
            return createTts(engine);
        }

        private boolean createTts(String enginePackage) {
            try {
                final int gen = ++generation;
                requestedEngine = enginePackage;
                initializing = true;
                TextToSpeech.OnInitListener listener = status -> handleInit(gen, status);
                if (enginePackage != null) {
                    tts = new TextToSpeech(context, listener, enginePackage);
                } else {
                    tts = new TextToSpeech(context, listener);
                }
                return true;
            } catch (Throwable t) {
                FileLog.e("HihigramSpeech: TextToSpeech creation failed", t);
                fail("TTS unavailable: " + t.getClass().getSimpleName(), true);
                return false;
            }
        }

        private synchronized void handleInit(int gen, int status) {
            if (gen != generation) {
                return;
            }
            if (status != TextToSpeech.SUCCESS) {
                if (!TextUtils.isEmpty(requestedEngine) && !retriedWithDefault) {
                    retriedWithDefault = true;
                    releaseTtsOnly();
                    if (createTts(null)) {
                        return;
                    }
                    return;
                }
                fail("TTS engine unavailable", true);
                return;
            }
            try {
                if (tts == null) {
                    fail("TTS engine unavailable", true);
                    return;
                }
                if (!TextUtils.isEmpty(languageTag)) {
                    Locale locale = Locale.forLanguageTag(languageTag.trim());
                    int result = tts.setLanguage(locale);
                    if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                        tts.setLanguage(Locale.getDefault());
                    }
                }
                tts.setSpeechRate(clampRate(pendingRate));
                ready = true;
                initializing = false;
                failed = false;
                initError = null;
                boolean speakNow = pendingSpeak && pendingText != null;
                String text = pendingText;
                float rate = pendingRate;
                pendingSpeak = false;
                pendingText = null;
                if (speakNow) {
                    speakInternal(text, rate);
                }
                notifyInit(true);
            } catch (Throwable t) {
                FileLog.e("HihigramSpeech: TextToSpeech init failed", t);
                fail("TTS initialization failed: " + t.getClass().getSimpleName(), true);
            }
        }

        private void fail(String message, boolean notify) {
            initializing = false;
            ready = false;
            failed = true;
            initError = message;
            releaseTtsOnly();
            if (notify) {
                notifyInit(false);
            }
        }

        private void notifyInit(boolean success) {
            InitListener listener = initListener;
            initListener = null;
            if (listener != null) {
                listener.onInitResult(success, success ? null : initError);
            }
        }

        public synchronized boolean speak(String text) {
            return speak(text, getTtsRate());
        }

        public synchronized boolean speak(String text, float rate) {
            if (TextUtils.isEmpty(text) || text.trim().isEmpty()) {
                return false;
            }
            float safeRate = clampRate(rate);
            if (ready && tts != null) {
                return speakInternal(text, safeRate);
            }
            if (initializing) {
                pendingText = text;
                pendingRate = safeRate;
                pendingSpeak = true;
                return true;
            }
            return false;
        }

        private boolean speakInternal(String text, float rate) {
            if (tts == null) {
                return false;
            }
            try {
                tts.setSpeechRate(clampRate(rate));
                String utteranceId = "hihigram-tts-" + (++utteranceCounter);
                return tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId) == TextToSpeech.SUCCESS;
            } catch (Throwable t) {
                FileLog.e("HihigramSpeech: TextToSpeech speak failed", t);
                return false;
            }
        }

        public synchronized void stop() {
            pendingSpeak = false;
            pendingText = null;
            if (tts != null) {
                try {
                    tts.stop();
                } catch (Throwable ignored) {
                }
            }
        }

        public synchronized void shutdown() {
            generation++;
            initListener = null;
            pendingSpeak = false;
            pendingText = null;
            releaseInternal();
            failed = false;
            initError = null;
        }

        private void releaseTtsOnly() {
            if (tts != null) {
                try {
                    tts.stop();
                } catch (Throwable ignored) {
                }
                try {
                    tts.shutdown();
                } catch (Throwable ignored) {
                }
                tts = null;
            }
            ready = false;
            initializing = false;
        }

        private void releaseInternal() {
            releaseTtsOnly();
            retriedWithDefault = false;
        }

        public synchronized boolean isReady() {
            return ready;
        }

        public synchronized boolean isInitializing() {
            return initializing;
        }

        public synchronized boolean isFailed() {
            return failed;
        }

        public synchronized String getInitError() {
            return initError;
        }

        public synchronized String getEnginePackage() {
            if (tts != null) {
                try {
                    String engine = tts.getDefaultEngine();
                    if (!TextUtils.isEmpty(engine)) {
                        return engine;
                    }
                } catch (Throwable ignored) {
                }
            }
            return requestedEngine;
        }
    }

    // ---------------------------------------------------------------------
    // Shared static TTS convenience API
    // ---------------------------------------------------------------------

    private static TtsController sharedController;
    private static String sharedLanguage;

    /** Initializes TTS if needed and speaks {@code text}; safe to call from UI actions. */
    public static boolean speak(Context context, String text) {
        if (context == null || text == null || text.trim().isEmpty()) {
            return false;
        }
        String language = getSttLanguage();
        TtsController controller;
        synchronized (HihigramSpeech.class) {
            if (sharedController == null) {
                sharedController = new TtsController(context);
                sharedLanguage = null;
            }
            controller = sharedController;
            boolean sameLanguage = TextUtils.equals(sharedLanguage, language);
            if (sameLanguage && (controller.isReady() || controller.isInitializing())) {
                return controller.speak(text, getTtsRate());
            }
            sharedLanguage = language;
        }
        return controller.init(language, (success, error) -> {
            if (success) {
                controller.speak(text, getTtsRate());
            }
        });
    }

    public static void stop() {
        TtsController controller;
        synchronized (HihigramSpeech.class) {
            controller = sharedController;
        }
        if (controller != null) {
            controller.stop();
        }
    }

    public static void shutdown() {
        TtsController controller;
        synchronized (HihigramSpeech.class) {
            controller = sharedController;
            sharedController = null;
            sharedLanguage = null;
        }
        if (controller != null) {
            controller.shutdown();
        }
    }

    // ---------------------------------------------------------------------
    // Message text extraction
    // ---------------------------------------------------------------------

    public static String extractMessageText(MessageObject messageObject) {
        if (messageObject == null || messageObject.messageOwner == null) {
            return "";
        }
        try {
            return extractMessageText(messageObject.messageOwner.message);
        } catch (Throwable ignored) {
            return "";
        }
    }

    /** Converts lightweight markdown/HTML markup into plain text suitable for TTS. */
    public static String extractMessageText(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        String text = raw;
        text = text.replaceAll("(?s)<[a-zA-Z/][^>]*>", " ");
        text = text.replaceAll("\\[([^\\]]+)]\\([^)]*\\)", "$1");
        text = text.replaceAll("(?m)^\\s{0,3}(#{1,6}|>)\\s*", "");
        text = text.replaceAll("[*_~`]+", "");
        text = text.replaceAll("[ \\t\\x0B\\f]+", " ");
        text = text.replaceAll(" *\\n *", "\n");
        text = text.replaceAll("\\n{3,}", "\n\n");
        return text.trim();
    }

    // ---------------------------------------------------------------------
    // Speech recognition
    // ---------------------------------------------------------------------

    public static boolean isSystemSttEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SYSTEM_STT_ENABLED, true);
    }

    public static boolean isOfflineSttEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.OFFLINE_STT_ENABLED, false);
    }

    public static boolean isOfflineSttPreferred() {
        return isOfflineSttEnabled();
    }

    public static String getSttLanguage() {
        String raw = HihigramPrefs.getString(HihigramFeatureKeys.STT_LANGUAGE, "");
        return raw == null ? "" : raw.trim();
    }

    public static String getSttLanguageTag() {
        return getSttLanguage();
    }

    /** Returns the configured locale, or the device locale when no valid tag is set. */
    public static Locale getSttLocale() {
        String tag = getSttLanguage();
        if (!tag.isEmpty()) {
            try {
                Locale locale = Locale.forLanguageTag(tag);
                if (!TextUtils.isEmpty(locale.getLanguage())) {
                    return locale;
                }
            } catch (Throwable ignored) {
            }
        }
        return Locale.getDefault();
    }

    public static String getSpeechRecognitionMode() {
        return isOfflineSttEnabled() ? "offline" : "system";
    }

    public static boolean isSpeechRecognizerAvailable(Context context) {
        if (context == null) {
            return false;
        }
        try {
            return SpeechRecognizer.isRecognitionAvailable(context);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** True when at least one RecognitionService is installed on the device. */
    public static boolean hasSpeechRecognitionService(Context context) {
        if (context == null) {
            return false;
        }
        try {
            List<?> services = context.getPackageManager()
                    .queryIntentServices(new Intent("android.speech.RecognitionService"), 0);
            return services != null && !services.isEmpty();
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Best-effort offline capability check: an installed recognition service is required,
     * while actual offline language packs are managed by the engine/system settings.
     */
    public static boolean isOfflineSttSupported(Context context) {
        return isSpeechRecognizerAvailable(context) && hasSpeechRecognitionService(context);
    }

    public static boolean canUseSpeechRecognition(Context context) {
        return isSystemSttEnabled() && isSpeechRecognizerAvailable(context);
    }

    /** Builds the intent used by callers to launch system speech recognition. */
    public static Intent buildRecognizerIntent() {
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        String language = getSttLanguage();
        if (!language.isEmpty()) {
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, language);
        }
        intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, isOfflineSttEnabled());
        intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false);
        intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        return intent;
    }

    // ---------------------------------------------------------------------
    // AI post-processing
    // ---------------------------------------------------------------------

    public static boolean isAiPostprocessEnabled() {
        return HihigramAiHub.isSttPostprocessEnabled();
    }

    public static String getPostprocessPrompt() {
        return HihigramAiHub.getEffectiveSttPostprocessPrompt();
    }

    /** Returns the prompt-wrapped transcript for the configured AI post-processing request. */
    public static String buildPostprocessPrompt(String transcript) {
        return HihigramAiHub.buildPostprocessPrompt(transcript);
    }

    public static String getPostprocessRequest(String transcript) {
        return HihigramAiHub.getSttPostprocessRequest(transcript);
    }
}
