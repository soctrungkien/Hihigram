package tw.nekomimi.nekogram.stickers;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.os.Build;
import android.text.TextUtils;
import android.util.Pair;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;

import java.io.File;
import java.io.FileOutputStream;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;

/**
 * Shared helpers for the native Sticker Pack Manager: pack loading, sticker
 * preparation (photos -> WebP) and pack ordering.
 */
public final class StickerPackUtils {

    public static final int MAX_STICKERS_PER_PACK = 120;
    public static final int MAX_EMOJIS_PER_PACK = 200;
    public static final int MAX_STATIC_STICKER_BYTES = 512 * 1024;
    public static final int MAX_STICKER_DIMENSION = 512;
    public static final int EMOJI_DIMENSION = 100;

    private static final ArrayList<TLRPC.StickerSetCovered> cachedMyPacks = new ArrayList<>();
    private static boolean myPacksLoaded;

    private StickerPackUtils() {
    }

    /* ------------------------------------------------------------------ */
    /* Pack data                                                          */
    /* ------------------------------------------------------------------ */

    public static ArrayList<TLRPC.StickerSetCovered> getCachedMyPacks() {
        synchronized (cachedMyPacks) {
            return new ArrayList<>(cachedMyPacks);
        }
    }

    public static boolean isMyPacksLoaded() {
        return myPacksLoaded;
    }

    public static void setCachedMyPacks(ArrayList<TLRPC.StickerSetCovered> packs) {
        synchronized (cachedMyPacks) {
            cachedMyPacks.clear();
            if (packs != null) {
                cachedMyPacks.addAll(packs);
            }
            myPacksLoaded = packs != null;
        }
    }

    public static void invalidateMyPacks() {
        synchronized (cachedMyPacks) {
            myPacksLoaded = false;
        }
    }

    public static void fetchMyPacks(int account, Utilities.Callback2<ArrayList<TLRPC.StickerSetCovered>, String> done) {
        fetchMyPacksPage(account, 0, new ArrayList<>(), 0, done);
    }

