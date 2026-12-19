package tw.nekomimi.nekogram.ui.icons;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.util.LruCache;
import android.util.Xml;

import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.SvgHelper;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.BulletinFactory;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;

/**
 * Imported exteraless-style .icons packs.
 *
 * <p>The resolution order is a single chain and lives in {@link IconsResources}:
 * imported .icons pack first, then the Nagram XF builtin icon set (Solar/Remix from
 * {@link BaseIconPacks}), then the original Telegram drawable. This manager only
 * answers the first step: it returns an icon from the highest-priority active pack,
 * or null so the caller can continue with the builtin set and the original.
 *
 * <p>Built-in icon packs are not touched by this class.
 *
 * <p>Metadata follows the exteraless schema: {@code packName}/{@code packId},
 * {@code author}, {@code version} and an {@code icons} object mapping drawable
 * resource entry names (without extension) to paths relative to the pack root.
 * Paths are resolved leniently (case, path suffix, file name, density folders)
 * because packs in the wild are built with different folder layouts. Raster
 * images, SVG and Android XML drawables are supported.
 */
public final class IconPackManager {

    public static final String PACK_EXTENSION = ".icons";
    private static final String PREFS = "hihigram_icon_packs";
    private static final String KEY_ACTIVE = "active_packs";
    private static final String META = "metadata.json";

    // Same archive limits as the exteraless pack storage.
    private static final int MAX_ENTRIES = 3000;
    private static final long MAX_TOTAL_UNCOMPRESSED = 100L * 1024 * 1024;
    private static final long MAX_SINGLE_FILE = 10L * 1024 * 1024;
    private static final long MAX_METADATA = 256L * 1024;
    private static final double MAX_COMPRESSION_RATIO = 250.0;

    public static final class Pack {
        public final String id;
        public final String name;
        public final String author;
        public final String version;
        public final Map<String, String> icons;
        /** Installed directory, or null when the pack was parsed from an archive. */
        public final File dir;

        Pack(String id, String name, String author, String version, Map<String, String> icons, File dir) {
            this.id = id;
            this.name = name;
            this.author = author;
            this.version = version;
            this.icons = Collections.unmodifiableMap(new LinkedHashMap<>(icons));
            this.dir = dir;
        }

        public int getIconCount() {
            return icons.size();
        }
    }

    private static final IconPackManager INSTANCE = new IconPackManager();

    /** packId -> pack, every installed pack. */
    private final Map<String, Pack> packsById = new LinkedHashMap<>();
    /** Active ids in priority order (index 0 wins). */
    private final List<String> activeIds = new ArrayList<>();
    /** Active packs in the same order as {@link #activeIds}. */
    private final List<Pack> activePacks = new ArrayList<>();
    /** All packs, active ones first, for pickers. */
    private final List<Pack> allPacks = new ArrayList<>();
    private final LruCache<String, Bitmap> bitmapCache;
    /** Decoded XML/vector drawables, keyed like {@link #bitmapCache}. */
    private final LruCache<String, Drawable.ConstantState> drawableCache;
    /** XML keys currently being inflated on this thread, guards self-referencing drawables. */
    private static final ThreadLocal<Set<String>> INFLATING = new ThreadLocal<Set<String>>() {
        @Override
        protected Set<String> initialValue() {
            return new HashSet<>();
        }
    };
    /** packId|relativePath -> resolved file; null results are cached too. */
    private final Map<String, File> resolvedFiles = new HashMap<>();
    /** packId -> lowercase relative path -> file, built lazily on the first miss. */
    private final Map<String, Map<String, File>> packIndexes = new HashMap<>();
    /** Problems already written to the log, so a frequently drawn icon logs once. */
    private final Set<String> loggedProblems = new HashSet<>();
    private boolean loaded;

