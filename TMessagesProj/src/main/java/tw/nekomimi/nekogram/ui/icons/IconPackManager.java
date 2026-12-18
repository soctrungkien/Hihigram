package tw.nekomimi.nekogram.ui.icons;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Imported .icons packs. Built-in icon packs stay untouched: user packs are checked first. */
public final class IconPackManager {

    public static final String PACK_EXTENSION = ".icons";
    private static final String PREFS = "hihigram_icon_packs";
    private static final String KEY_ACTIVE = "active_packs";
    private static final String META = "metadata.json";

    public static final class Pack {
        public final String id;
        public final String name;
        public final String author;
        public final String version;
        public final Map<String, String> icons = new HashMap<>();
        public final File dir;

        Pack(String id, String name, String author, String version, File dir) {
            this.id = id;
            this.name = name;
            this.author = author;
            this.version = version;
            this.dir = dir;
        }
    }

    private static final IconPackManager INSTANCE = new IconPackManager();
    private final List<Pack> packs = new ArrayList<>();
    private boolean loaded;

    private IconPackManager() {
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

    private static List<String> activeIds() {
        SharedPreferences p = prefs();
        String raw = p == null ? null : p.getString(KEY_ACTIVE, "");
        List<String> ids = new ArrayList<>();
        if (raw != null && !raw.isEmpty()) {
            Collections.addAll(ids, raw.split(","));
        }
        return ids;
    }

    public static boolean isIconPack(String name) {
        return name != null && name.toLowerCase(Locale.ROOT).endsWith(PACK_EXTENSION);
    }

    public synchronized void reload() {
        packs.clear();
        loaded = true;
        File root = getPacksDirectory();
        if (root == null || !root.isDirectory()) {
            return;
        }
        File[] dirs = root.listFiles();
        if (dirs == null) {
            return;
        }
        for (File dir : dirs) {
            if (!dir.isDirectory()) {
                continue;
            }
            Pack pack = parse(new File(dir, META), dir);
            if (pack != null) {
                packs.add(pack);
            }
        }
        // Highest priority = first active id.
        List<String> ids = activeIds();
        packs.sort((a, b) -> {
            int ia = ids.indexOf(a.id);
            int ib = ids.indexOf(b.id);
            return Integer.compare(ia < 0 ? 100 : ia, ib < 0 ? 100 : ib);
        });
    }

    private static Pack parse(File meta, File dir) {
        if (meta == null || !meta.isFile()) {
            return null;
        }
        try {
            byte[] bytes = new byte[(int) meta.length()];
            try (InputStream in = new java.io.FileInputStream(meta)) {
                int read;
                int offset = 0;
                while (offset < bytes.length && (read = in.read(bytes, offset, bytes.length - offset)) != -1) {
                    offset += read;
                }
            }
            JSONObject json = new JSONObject(new String(bytes, java.nio.charset.StandardCharsets.UTF_8));
            String name = json.optString("packName", "");
            String id = json.optString("packId", dir.getName());
            if (name.isEmpty() || id.contains("/") || id.contains("\\")) {
                return null;
            }
            Pack pack = new Pack(id, name, json.optString("author", ""), json.optString("version", "1.0"), dir);
            JSONObject icons = json.optJSONObject("icons");
            if (icons != null) {
                java.util.Iterator<String> keys = icons.keys();
                while (keys.hasNext()) {
                    String key = keys.next();
                    String value = icons.optString(key, null);
                    if (value != null && !value.contains("..") && !value.startsWith("/")) {
                        pack.icons.put(key, value);
                    }
                }
            }
            return pack;
        } catch (Throwable e) {
            FileLog.e("IconPackManager: cannot parse " + meta, e);
            return null;
        }
    }

    /** Reads metadata from a .icons archive without installing it. */
    public Pack parseArchive(File archive) {
        File root = getPacksDirectory();
        if (root == null) {
            return null;
        }
        File temp = new File(root, ".preview_" + System.currentTimeMillis());
        if (!extract(archive, temp)) {
            return null;
        }
        File meta = findMeta(temp);
        Pack pack = meta == null ? null : parse(meta, meta.getParentFile());
        deleteRecursive(temp);
        return pack;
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
        if (!target.exists() && !target.mkdirs()) {
            return false;
        }
        try {
            String canonical = target.getCanonicalPath() + File.separator;
            try (ZipInputStream zip = new ZipInputStream(new java.io.FileInputStream(archive))) {
                ZipEntry entry;
                byte[] buffer = new byte[8192];
                while ((entry = zip.getNextEntry()) != null) {
                    String name = entry.getName();
                    if (name == null || name.isEmpty()) {
                        continue;
                    }
                    File out = new File(target, name);
                    String path = out.getCanonicalPath();
                    if (!path.startsWith(canonical)) {
                        return false;
                    }
                    if (entry.isDirectory()) {
                        //noinspection ResultOfMethodCallIgnored
                        out.mkdirs();
                        continue;
                    }
                    File parent = out.getParentFile();
                    if (parent != null) {
                        //noinspection ResultOfMethodCallIgnored
                        parent.mkdirs();
                    }
                    try (OutputStream os = new FileOutputStream(out)) {
                        int read;
                        while ((read = zip.read(buffer)) != -1) {
                            os.write(buffer, 0, read);
                        }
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

    public boolean install(File archive) {
        File root = getPacksDirectory();
        if (root == null || !archive.isFile()) {
            return false;
        }
        Pack parsed = parseArchive(archive);
        if (parsed == null) {
            return false;
        }
        File target = new File(root, parsed.id);
        deleteRecursive(target);
        if (!extract(archive, target)) {
            return false;
        }
        SharedPreferences p = prefs();
        if (p != null) {
            String raw = p.getString(KEY_ACTIVE, "");
            if (!raw.isEmpty()) {
                p.edit().putString(KEY_ACTIVE, parsed.id + "," + raw).apply();
            } else {
                p.edit().putString(KEY_ACTIVE, parsed.id).apply();
            }
        }
        reload();
        return true;
    }

    public void delete(String id) {
        File root = getPacksDirectory();
        if (root != null) {
            deleteRecursive(new File(root, id));
        }
        SharedPreferences p = prefs();
        if (p != null) {
            List<String> ids = activeIds();
            ids.remove(id);
            p.edit().putString(KEY_ACTIVE, String.join(",", ids)).apply();
        }
        reload();
    }

    public void toggle(String id) {
        SharedPreferences p = prefs();
        if (p == null) {
            return;
        }
        List<String> ids = activeIds();
        if (ids.contains(id)) {
            ids.remove(id);
        } else {
            ids.add(0, id);
        }
        p.edit().putString(KEY_ACTIVE, String.join(",", ids)).apply();
        reload();
    }

    public boolean isActive(String id) {
        return activeIds().contains(id);
    }

    public List<Pack> getPacks() {
        if (!loaded) {
            reload();
        }
        return packs;
    }

    /** Returns a replacement drawable from active packs, or null to keep built-in/original icons. */
    public Drawable getDrawable(String resourceName, int density) {
        if (resourceName == null) {
            return null;
        }
        if (!loaded) {
            reload();
        }
        for (Pack pack : packs) {
            if (!isActive(pack.id)) {
                continue;
            }
            String relative = pack.icons.get(resourceName);
            if (relative == null) {
                continue;
            }
            File file = new File(pack.dir, relative);
            if (!file.isFile()) {
                continue;
            }
            try {
                Bitmap bitmap = BitmapFactory.decodeFile(file.getAbsolutePath());
                if (bitmap != null) {
                    return new BitmapDrawable(ApplicationLoader.applicationContext.getResources(), bitmap);
                }
            } catch (Throwable e) {
                FileLog.e("IconPackManager: cannot decode " + file, e);
            }
        }
        return null;
    }

    /** Called for a .icons document opened in a chat: preview, then install (or delete if present). */
    public void handleIconPack(org.telegram.ui.ActionBar.BaseFragment fragment, File archive) {
        if (fragment == null || fragment.getParentActivity() == null || archive == null) {
            return;
        }
        Pack preview = parseArchive(archive);
        if (preview == null) {
            org.telegram.ui.Components.BulletinFactory.of(fragment)
                    .createSimpleBulletin(org.telegram.messenger.R.raw.error,
                            org.telegram.messenger.LocaleController.getString(org.telegram.messenger.R.string.HihigramIconPackInvalid))
                    .show();
            return;
        }
        boolean installed = new File(getPacksDirectory(), preview.id).isDirectory();
        org.telegram.ui.ActionBar.AlertDialog.Builder builder =
                new org.telegram.ui.ActionBar.AlertDialog.Builder(fragment.getParentActivity(), fragment.getResourceProvider());
        builder.setTitle(preview.name);
        String info = (preview.author.isEmpty() ? "" : preview.author + " · ") + preview.version
                + "\n" + preview.icons.size() + " icons";
        builder.setMessage(info);
        if (installed) {
            builder.setPositiveButton(org.telegram.messenger.LocaleController.getString(org.telegram.messenger.R.string.Delete), (d, w) -> {
                delete(preview.id);
                org.telegram.ui.Components.BulletinFactory.of(fragment)
                        .createSimpleBulletin(org.telegram.messenger.R.raw.contact_check, preview.name).show();
            });
        } else {
            builder.setPositiveButton(org.telegram.messenger.LocaleController.getString(org.telegram.messenger.R.string.HihigramIconPackInstall), (d, w) -> {
                boolean ok = install(archive);
                org.telegram.ui.Components.BulletinFactory.of(fragment)
                        .createSimpleBulletin(ok ? org.telegram.messenger.R.raw.contact_check : org.telegram.messenger.R.raw.error, preview.name).show();
            });
        }
        builder.setNegativeButton(org.telegram.messenger.LocaleController.getString(org.telegram.messenger.R.string.Cancel), null);
        fragment.showDialog(builder.create());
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