    private static void fetchMyPacksPage(int account, long offsetId, ArrayList<TLRPC.StickerSetCovered> collected, int page, Utilities.Callback2<ArrayList<TLRPC.StickerSetCovered>, String> done) {
        TLRPC.TL_messages_getMyStickers req = new TLRPC.TL_messages_getMyStickers();
        req.offset_id = offsetId;
        req.limit = 100;
        ConnectionsManager.getInstance(account).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            if (response instanceof TLRPC.TL_messages_myStickers) {
                TLRPC.TL_messages_myStickers result = (TLRPC.TL_messages_myStickers) response;
                collected.addAll(result.sets);
                TLRPC.StickerSet last = result.sets.isEmpty() ? null : result.sets.get(result.sets.size() - 1).set;
                if (last != null && collected.size() < result.count && page < 10) {
                    fetchMyPacksPage(account, last.id, collected, page + 1, done);
                } else {
                    setCachedMyPacks(collected);
                    if (done != null) {
                        done.run(collected, null);
                    }
                }
            } else {
                if (done != null) {
                    done.run(null, error != null ? error.text : "unknown");
                }
            }
        }));
    }

    public static void fetchFullSet(int account, TLRPC.StickerSet set, Utilities.Callback2<TLRPC.TL_messages_stickerSet, String> done) {
        if (set == null) {
            if (done != null) {
                done.run(null, "invalid pack");
            }
            return;
        }
        TLRPC.TL_messages_getStickerSet req = new TLRPC.TL_messages_getStickerSet();
        req.stickerset = MediaDataController.getInputStickerSet(set);
        req.hash = 0;
        ConnectionsManager.getInstance(account).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            if (response instanceof TLRPC.TL_messages_stickerSet && ((TLRPC.TL_messages_stickerSet) response).set != null) {
                TLRPC.TL_messages_stickerSet full = (TLRPC.TL_messages_stickerSet) response;
                MediaDataController.getInstance(account).putStickerSet(full);
                if (done != null) {
                    done.run(full, null);
                }
            } else {
                if (done != null) {
                    done.run(null, error != null ? error.text : "unknown");
                }
            }
        }));
    }

    public static TLRPC.Document getCover(TLRPC.StickerSetCovered covered) {
        if (covered == null) {
            return null;
        }
        if (covered.cover != null) {
            return covered.cover;
        }
        if (covered.covers != null && !covered.covers.isEmpty()) {
            return covered.covers.get(0);
        }
        if (covered instanceof TLRPC.TL_stickerSetFullCovered) {
            ArrayList<TLRPC.Document> documents = ((TLRPC.TL_stickerSetFullCovered) covered).documents;
            if (documents != null && !documents.isEmpty()) {
                if (covered.set != null && covered.set.thumb_document_id != 0) {
                    for (TLRPC.Document document : documents) {
                        if (document != null && document.id == covered.set.thumb_document_id) {
                            return document;
                        }
                    }
                }
                return documents.get(0);
            }
        }
        return null;
    }

    public static TLRPC.TL_messages_stickerSet toStickerSet(TLRPC.StickerSet set, TLRPC.Document cover) {
        TLRPC.TL_messages_stickerSet entry = new TLRPC.TL_messages_stickerSet();
        entry.set = set;
        if (cover != null) {
            entry.documents.add(cover);
        }
        return entry;
    }

    public static String getLink(TLRPC.StickerSet set) {
        if (set == null) {
            return "";
        }
        return (set.emojis ? "https://t.me/addemoji/" : "https://t.me/addstickers/") + set.short_name;
    }

    public static int getPackLimit(TLRPC.StickerSet set) {
        return set != null && set.emojis ? MAX_EMOJIS_PER_PACK : MAX_STICKERS_PER_PACK;
    }

    public static String getEmojiForDocument(TLRPC.Document document, String fallback) {
        return MessageObject.findAnimatedEmojiEmoticon(document, fallback);
    }

    public static String getEmojiForDocument(TLRPC.TL_messages_stickerSet set, TLRPC.Document document, String fallback) {
        if (set != null && set.packs != null && document != null) {
            for (TLRPC.TL_stickerPack pack : set.packs) {
                if (pack.documents.contains(document.id)) {
                    return pack.emoticon;
                }
            }
        }
        return getEmojiForDocument(document, fallback);
    }

    public static boolean isCustomEmojiDocument(TLRPC.Document document) {
        if (document == null) {
            return false;
        }
        for (TLRPC.DocumentAttribute attribute : document.attributes) {
            if (attribute instanceof TLRPC.TL_documentAttributeCustomEmoji) {
                return true;
            }
        }
        return false;
    }

    public static TLRPC.InputDocument getInputDocument(TLRPC.Document document) {
        TLRPC.TL_inputDocument input = new TLRPC.TL_inputDocument();
        input.id = document.id;
        input.access_hash = document.access_hash;
        input.file_reference = document.file_reference;
        return input;
    }

    public static TLRPC.InputStickerSet getInputStickerSet(TLRPC.StickerSet set) {
        return MediaDataController.getInputStickerSet(set);
    }

    public static void resolveShortName(int account, String title, String shortName, Utilities.Callback2<String, String> done) {
        String cleaned = sanitizeShortName(shortName);
        if (TextUtils.isEmpty(cleaned)) {
            TLRPC.TL_stickers_suggestShortName req = new TLRPC.TL_stickers_suggestShortName();
            req.title = title;
            ConnectionsManager.getInstance(account).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
                if (response instanceof TLRPC.TL_stickers_suggestedShortName && !TextUtils.isEmpty(((TLRPC.TL_stickers_suggestedShortName) response).short_name)) {
                    done.run(((TLRPC.TL_stickers_suggestedShortName) response).short_name, null);
                } else {
                    done.run(null, error != null ? error.text : "unknown");
                }
            }));
            return;
        }
        if (!isValidShortName(cleaned)) {
            done.run(null, "invalid");
            return;
        }
        TLRPC.TL_stickers_checkShortName req = new TLRPC.TL_stickers_checkShortName();
        req.short_name = cleaned;
        ConnectionsManager.getInstance(account).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            if (error == null && Boolean.TRUE.equals(response)) {
                done.run(cleaned, null);
            } else {
                done.run(null, error != null ? error.text : "occupied");
            }
        }));
    }

    public static boolean isValidShortName(String value) {
        return value != null && value.matches("[a-zA-Z][a-zA-Z0-9_]{1,63}");
    }

    public static String sanitizeShortName(String raw) {
        if (raw == null) {
            return "";
        }
        String normalized = Normalizer.normalize(raw, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replace("đ", "d").replace("Đ", "D");
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < normalized.length(); i++) {
            char c = normalized.charAt(i);
            if (c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_') {
                out.append(c);
            } else if (c == ' ') {
                out.append('_');
            }
        }
        String result = out.toString();
        while (result.contains("__")) {
            result = result.replace("__", "_");
        }
        if (!result.isEmpty() && !Character.isLetter(result.charAt(0))) {
            result = "pack_" + result;
        }
        return result;
    }

    /* ------------------------------------------------------------------ */
    /* Ordering                                                           */
    /* ------------------------------------------------------------------ */

    public static ArrayList<Long> documentIds(TLRPC.TL_messages_stickerSet set) {
        ArrayList<Long> ids = new ArrayList<>();
        if (set != null && set.documents != null) {
            for (TLRPC.Document document : set.documents) {
                ids.add(document.id);
            }
        }
        return ids;
    }

    public static ArrayList<Long> orderByEmoji(TLRPC.TL_messages_stickerSet set, String fallbackEmoji, boolean reverse) {
        final HashMap<Long, String> emoji = new HashMap<>();
        for (TLRPC.Document document : set.documents) {
            emoji.put(document.id, getEmojiForDocument(set, document, fallbackEmoji));
        }
        ArrayList<TLRPC.Document> sorted = new ArrayList<>(set.documents);
        final HashMap<Long, Integer> positions = new HashMap<>();
        for (int i = 0; i < set.documents.size(); i++) {
            positions.put(set.documents.get(i).id, i);
        }
        Collections.sort(sorted, (a, b) -> {
            String ea = emoji.get(a.id);
            String eb = emoji.get(b.id);
            int cmp = String.valueOf(ea).compareTo(String.valueOf(eb));
            if (cmp != 0) {
                return cmp;
            }
            return Integer.compare(positions.get(a.id), positions.get(b.id));
        });
        ArrayList<Long> result = new ArrayList<>();
        for (TLRPC.Document document : sorted) {
            result.add(document.id);
        }
        if (reverse) {
            Collections.reverse(result);
        }
        return result;
    }

    /**
     * Minimum sequence of stickers.changeStickerPosition (doc id, position)
     * computed through the longest increasing subsequence.
     */
    public static ArrayList<long[]> computeMinimalPositionMoves(ArrayList<Long> originalIds, ArrayList<Long> targetIds) {
        ArrayList<long[]> moves = new ArrayList<>();
        if (originalIds == null || targetIds == null || originalIds.equals(targetIds) || originalIds.size() <= 1) {
            return moves;
        }
        HashMap<Long, Integer> origPos = new HashMap<>();
        for (int i = 0; i < originalIds.size(); i++) {
            origPos.put(originalIds.get(i), i);
        }
        ArrayList<Integer> seq = new ArrayList<>();
        for (Long id : targetIds) {
            Integer pos = origPos.get(id);
            if (pos != null) {
                seq.add(pos);
            }
        }
        int n = seq.size();
        if (n <= 1) {
            return moves;
        }
        ArrayList<Integer> tailsVal = new ArrayList<>();
        ArrayList<Integer> tailsIdx = new ArrayList<>();
        int[] prevIdx = new int[n];
        for (int i = 0; i < n; i++) {
            prevIdx[i] = -1;
        }
        for (int i = 0; i < n; i++) {
            int val = seq.get(i);
            int lo = 0, hi = tailsVal.size();
            while (lo < hi) {
                int mid = (lo + hi) / 2;
                if (tailsVal.get(mid) < val) {
                    lo = mid + 1;
                } else {
                    hi = mid;
                }
            }
            if (lo == tailsVal.size()) {
                tailsVal.add(val);
                tailsIdx.add(i);
            } else {
                tailsVal.set(lo, val);
                tailsIdx.set(lo, i);
            }
            if (lo > 0) {
                prevIdx[i] = tailsIdx.get(lo - 1);
            }
        }
        HashSet<Long> lisIds = new HashSet<>();
        int cur = tailsIdx.get(tailsIdx.size() - 1);
        while (cur != -1) {
            lisIds.add(targetIds.get(cur));
            cur = prevIdx[cur];
        }
        ArrayList<Long> working = new ArrayList<>(originalIds);
        for (int targetIndex = 0; targetIndex < targetIds.size(); targetIndex++) {
            long docId = targetIds.get(targetIndex);
            if (lisIds.contains(docId)) {
                continue;
            }
            int curIndex = working.indexOf(docId);
            if (curIndex != targetIndex) {
                working.remove(curIndex);
                working.add(targetIndex, docId);
                moves.add(new long[]{docId, targetIndex});
            }
        }
        if (!working.equals(targetIds)) {
            for (int targetIndex = 0; targetIndex < targetIds.size(); targetIndex++) {
                long docId = targetIds.get(targetIndex);
                int curIndex = working.indexOf(docId);
                if (curIndex != targetIndex) {
                    working.remove(curIndex);
                    working.add(targetIndex, docId);
                    moves.add(new long[]{docId, targetIndex});
                }
            }
        }
        return moves;
    }

    /* ------------------------------------------------------------------ */
    /* Media preparation                                                  */
    /* ------------------------------------------------------------------ */

    public static boolean isVideoExtension(String path) {
        String lower = path == null ? "" : path.toLowerCase(Locale.ROOT);
        return lower.endsWith(".mp4") || lower.endsWith(".webm") || lower.endsWith(".mov")
                || lower.endsWith(".mkv") || lower.endsWith(".avi") || lower.endsWith(".m4v") || lower.endsWith(".3gp");
    }

    public static boolean isAnimatedSticker(String path) {
        String lower = path == null ? "" : path.toLowerCase(Locale.ROOT);
        return lower.endsWith(".tgs") || lower.endsWith(".webm");
    }

    public static String mimeForPath(String path) {
        String lower = path == null ? "" : path.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".webm")) {
            return "video/webm";
        }
        if (lower.endsWith(".tgs")) {
            return "application/x-tgsticker";
        }
        return "image/webp";
    }

    private static final java.util.concurrent.atomic.AtomicLong FILE_COUNTER = new java.util.concurrent.atomic.AtomicLong();

    /**
     * Converts a picture into a Telegram-ready static sticker (WebP).
     * Returns null when the file cannot be decoded.
     */
    public static File prepareStickerFile(String path, boolean emojiPack) {
        Bitmap source = null;
        Bitmap result = null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return null;
            }
            int target = emojiPack ? EMOJI_DIMENSION : MAX_STICKER_DIMENSION;
            BitmapFactory.Options options = new BitmapFactory.Options();
            int sample = 1;
            while (Math.max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= target * 2) {
                sample *= 2;
            }
            options.inSampleSize = sample;
            options.inPreferredConfig = Bitmap.Config.ARGB_8888;
            source = BitmapFactory.decodeFile(path, options);
            if (source == null) {
                return null;
            }
            Pair<Integer, Integer> orientation = AndroidUtilities.getImageOrientation(path);
            if (orientation.first != 0 || orientation.second != 0) {
                Matrix matrix = new Matrix();
                matrix.postRotate(orientation.first);
                if (orientation.second == 1) {
                    matrix.postScale(-1, 1);
                } else if (orientation.second == 2) {
                    matrix.postScale(1, -1);
                }
                Bitmap transformed = Bitmap.createBitmap(source, 0, 0, source.getWidth(), source.getHeight(), matrix, true);
                if (transformed != source) {
                    source.recycle();
                    source = transformed;
                }
            }
            if (emojiPack) {
                result = Bitmap.createBitmap(target, target, Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(result);
                Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
                float scale = Math.min(target / (float) source.getWidth(), target / (float) source.getHeight());
                float width = source.getWidth() * scale;
                float height = source.getHeight() * scale;
                canvas.drawBitmap(source, (target - width) / 2f, (target - height) / 2f, paint);
            } else {
                float scale = target / (float) Math.max(source.getWidth(), source.getHeight());
                int width = Math.max(1, Math.round(source.getWidth() * scale));
                int height = Math.max(1, Math.round(source.getHeight() * scale));
                result = Bitmap.createScaledBitmap(source, width, height, true);
            }
            File out = new File(StickerPackPrefs.tempDir(), "stk_" + System.currentTimeMillis() + "_" + FILE_COUNTER.incrementAndGet() + "_" + Math.abs(path.hashCode()) + ".webp");
            int quality = 92;
            do {
                try (FileOutputStream stream = new FileOutputStream(out)) {
                    result.compress(webpFormat(), quality, stream);
                }
                quality -= 8;
            } while (out.length() > MAX_STATIC_STICKER_BYTES && quality >= 30);
            return out.length() > 0 ? out : null;
        } catch (Throwable e) {
            FileLog.e(e);
            return null;
        } finally {
            if (source != null && !source.isRecycled()) {
                source.recycle();
            }
            if (result != null && !result.isRecycled()) {
                result.recycle();
            }
        }
    }

    private static Bitmap.CompressFormat webpFormat() {
        return Build.VERSION.SDK_INT >= 30 ? Bitmap.CompressFormat.WEBP_LOSSY : Bitmap.CompressFormat.WEBP;
    }

    public static String sha256OfFile(File file) {
        try (java.io.FileInputStream stream = new java.io.FileInputStream(file)) {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[8192];
            int len;
            while ((len = stream.read(buffer)) > 0) {
                digest.update(buffer, 0, len);
            }
            StringBuilder out = new StringBuilder();
            for (byte b : digest.digest()) {
                out.append(String.format(Locale.US, "%02x", b));
            }
            return out.toString();
        } catch (Exception e) {
            return String.valueOf(file.length());
        }
    }
}