    private IconPackManager() {
        int maxMemoryKb = (int) (Runtime.getRuntime().maxMemory() / 1024);
        bitmapCache = new LruCache<String, Bitmap>(Math.max(2048, maxMemoryKb / 16)) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return Math.max(1, value.getByteCount() / 1024);
            }
        };
        drawableCache = new LruCache<>(128);
    }

    public static IconPackManager getInstance() {
        return INSTANCE;
    }

    private static SharedPreferences prefs() {
        Context context = ApplicationLoader.applicationContext;
        return context == null ? null : context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static File getPacksDirectory() {
        Context context = ApplicationLoader.applicationContext;
        return context == null ? null : new File(context.getFilesDir(), "oe_icon_packs");
    }

    public static boolean isIconPack(String name) {
        return name != null && name.toLowerCase(Locale.ROOT).endsWith(PACK_EXTENSION);
    }

    private static List<String> readActiveIds() {
        SharedPreferences p = prefs();
        String raw = p == null ? "" : p.getString(KEY_ACTIVE, "");
        List<String> ids = new ArrayList<>();
        if (raw != null && !raw.isEmpty()) {
            for (String part : raw.split(",")) {
                String id = part.trim();
                if (!id.isEmpty() && !ids.contains(id)) {
                    ids.add(id);
                }
            }
        }
        return ids;
    }

    private static void writeActiveIds(List<String> ids) {
        SharedPreferences p = prefs();
        if (p == null) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (String id : ids) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(id);
        }
        p.edit().putString(KEY_ACTIVE, sb.toString()).apply();
    }

    // ---- Loading installed packs ----

    public synchronized void reload() {
        packsById.clear();
        activeIds.clear();
        activePacks.clear();
        allPacks.clear();
        bitmapCache.evictAll();
        drawableCache.evictAll();
        resolvedFiles.clear();
        packIndexes.clear();
        loggedProblems.clear();

        File root = getPacksDirectory();
        if (root == null) {
            // No application context yet: do not cache an empty result, retry later.
            loaded = false;
            return;
        }
        loaded = true;

        if (root.isDirectory()) {
            File[] dirs = root.listFiles();
            if (dirs != null) {
                for (File dir : dirs) {
                    if (!dir.isDirectory()) {
                        continue;
                    }
                    String dirName = dir.getName();
                    if (dirName.startsWith(".tmp_") || dirName.startsWith(".preview_")) {
                        continue;
                    }
                    Pack pack = parseMetadataFile(new File(dir, META), dir);
                    if (pack != null) {
                        packsById.put(pack.id, pack);
                    }
                }
            }
        }

        List<String> stored = readActiveIds();
        boolean pruned = false;
        for (String id : stored) {
            Pack pack = packsById.get(id);
            if (pack == null) {
                pruned = true;
                continue;
            }
            activeIds.add(id);
            activePacks.add(pack);
        }
        if (pruned) {
            writeActiveIds(activeIds);
        }

        allPacks.addAll(activePacks);
        List<Pack> rest = new ArrayList<>();
        for (Pack pack : packsById.values()) {
            if (!activeIds.contains(pack.id)) {
                rest.add(pack);
            }
        }
        rest.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
        allPacks.addAll(rest);
    }

    private void ensureLoaded() {
        synchronized (this) {
            if (loaded) {
                return;
            }
        }
        reload();
    }

    public synchronized List<Pack> getPacks() {
        if (!loaded) {
            reload();
        }
        return new ArrayList<>(allPacks);
    }

    public synchronized List<Pack> getActivePacks() {
        if (!loaded) {
            reload();
        }
        return new ArrayList<>(activePacks);
    }

    public boolean isActive(String id) {
        if (id == null) {
            return false;
        }
        ensureLoaded();
        synchronized (this) {
            return activeIds.contains(id);
        }
    }

    public boolean isInstalled(String id) {
        if (!isValidPackId(id)) {
            return false;
        }
        File root = getPacksDirectory();
        return root != null && new File(root, id).isDirectory();
    }

    // ---- Metadata parsing ----

    private static Pack parseMetadataFile(File meta, File dir) {
        if (meta == null || !meta.isFile() || meta.length() > MAX_METADATA) {
            return null;
        }
        try {
            String text = readText(meta, MAX_METADATA);
            return text == null ? null : parseMetadata(new JSONObject(text), dir);
        } catch (Throwable e) {
            FileLog.e("IconPackManager: cannot parse " + meta, e);
            return null;
        }
    }

    private static Pack parseMetadata(JSONObject json, File dir) {
        if (json == null) {
            return null;
        }
        String name = json.optString("packName", "").trim();
        if (name.isEmpty()) {
            return null;
        }
        String id = sanitizeId(json.optString("packId", ""));
        if (id == null) {
            id = sanitizeId(name);
        }
        if (id == null) {
            return null;
        }
        String author = json.optString("author", json.optString("packAuthor", "")).trim();
        String version = json.optString("version", json.optString("packVersion", "1.0")).trim();
        Map<String, String> icons = new LinkedHashMap<>();
        int skipped = 0;
        JSONObject iconsJson = json.optJSONObject("icons");
        if (iconsJson != null) {
            java.util.Iterator<String> keys = iconsJson.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                if (!isValidResourceName(key)) {
                    skipped++;
                    continue;
                }
                String relative = normalizeRelativePath(iconsJson.optString(key, null));
                if (relative != null) {
                    icons.put(key, relative);
                } else {
                    skipped++;
                }
            }
        }
        if (skipped > 0) {
            FileLog.d("IconPackManager: pack '" + name + "' skipped " + skipped + " unusable icon entries");
        }
        return new Pack(id, name, author, version, icons, dir);
    }

    /** Reads metadata from a .icons archive without extracting anything. */
    public Pack parseArchive(File archive) {
        if (archive == null || !archive.isFile()) {
            return null;
        }
        try (ZipFile zip = new ZipFile(archive)) {
            JSONObject metadata = readArchiveMetadata(zip);
            return metadata == null ? null : parseMetadata(metadata, null);
        } catch (Throwable e) {
            FileLog.e("IconPackManager: cannot parse " + archive, e);
            return null;
        }
    }

    private static JSONObject readArchiveMetadata(ZipFile zip) throws Exception {
        ZipEntry metadata = zip.getEntry(META);
        if (metadata == null) {
            // A pack may be wrapped in one top-level directory.
            String topLevel = null;
            boolean singleTopLevel = true;
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (entry.isDirectory()) {
                    continue;
                }
                String firstName = entry.getName();
                int slash = firstName.indexOf('/');
                String first = slash < 0 ? null : firstName.substring(0, slash);
                if (first == null || (topLevel != null && !topLevel.equals(first))) {
                    singleTopLevel = false;
                } else {
                    topLevel = first;
                }
            }
            if (singleTopLevel && topLevel != null) {
                metadata = zip.getEntry(topLevel + '/' + META);
            }
        }
        if (metadata == null || metadata.isDirectory()) {
            return null;
        }
        String text = readEntry(zip, metadata, MAX_METADATA);
        return text == null ? null : new JSONObject(text);
    }

    // ---- Preview ----

    /**
     * Decodes a few icons straight from the archive for the install sheet.
     * Unsupported or broken entries are skipped.
     */
    public List<Bitmap> loadPreviewBitmaps(File archive, Pack pack, int maxCount, int targetSize) {
        List<Bitmap> result = new ArrayList<>();
        if (archive == null || !archive.isFile() || pack == null || maxCount <= 0) {
            return result;
        }
        int previewSize = Math.max(1, targetSize);
        int skipped = 0;
        try (ZipFile zip = new ZipFile(archive)) {
            for (Map.Entry<String, String> entry : pack.icons.entrySet()) {
                if (result.size() >= maxCount) {
                    break;
                }
                ZipEntry zipEntry = findEntry(zip, entry.getValue());
                if (zipEntry == null || zipEntry.isDirectory()) {
                    skipped++;
                    continue;
                }
                try {
                    Bitmap bitmap = decodeEntry(zip, zipEntry, previewSize);
                    if (bitmap != null) {
                        bitmap.setDensity(AndroidUtilities.displayMetrics.densityDpi);
                        result.add(bitmap);
                    } else {
                        skipped++;
                    }
                } catch (Throwable ignored) {
                    // A broken icon must not hide the rest of the preview.
                    skipped++;
                }
            }
        } catch (Throwable e) {
            FileLog.e("IconPackManager: cannot read preview from " + archive, e);
        }
        if (skipped > 0) {
            FileLog.d("IconPackManager: preview of '" + pack.id + "' skipped " + skipped + " icons");
        }
        return result;
    }

    private static Bitmap decodeEntry(ZipFile zip, ZipEntry entry, int targetSize) throws IOException {
        String entryName = entry.getName().toLowerCase(Locale.ROOT);
        if (entryName.endsWith(".xml")) {
            byte[] data;
            try (InputStream in = zip.getInputStream(entry)) {
                data = readStreamBytes(in, MAX_SINGLE_FILE);
            }
            Drawable drawable = inflateXmlDrawable(data,
                    ApplicationLoader.applicationContext.getResources());
            if (drawable == null) {
                return null;
            }
            int size = Math.max(1, targetSize);
            Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            drawable.setBounds(0, 0, size, size);
            drawable.draw(canvas);
            return bitmap;
        }
        if (entryName.endsWith(".svg")) {
            try (InputStream in = zip.getInputStream(entry)) {
                return SvgHelper.getBitmap(in, targetSize, targetSize, false);
            }
        }
        if (!isRasterExtension(entryName)) {
            return null;
        }
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = zip.getInputStream(entry)) {
            BitmapFactory.decodeStream(in, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0
                || (long) bounds.outWidth * bounds.outHeight > 100_000_000L) {
            return null;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = 1;
        while (bounds.outWidth / (options.inSampleSize * 2) >= targetSize
                && bounds.outHeight / (options.inSampleSize * 2) >= targetSize) {
            options.inSampleSize *= 2;
        }
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;
        try (InputStream in = zip.getInputStream(entry)) {
            Bitmap bitmap = BitmapFactory.decodeStream(in, null, options);
            if (bitmap == null) {
                return null;
            }
            int width = bitmap.getWidth();
            int height = bitmap.getHeight();
            if (width > targetSize || height > targetSize) {
                float scale = Math.min(targetSize / (float) width, targetSize / (float) height);
                Bitmap scaled = Bitmap.createScaledBitmap(bitmap,
                        Math.max(1, (int) (width * scale)), Math.max(1, (int) (height * scale)), true);
                if (scaled != bitmap) {
                    bitmap.recycle();
                    bitmap = scaled;
                }
            }
            return bitmap;
        }
    }

    /**
     * Locates one metadata path inside an archive. Fallbacks are intentionally strict:
     * exact path, then case-insensitive full path, then same-basename ONLY when the whole
     * archive contains exactly one such file. Picking arbitrarily among several candidates
     * (a mask next to the real icon, or the same name in different directories) produced
     * blank and wrongly-themed icons.
     */
    private static ZipEntry findEntry(ZipFile zip, String path) {
        if (path == null || path.isEmpty()) {
            return null;
        }
        ZipEntry direct = zip.getEntry(path);
        if (direct != null && !direct.isDirectory()) {
            return isBlacklistedFile(direct.getName()) ? null : direct;
        }
        String normalized = normalizeLookupPath(path);
        ZipEntry baseMatch = null;
        int baseMatches = 0;
        Enumeration<? extends ZipEntry> entries = zip.entries();
        while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            if (entry.isDirectory()) {
                continue;
            }
            String name = normalizeLookupPath(entry.getName());
            if (name.equals(normalized)) {
                return isBlacklistedFile(entry.getName()) ? null : entry;
            }
            if (fileNameOf(name).equals(fileNameOf(normalized)) && !isBlacklistedFile(entry.getName())) {
                baseMatch = entry;
                baseMatches++;
            }
        }
        if (baseMatches == 1) {
            return baseMatch;
        }
        if (baseMatches > 1) {
            FileLog.e("IconPackManager: ambiguous preview path '" + path
                    + "' matches " + baseMatches + " files; not substituting");
        }
        return null;
    }

    // ---- Install / delete ----

    public boolean install(File archive) {
        File root = getPacksDirectory();
        if (root == null || archive == null || !archive.isFile() || archive.length() > MAX_TOTAL_UNCOMPRESSED) {
            return false;
        }
        Pack parsed = parseArchive(archive);
        if (parsed == null) {
            return false;
        }
        File temp = new File(root, ".tmp_" + parsed.id + "_" + System.currentTimeMillis());
        deleteRecursive(temp);
        if (!extract(archive, temp)) {
            deleteRecursive(temp);
            return false;
        }
        File meta = findMeta(temp);
        if (meta == null) {
            deleteRecursive(temp);
            return false;
        }
        if (!meta.getParentFile().equals(temp)) {
            // Flatten a single wrapping directory so icon paths stay relative to the pack root.
            File nested = meta.getParentFile();
            File[] children = nested.listFiles();
            boolean flattened = true;
            if (children != null) {
                for (File child : children) {
                    File dest = new File(temp, child.getName());
                    if (!child.renameTo(dest) && !copyRecursively(child, dest)) {
                        flattened = false;
                        break;
                    }
                }
            }
            if (!flattened) {
                deleteRecursive(temp);
                return false;
            }
            deleteRecursive(nested);
        }
        Pack installed = parseMetadataFile(new File(temp, META), temp);
        if (installed == null) {
            deleteRecursive(temp);
            return false;
        }
        File target = new File(root, installed.id);
        deleteRecursive(target);
        if (!temp.renameTo(target)) {
            if (!copyRecursively(temp, target)) {
                deleteRecursive(temp);
                deleteRecursive(target);
                return false;
            }
            deleteRecursive(temp);
        }
        List<String> ids = readActiveIds();
        while (ids.remove(installed.id)) {
            // drop duplicates and move the pack to the front
        }
        ids.add(0, installed.id);
        writeActiveIds(ids);
        reload();
        return true;
    }

    public void delete(String id) {
        if (!isValidPackId(id)) {
            return;
        }
        File root = getPacksDirectory();
        if (root != null) {
            deleteRecursive(new File(root, id));
        }
        List<String> ids = readActiveIds();
        boolean changed = false;
        while (ids.remove(id)) {
            changed = true;
        }
        if (changed) {
            writeActiveIds(ids);
        }
        reload();
    }

    public void toggle(String id) {
        if (!isValidPackId(id)) {
            return;
        }
        List<String> ids = readActiveIds();
        if (ids.remove(id)) {
            while (ids.remove(id)) {
                // remove duplicates
            }
        } else {
            ids.add(0, id);
        }
        writeActiveIds(ids);
        reload();
    }

    // ---- Drawable resolution (user pack layer only) ----

    /**
     * exteraGram resource names that packs commonly use for an icon this app names
     * differently. Reverse of the alias table in exteraless' IconPackManager; direct
     * keys always win.
     */
    private static final Map<String, String> RESOURCE_ALIASES = new HashMap<>();

    static {
        RESOURCE_ALIASES.put("outline_header_search", "ic_ab_search");
        RESOURCE_ALIASES.put("filled_profile_message_24", "message");
        RESOURCE_ALIASES.put("filled_profile_mute_24", "mute");
        RESOURCE_ALIASES.put("filled_profile_unmute_24", "unmute");
        RESOURCE_ALIASES.put("filled_profile_video_24", "video");
        RESOURCE_ALIASES.put("filled_profile_stop_24", "block");
        RESOURCE_ALIASES.put("filled_profile_member_24", "join");
        RESOURCE_ALIASES.put("filled_profile_story", "story");
        RESOURCE_ALIASES.put("msg_bot", "msg_bots");
    }

    /** Pack entry for a resource name (aliases included), or null. */
    private static String findIconPath(Pack pack, String resourceName) {
        String relative = pack.icons.get(resourceName);
        if (relative != null) {
            return relative;
        }
        String alias = RESOURCE_ALIASES.get(resourceName);
        return alias == null ? null : pack.icons.get(alias);
    }

    /** True if an active pack contains a replacement for this resource name. */
    public boolean hasIcon(String resourceName) {
        if (resourceName == null || isBlacklisted(resourceName)) {
            return false;
        }
        ensureLoaded();
        synchronized (this) {
            for (Pack pack : activePacks) {
                if (findIconPath(pack, resourceName) != null) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Some resources must never be replaced by a bitmap: masks, gradients, animated
     * vectors and drawables that code casts to a concrete type. Ported from exteraless.
     */
    public static boolean isBlacklisted(String name) {
        if (name == null) {
            return true;
        }
        if (BLACKLIST.contains(name)) {
            return true;
        }
        return name.contains("avd")
                || name.startsWith("abc_")
                || name.endsWith("_solar")
                || name.endsWith("_remix")
                || name.contains("$")
                || name.contains("animationpin")
                || name.contains("googlepay")
                || name.contains("shadow")
                || name.startsWith("ic_monochrome")
                || name.startsWith("nocover")
                || name.startsWith("gradient_")
                || name.startsWith("stickers_back_")
                || name.startsWith("media_doc_")
                || name.startsWith("loading_animation")
                || name.startsWith("intro_")
                || name.startsWith("minibubble_")
                || name.startsWith("book_")
                // "call_" and "msg_" cover almost every ordinary Telegram icon that packs
                // replace (call_answer, msg_check, msg_forward, ...). Rejecting the whole
                // family made common UI icons keep the stock glyph and, when the pack was
                // the only source, appear to vanish. Only real masks/dynamic types stay
                // blacklisted below.
                || name.startsWith("profile_level")
                || name.startsWith("widget_")
                || name.startsWith("zoom_slide")
                || name.startsWith("zoom_round")
                || name.startsWith("popup_fixed_alert")
                || name.startsWith("search_dark")
                || name.startsWith("bar_selector");
    }

    public Drawable getDrawable(String resourceName, int density) {
        return getDrawable(null, resourceName, density, 0, 0);
    }

    public Drawable getDrawable(String resourceName, int density, int targetWidth, int targetHeight) {
        return getDrawable(null, resourceName, density, targetWidth, targetHeight);
    }

    /**
     * Returns the replacement drawable from the highest-priority active pack, or null
     * when no pack has this icon (the caller then tries the builtin set and the original).
     *
     * @param resources resources used to build the result, may be null
     */
    public Drawable getDrawable(Resources resources, String resourceName, int density,
                                int targetWidth, int targetHeight) {
        if (resourceName == null || ApplicationLoader.applicationContext == null) {
            return null;
        }
        if (isBlacklisted(resourceName)) {
            logProblemOnce("blacklist|" + resourceName,
                    "pack replacement for '" + resourceName + "' was rejected by the blacklist");
            return null;
        }
        ensureLoaded();
        List<Pack> packs;
        synchronized (this) {
            packs = new ArrayList<>(activePacks);
        }
        int densityToUse = density > 0 ? density : AndroidUtilities.displayMetrics.densityDpi;
        if (densityToUse <= 0) {
            densityToUse = 160;
        }
        for (Pack pack : packs) {
            String relative = findIconPath(pack, resourceName);
            if (relative == null) {
                continue;
            }
            if (!pack.icons.containsKey(resourceName)) {
                logProblemOnce("alias|" + resourceName + '|' + pack.id,
                        "no direct pack entry for '" + resourceName + "'; using alias '"
                                + RESOURCE_ALIASES.get(resourceName) + "' of pack '" + pack.id + "'");
            }
            File file = resolveFile(pack, relative, densityToUse);
            if (file == null) {
                logProblemOnce(pack.id + '|' + relative + "|missing",
                        "icon '" + resourceName + "' of pack '" + pack.id
                                + "' is listed in metadata but no file matches '" + relative + "'");
                continue;
            }
            Drawable drawable = loadDrawable(pack.id, relative, file, densityToUse,
                    targetWidth, targetHeight, resources);
            if (drawable != null) {
                int iw = drawable.getIntrinsicWidth();
                int ih = drawable.getIntrinsicHeight();
                if (iw <= 0 || ih <= 0) {
                    logProblemOnce(pack.id + '|' + relative + "|size",
                            "pack drawable for '" + resourceName + "' has suspicious intrinsic size "
                                    + iw + "x" + ih + "; icon may render blank");
                }
                return drawable;
            }
            String extension = extensionOf(file.getName());
            boolean supported = extension.equals("svg") || extension.equals("xml")
                    || isRasterExtension(extension);
            logProblemOnce(pack.id + '|' + relative + "|decode",
                    supported
                            ? "icon '" + resourceName + "' of pack '" + pack.id
                                    + "' cannot be decoded from " + file
                            : "icon '" + resourceName + "' of pack '" + pack.id
                                    + "' has unsupported format '." + extension + "' (" + file + ")");
        }
        return null;
    }

    /**
     * Resolves a metadata path against the installed pack directory. The priority is
     * strict: exact path, then case-insensitive full path, then same-basename ONLY when the
     * whole pack contains exactly one such file. Arbitrary suffix/basename substitution
     * across directories used to pick masks or same-named files with a different meaning,
     * which is a major cause of missing/blank icons. Results (including misses) are cached
     * until the next {@link #reload()}.
     */
    private File resolveFile(Pack pack, String relative, int density) {
        if (pack == null || relative == null || relative.isEmpty()) {
            return null;
        }
        String cacheKey = pack.id + '|' + relative + '|' + density;
        synchronized (this) {
            if (resolvedFiles.containsKey(cacheKey)) {
                return resolvedFiles.get(cacheKey);
            }
        }
        File result = null;
        File root = pack.dir;
        if (root != null && root.isDirectory()) {
            File exact = new File(root, relative);
            if (exact.isFile() && !isBlacklistedFile(exact)) {
                result = exact;
            } else {
                Map<String, File> index = getPackIndex(pack);
                String lower = normalizeLookupPath(relative);
                File caseInsensitive = index.get(lower);
                if (caseInsensitive != null && !isBlacklistedFile(caseInsensitive)) {
                    result = caseInsensitive;
                } else {
                    String baseName = fileNameOf(lower);
                    File baseMatch = null;
                    int baseMatches = 0;
                    for (Map.Entry<String, File> entry : index.entrySet()) {
                        if (fileNameOf(entry.getKey()).equals(baseName)
                                && !isBlacklistedFile(entry.getValue())) {
                            baseMatch = entry.getValue();
                            baseMatches++;
                        }
                    }
                    if (baseMatches == 1) {
                        result = baseMatch;
                    } else if (baseMatches > 1) {
                        logProblemOnce(pack.id + '|' + relative + "|ambiguous",
                                "icon path '" + relative + "' of pack '" + pack.id
                                        + "' matches " + baseMatches + " files by name; not substituting");
                    }
                }
            }
        }
        synchronized (this) {
            resolvedFiles.put(cacheKey, result);
        }
        return result;
    }

    private static String normalizeLookupPath(String path) {
        return path.replace('\\', '/').toLowerCase(Locale.ROOT);
    }

    private static String fileNameOf(String path) {
        int slash = path.lastIndexOf('/');
        return slash < 0 ? path : path.substring(slash + 1);
    }

    /** Never let a pack replace a resource that must keep its concrete drawable type. */
    private static boolean isBlacklistedFile(File file) {
        return file != null && isBlacklistedFile(file.getName());
    }

    private static boolean isBlacklistedFile(String fileName) {
        if (fileName == null) {
            return false;
        }
        int dot = fileName.lastIndexOf('.');
        String name = dot >= 0 ? fileName.substring(0, dot) : fileName;
        return isBlacklisted(name);
    }

    /** Lowercase relative path -> file for a pack, built lazily and cached. */
    private Map<String, File> getPackIndex(Pack pack) {
        synchronized (this) {
            Map<String, File> cached = packIndexes.get(pack.id);
            if (cached != null) {
                return cached;
            }
        }
        Map<String, File> index = new LinkedHashMap<>();
        collectPackFiles(pack.dir, "", index, 0);
        synchronized (this) {
            packIndexes.put(pack.id, index);
        }
        return index;
    }

    private static void collectPackFiles(File dir, String prefix, Map<String, File> out, int depth) {
        if (dir == null || depth > 12 || out.size() >= 10000) {
            return;
        }
        File[] children = dir.listFiles();
        if (children == null) {
            return;
        }
        for (File child : children) {
            // Non-compliant archives may store '\' as a separator; treat it like '/'.
            String name = child.getName().replace('\\', '/');
            if (child.isDirectory()) {
                collectPackFiles(child, prefix + name + '/', out, depth + 1);
            } else {
                out.put((prefix + name).toLowerCase(Locale.ROOT), child);
            }
        }
    }

    private void logProblemOnce(String key, String message) {
        synchronized (this) {
            if (!loggedProblems.add(key)) {
                return;
            }
        }
        FileLog.e("IconPackManager: " + message);
    }

    private Bitmap loadBitmap(String packId, String relative, File file, int density, int targetDensity,
                              int targetWidth, int targetHeight) {
        String extension = extensionOf(file.getName());
        if (!extension.equals("svg") && !isRasterExtension(extension)) {
            return null;
        }
        // The requested density bucket is part of the key, and so is the density of the
        // Resources that will own the BitmapDrawable: a bitmap tagged with one density but
        // drawn through another is scaled again and can measure almost zero (blank icon).
        String key = packId + '|' + relative + '|' + density + '|' + targetDensity
                + '|' + targetWidth + 'x' + targetHeight;
        synchronized (this) {
            Bitmap cached = bitmapCache.get(key);
            if (cached != null && !cached.isRecycled()) {
                if (cached.getWidth() > 0 && cached.getHeight() > 0) {
                    return cached;
                }
                logProblemOnce(packId + '|' + relative + "|cached-size",
                        "cached bitmap for '" + relative + "' has zero size; discarding");
                bitmapCache.remove(key);
            }
        }
        // Sizing must follow the target Resources' density, not the caller's bucket: the
        // default size for SVG/raster with no explicit hint is in dp and has to match the
        // density of the drawable that will render it.
        Bitmap bitmap = extension.equals("svg")
                ? decodeSvg(file, targetDensity, targetWidth, targetHeight)
                : decodeRaster(file, targetDensity, targetWidth, targetHeight);
        if (bitmap == null || bitmap.isRecycled()) {
            // Use a distinct key from the caller's "|decode" diagnostic so the caller's
            // message (which includes the resource name) is still emitted.
            logProblemOnce(packId + '|' + relative + "|decode-bitmap",
                    "icon '" + relative + "' decoded to a null or recycled bitmap");
            return null;
        }
        if (bitmap.getWidth() <= 0 || bitmap.getHeight() <= 0) {
            logProblemOnce(packId + '|' + relative + "|decode-size",
                    "icon '" + relative + "' decoded to " + bitmap.getWidth() + "x"
                            + bitmap.getHeight() + "; refusing to return a blank drawable");
            return null;
        }
        if (isFullyTransparent(bitmap)) {
            // A completely transparent decode would replace a visible icon with nothing.
            // Keep the original icon instead of leaving a hole in the UI.
            logProblemOnce(packId + '|' + relative + "|transparent",
                    "icon '" + relative + "' decoded to a fully transparent bitmap; keeping the original icon");
            return null;
        }
        // The bitmap is decoded at the original drawable's intrinsic pixel size. Tag it
        // with the SAME density as the Resources used by BitmapDrawable so Android does not
        // rescale it (a mismatch here is what made replaced icons render tiny or blank).
        bitmap.setDensity(targetDensity);
        synchronized (this) {
            bitmapCache.put(key, bitmap);
        }
        return bitmap;
    }

    /** Samples the bitmap on a grid; true only when every sampled pixel is fully transparent. */
    private static boolean isFullyTransparent(Bitmap bitmap) {
        if (bitmap == null || bitmap.isRecycled()) {
            return true;
        }
        final int width = bitmap.getWidth();
        final int height = bitmap.getHeight();
        if (width <= 0 || height <= 0) {
            return true;
        }
        final int stepX = Math.max(1, width / 16);
        final int stepY = Math.max(1, height / 16);
        for (int y = 0; y < height; y += stepY) {
            for (int x = 0; x < width; x += stepX) {
                if ((bitmap.getPixel(x, y) >>> 24) != 0) {
                    return false;
                }
            }
        }
        return true;
    }

    private Drawable loadDrawable(String packId, String relative, File file, int density,
                                  int targetWidth, int targetHeight, Resources resources) {
        String extension = extensionOf(file.getName());
        if (extension.equals("xml")) {
            return loadXmlDrawable(packId, relative, file, density, targetWidth, targetHeight, resources);
        }
        if (!extension.equals("svg") && !isRasterExtension(extension)) {
            return null;
        }
        Resources target = resources != null ? resources : ApplicationLoader.applicationContext.getResources();
        int targetDensity = densityOf(target);
        Bitmap bitmap = loadBitmap(packId, relative, file, density, targetDensity, targetWidth, targetHeight);
        if (bitmap == null) {
            return null;
        }
        BitmapDrawable drawable = new BitmapDrawable(target, bitmap);
        // Pin the drawable's target density to the same value as the bitmap so its intrinsic
        // size is exactly the decoded (original) pixel size and it can never be scaled to a
        // near-zero/blank icon by a density mismatch.
        drawable.setTargetDensity(targetDensity);
        return ensureVisibleSize(drawable, packId, relative, targetWidth, targetHeight, targetDensity);
    }

    /** Android vector/layer-list/selector XML, inflated and cached as a ConstantState. */
    private Drawable loadXmlDrawable(String packId, String relative, File file, int density,
                                     int targetWidth, int targetHeight, Resources resources) {
        Resources target = resources != null ? resources : ApplicationLoader.applicationContext.getResources();
        // A ConstantState can carry the resources/theme it was inflated with. Including the
        // requesting Resources identity keeps states from two activities/themes apart.
        String key = packId + '|' + relative + '|' + density + '|' + targetWidth + 'x' + targetHeight
                + '|' + System.identityHashCode(target);
        synchronized (this) {
            Drawable.ConstantState state = drawableCache.get(key);
            if (state != null) {
                Drawable cached = instantiateState(state, target);
                if (cached != null) {
                    return ensureVisibleSize(cached, packId, relative, targetWidth, targetHeight,
                            densityOf(target));
                }
                drawableCache.remove(key);
            }
        }
        // A drawable that references itself would otherwise inflate forever.
        Set<String> inflating = INFLATING.get();
        if (!inflating.add(key)) {
            logProblemOnce(packId + '|' + relative + "|recursive",
                    "XML icon '" + relative + "' of pack '" + packId + "' references itself; skipping");
            return null;
        }
        Drawable drawable;
        try {
            drawable = inflateXmlDrawable(file, target);
        } finally {
            inflating.remove(key);
        }
        if (drawable == null) {
            return null;
        }
        Drawable.ConstantState state = drawable.getConstantState();
        if (state != null && !state.canApplyTheme()) {
            // Cache a pristine template; each caller gets its own mutated instance below.
            synchronized (this) {
                drawableCache.put(key, state);
            }
        }
        Drawable result = drawable.mutate();
        if (result == null) {
            result = drawable;
        }
        return ensureVisibleSize(result, packId, relative, targetWidth, targetHeight,
                densityOf(target));
    }

    private static Drawable instantiateState(Drawable.ConstantState state, Resources resources) {
        try {
            Drawable drawable = state.newDrawable(resources);
            if (drawable == null) {
                return null;
            }
            Drawable mutated = drawable.mutate();
            return mutated != null ? mutated : drawable;
        } catch (Throwable e) {
            FileLog.e("IconPackManager: cannot instantiate cached XML drawable state", e);
            return null;
        }
    }

    private static int densityOf(Resources resources) {
        int density = resources == null ? 0 : resources.getDisplayMetrics().densityDpi;
        if (density <= 0 && AndroidUtilities.displayMetrics != null) {
            density = AndroidUtilities.displayMetrics.densityDpi;
        }
        return density > 0 ? density : 160;
    }

    /**
     * A replacement must occupy the same bounds as the drawable it replaces. Vector/selector
     * XML from packs frequently has no intrinsic size, which makes an ImageView measure zero
     * and render nothing. Give such drawables explicit bounds and a fixed intrinsic size so
     * they can never disappear.
     */
    private Drawable ensureVisibleSize(Drawable drawable, String packId, String relative,
                                       int targetWidth, int targetHeight, int targetDensity) {
        if (drawable == null) {
            return null;
        }
        int defaultSize = Math.max(1, Math.round(24 * targetDensity / 160f));
        int width = targetWidth > 0 ? targetWidth : defaultSize;
        int height = targetHeight > 0 ? targetHeight : defaultSize;
        if (width > 0 && height > 0) {
            drawable.setBounds(0, 0, width, height);
        }
        int intrinsicWidth = drawable.getIntrinsicWidth();
        int intrinsicHeight = drawable.getIntrinsicHeight();
        if (intrinsicWidth <= 0 || intrinsicHeight <= 0) {
            logProblemOnce(packId + '|' + relative + "|size",
                    "icon '" + relative + "' has no intrinsic size (" + intrinsicWidth + "x"
                            + intrinsicHeight + "); forcing " + width + "x" + height + " bounds");
            return new SizedDrawable(drawable, width, height);
        }
        return drawable;
    }

    /** Wraps a sizeless pack drawable with fixed intrinsic bounds; delegates all drawing. */
    private static final class SizedDrawable extends Drawable {
        private Drawable delegate;
        private final int width;
        private final int height;

        SizedDrawable(Drawable delegate, int width, int height) {
            this.delegate = delegate;
            this.width = Math.max(1, width);
            this.height = Math.max(1, height);
        }

        @Override
        public void draw(Canvas canvas) {
            delegate.draw(canvas);
        }

        @Override
        public void setBounds(int left, int top, int right, int bottom) {
            super.setBounds(left, top, right, bottom);
            delegate.setBounds(left, top, right, bottom);
        }

        @Override
        public void setAlpha(int alpha) {
            delegate.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            delegate.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return delegate.getOpacity();
        }

        @Override
        public int getIntrinsicWidth() {
            return width;
        }

        @Override
        public int getIntrinsicHeight() {
            return height;
        }

        @Override
        public boolean setState(int[] stateSet) {
            return delegate.setState(stateSet);
        }

        @Override
        public int[] getState() {
            return delegate.getState();
        }

        @Override
        public boolean isStateful() {
            return delegate.isStateful();
        }

        @Override
        protected boolean onLevelChange(int level) {
            return super.onLevelChange(level) | delegate.setLevel(level);
        }

        @Override
        public boolean setVisible(boolean visible, boolean restart) {
            return super.setVisible(visible, restart) | delegate.setVisible(visible, restart);
        }

        @Override
        public void jumpToCurrentState() {
            delegate.jumpToCurrentState();
        }

        @Override
        public void setAutoMirrored(boolean mirrored) {
            delegate.setAutoMirrored(mirrored);
        }

        @Override
        public boolean isAutoMirrored() {
            return delegate.isAutoMirrored();
        }

        @Override
        public Drawable mutate() {
            Drawable mutated = delegate.mutate();
            if (mutated != null && mutated != delegate) {
                delegate = mutated;
                delegate.setBounds(getBounds());
            }
            return this;
        }
    }

    private static Drawable inflateXmlDrawable(File file, Resources resources) {
        byte[] data;
        try {
            data = readBytes(file, MAX_SINGLE_FILE);
        } catch (Throwable e) {
            FileLog.e("IconPackManager: cannot read " + file, e);
            return null;
        }
        return data == null ? null : inflateXmlDrawable(data, resources);
    }

    /**
     * Inflates an XML drawable from raw bytes. Handles Android vector drawables on top of
     * the framework's other XML drawable types; any failure returns null and is logged.
     */
    private static Drawable inflateXmlDrawable(byte[] data, Resources resources) {
        if (data == null || resources == null) {
            return null;
        }
        try {
            XmlPullParser parser = xmlParser(data);
            if (parser != null) {
                Drawable drawable = Drawable.createFromXml(resources, parser);
                if (drawable == null) {
                    FileLog.e("IconPackManager: XML drawable inflated to null drawable");
                }
                return drawable;
            }
            FileLog.e("IconPackManager: XML drawable has no root element");
        } catch (Throwable e) {
            FileLog.e("IconPackManager: cannot inflate XML drawable", e);
        }
        return null;
    }

    private static XmlPullParser xmlParser(byte[] data) throws Exception {
        XmlPullParser parser = Xml.newPullParser();
        parser.setInput(new ByteArrayInputStream(data), "UTF-8");
        int type;
        while ((type = parser.next()) != XmlPullParser.START_TAG
                && type != XmlPullParser.END_DOCUMENT) {
            // skip the prolog until the root tag
        }
        return type == XmlPullParser.START_TAG ? parser : null;
    }

    private static byte[] readBytes(File file, long max) throws IOException {
        if (file == null || !file.isFile()) {
            return null;
        }
        long length = file.length();
        if (length <= 0 || length > max) {
            return null;
        }
        try (InputStream in = new FileInputStream(file)) {
            return readStreamBytes(in, max);
        }
    }

    private static byte[] readStreamBytes(InputStream in, long max) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        while ((read = in.read(buffer)) != -1) {
            if (out.size() + (long) read > max) {
                return null;
            }
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    private static Bitmap decodeSvg(File file, int density, int targetWidth, int targetHeight) {
        int width = targetWidth > 0 ? targetWidth : Math.max(1, (int) (24 * density / 160f));
        int height = targetHeight > 0 ? targetHeight : width;
        try (InputStream in = new FileInputStream(file)) {
            return SvgHelper.getBitmap(in, width, height, false);
        } catch (Throwable e) {
            FileLog.e("IconPackManager: cannot render " + file, e);
            return null;
        }
    }

    private static Bitmap decodeRaster(File file, int density, int targetWidth, int targetHeight) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
        int sourceWidth = bounds.outWidth;
        int sourceHeight = bounds.outHeight;
        if (sourceWidth <= 0 || sourceHeight <= 0
                || (long) sourceWidth * sourceHeight > 100_000_000L) {
            return null;
        }
        int width;
        int height;
        if (targetWidth > 0 && targetHeight > 0) {
            width = targetWidth;
            height = targetHeight;
        } else if (targetWidth > 0) {
            width = targetWidth;
            height = Math.max(1, (int) ((long) sourceHeight * targetWidth / sourceWidth));
        } else if (targetHeight > 0) {
            height = targetHeight;
            width = Math.max(1, (int) ((long) sourceWidth * targetHeight / sourceHeight));
        } else {
            width = sourceWidth;
            height = sourceHeight;
            int max = Math.max(1, (int) (512 * density / 160f));
            if (width > max || height > max) {
                float scale = Math.min(max / (float) width, max / (float) height);
                width = Math.max(1, (int) (width * scale));
                height = Math.max(1, (int) (height * scale));
            }
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = 1;
        while (sourceWidth / (options.inSampleSize * 2) >= width
                && sourceHeight / (options.inSampleSize * 2) >= height) {
            options.inSampleSize *= 2;
        }
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap bitmap = BitmapFactory.decodeFile(file.getAbsolutePath(), options);
        if (bitmap == null) {
            return null;
        }
        if (bitmap.getWidth() != width || bitmap.getHeight() != height) {
            Bitmap scaled = Bitmap.createScaledBitmap(bitmap, width, height, true);
            if (scaled != bitmap) {
                bitmap.recycle();
                bitmap = scaled;
            }
        }
        return bitmap;
    }

    // ---- Chat document handler ----

    /** Called for a .icons document opened in a chat: preview, then install (or delete if present). */
    public void handleIconPack(BaseFragment fragment, File archive) {
        if (fragment == null || fragment.getParentActivity() == null || archive == null) {
            return;
        }
        Utilities.globalQueue.postRunnable(() -> {
            final Pack preview = parseArchive(archive);
            final List<Bitmap> previews = preview == null
                    ? Collections.emptyList()
                    : loadPreviewBitmaps(archive, preview, IconPackInstallSheet.PREVIEW_COUNT, AndroidUtilities.dp(40));
            AndroidUtilities.runOnUIThread(() -> {
                if (fragment.getParentActivity() == null) {
                    return;
                }
                if (preview == null) {
                    BulletinFactory.of(fragment)
                            .createSimpleBulletin(R.raw.error,
                                    LocaleController.getString(R.string.HihigramIconPackInvalid))
                            .show();
                    return;
                }
                new IconPackInstallSheet(fragment, archive, preview, isInstalled(preview.id), previews).show();
            });
        });
    }

    // ---- Helpers ----

    /**
     * Localized "N icons" label. The string is looked up by name so a missing
     * localization entry cannot break the build; the English fallback stays readable.
     */
    public static CharSequence formatIconCount(Context context, int count) {
        if (context != null) {
            try {
                int id = context.getResources().getIdentifier("HihigramIconPackIconsCount",
                        "string", context.getPackageName());
                if (id != 0) {
                    return LocaleController.formatString("HihigramIconPackIconsCount", id, count);
                }
            } catch (Throwable ignored) {
            }
        }
        return count + " icons";
    }

    private static final java.util.Set<String> BLACKLIST = new java.util.HashSet<>(java.util.Arrays.asList(
            "bar_selector", "blockpanel", "circle", "circle_big", "dice", "dino_pic",
            "camera_btn", "cancel_big", "etg_splash", "ev_minus", "ev_plus",
            "chats_archive_arrow", "chats_archive_box", "chats_archive_muted", "chats_archive_pin",
            "chats_widget_preview", "contacts_widget_preview", "fast_scroll_empty", "field_carret_empty"
    ));

    private static boolean isRasterExtension(String name) {
        String extension = extensionOf(name);
        return extension.equals("png") || extension.equals("webp")
                || extension.equals("jpg") || extension.equals("jpeg");
    }

    private static String extensionOf(String fileName) {
        if (fileName == null) {
            return "";
        }
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? "" : fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static boolean isValidResourceName(String name) {
        if (name == null || name.isEmpty()) {
            return false;
        }
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9') || c == '_';
            if (!ok) {
                return false;
            }
        }
        return true;
    }

    private static boolean isValidPackId(String id) {
        return id != null && !id.isEmpty() && !".".equals(id) && !"..".equals(id)
                && id.indexOf('/') < 0 && id.indexOf('\\') < 0 && id.indexOf(0) < 0;
    }

    private static String sanitizeId(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder(trimmed.length());
        for (int i = 0; i < trimmed.length() && sb.length() < 64; i++) {
            char c = trimmed.charAt(i);
            if (c == '/' || c == '\\' || c == 0) {
                sb.append('_');
            } else {
                sb.append(c);
            }
        }
        String id = sb.toString().trim();
        while (id.startsWith(".")) {
            id = id.substring(1);
        }
        if (id.isEmpty() || ".".equals(id) || "..".equals(id)) {
            return null;
        }
        return id;
    }

    private static String normalizeRelativePath(String path) {
        if (path == null || path.isEmpty() || path.indexOf(0) >= 0) {
            return null;
        }
        path = path.replace('\\', '/');
        List<String> parts = new ArrayList<>();
        int start = 0;
        int length = path.length();
        while (start <= length) {
            int end = path.indexOf('/', start);
            if (end < 0) {
                end = length;
            }
            String part = path.substring(start, end);
            if ("..".equals(part)) {
                if (parts.isEmpty()) {
                    return null;
                }
                parts.remove(parts.size() - 1);
            } else if (!part.isEmpty() && !".".equals(part)) {
                parts.add(part);
            }
            start = end + 1;
        }
        if (parts.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (sb.length() > 0) {
                sb.append('/');
            }
            sb.append(part);
        }
        return sb.toString();
    }

    private static File findMeta(File dir) {
        File direct = new File(dir, META);
        if (direct.isFile()) {
            return direct;
        }
        File[] children = dir.listFiles();
        if (children != null) {
            for (File child : children) {
                if (child.isDirectory()) {
                    File nested = new File(child, META);
                    if (nested.isFile()) {
                        return nested;
                    }
                }
            }
        }
        return null;
    }

    private static boolean extract(File archive, File target) {
        deleteRecursive(target);
        if (!target.mkdirs()) {
            return false;
        }
        long total = 0;
        int count = 0;
        try {
            String canonicalTarget = target.getCanonicalPath() + File.separator;
            try (ZipInputStream zip = new ZipInputStream(new FileInputStream(archive))) {
                ZipEntry entry;
                byte[] buffer = new byte[16 * 1024];
                while ((entry = zip.getNextEntry()) != null) {
                    String name = entry.getName();
                    if (name == null || name.isEmpty()) {
                        continue;
                    }
                    if (++count > MAX_ENTRIES) {
                        throw new IOException("too many entries");
                    }
                    if (name.indexOf("..") >= 0 || name.startsWith("/") || name.startsWith("\\")) {
                        throw new IOException("invalid entry name");
                    }
                    File out = new File(target, name);
                    String path = out.getCanonicalPath();
                    if (!path.startsWith(canonicalTarget)) {
                        throw new IOException("zip slip");
                    }
                    if (entry.isDirectory()) {
                        //noinspection ResultOfMethodCallIgnored
                        out.mkdirs();
                        continue;
                    }
                    if (entry.getSize() > MAX_SINGLE_FILE) {
                        throw new IOException("file too large");
                    }
                    File parent = out.getParentFile();
                    if (parent != null && !parent.exists() && !parent.mkdirs()) {
                        throw new IOException("cannot create directory");
                    }
                    long written = 0;
                    try (OutputStream os = new FileOutputStream(out)) {
                        int read;
                        while ((read = zip.read(buffer)) != -1) {
                            written += read;
                            total += read;
                            if (written > MAX_SINGLE_FILE) {
                                throw new IOException("file too large");
                            }
                            if (total > MAX_TOTAL_UNCOMPRESSED) {
                                throw new IOException("archive too large");
                            }
                            os.write(buffer, 0, read);
                        }
                    }
                    long compressed = entry.getCompressedSize();
                    if (compressed > 0 && (double) written / compressed > MAX_COMPRESSION_RATIO) {
                        throw new IOException("suspicious compression ratio");
                    }
                }
            }
            return true;
        } catch (Throwable e) {
            FileLog.e("IconPackManager: cannot extract .icons", e);
            deleteRecursive(target);
            return false;
        }
    }

    private static boolean copyRecursively(File source, File target) {
        if (source == null || !source.exists()) {
            return false;
        }
        if (source.isDirectory()) {
            //noinspection ResultOfMethodCallIgnored
            target.mkdirs();
            File[] children = source.listFiles();
            if (children != null) {
                for (File child : children) {
                    if (!copyRecursively(child, new File(target, child.getName()))) {
                        return false;
                    }
                }
            }
            return true;
        }
        File parent = target.getParentFile();
        if (parent != null) {
            //noinspection ResultOfMethodCallIgnored
            parent.mkdirs();
        }
        try (InputStream in = new FileInputStream(source);
             OutputStream out = new FileOutputStream(target)) {
            byte[] buffer = new byte[16 * 1024];
            int read;
            while ((read = in.read(buffer)) > 0) {
                out.write(buffer, 0, read);
            }
            return true;
        } catch (Throwable e) {
            FileLog.e("IconPackManager: cannot copy " + source, e);
            return false;
        }
    }

    private static String readText(File file, long max) {
        try (InputStream in = new FileInputStream(file)) {
            return readStream(in, max);
        } catch (Throwable e) {
            FileLog.e("IconPackManager: cannot read " + file, e);
            return null;
        }
    }

    private static String readEntry(ZipFile zip, ZipEntry entry, long max) {
        try (InputStream in = zip.getInputStream(entry)) {
            return readStream(in, max);
        } catch (Throwable e) {
            FileLog.e("IconPackManager: cannot read zip entry " + entry.getName(), e);
            return null;
        }
    }

    private static String readStream(InputStream in, long max) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        while ((read = in.read(buffer)) != -1) {
            if (out.size() + (long) read > max) {
                return null;
            }
            out.write(buffer, 0, read);
        }
        return out.toString(StandardCharsets.UTF_8.name());
    }

    private static void deleteRecursive(File file) {
        if (file == null || !file.exists()) {
            return;
        }
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                deleteRecursive(child);
            }
        }
        //noinspection ResultOfMethodCallIgnored
        file.delete();
    }
}
