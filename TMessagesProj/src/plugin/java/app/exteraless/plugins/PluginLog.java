package app.exteraless.plugins;

import android.content.Context;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.DispatchQueue;
import org.telegram.messenger.FileLog;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-plugin log with a bounded in-memory ring buffer and an optional file
 * mirror.
 *
 * <p>Memory is authoritative: {@link #read(String)} and the JSON exports are
 * always up to date, even if the asynchronous file writer has not run yet.
 * Each plugin keeps at most {@link #MAX_ENTRIES_PER_PLUGIN} entries and
 * {@link #MAX_BYTES_PER_PLUGIN} bytes; the oldest entries are evicted first.
 * The file mirror (enabled by default, see {@link #setFileOutputEnabled(boolean)})
 * lives in {@code files/plugin_logs} (or cache if files are unavailable) and
 * rotates at the same size limit.
 */
public final class PluginLog {

    public static final int MAX_ENTRIES_PER_PLUGIN = 500;
    public static final int MAX_BYTES_PER_PLUGIN = 256 * 1024;

    private static final int ENTRY_OVERHEAD_BYTES = 64;
    private static final String DIR = "plugin_logs";
    private static final String CURRENT_SUFFIX = ".log";
    private static final String PREVIOUS_SUFFIX = ".1.log";
    private static final String ENGINE_ID = "engine";

    private static final ConcurrentHashMap<String, Buffer> BUFFERS = new ConcurrentHashMap<>();
    private static final SimpleDateFormat LINE_TIME = new SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US);
    private static final SimpleDateFormat FILE_TIME = new SimpleDateFormat("yyyy_MM_dd-HH_mm_ss", Locale.US);

    private static volatile boolean fileOutput = true;
    private static volatile DispatchQueue queue;

    private PluginLog() {
    }

    /** One log line. Immutable apart from the buffer bookkeeping. */
    public static final class Entry {
        public final long time;
        public final String pluginId;
        public final String level;
        public final String thread;
        public final String message;

        Entry(long time, String pluginId, String level, String thread, String message) {
            this.time = time;
            this.pluginId = pluginId;
            this.level = level;
            this.thread = thread;
            this.message = message;
        }

        public JSONObject toJson() throws JSONException {
            JSONObject json = new JSONObject();
            json.put("time", time);
            json.put("pluginId", pluginId);
            json.put("level", level);
            json.put("thread", thread);
            json.put("message", message);
            return json;
        }

        int size() {
            return ENTRY_OVERHEAD_BYTES + utf8(pluginId) + utf8(level) + utf8(thread) + utf8(message);
        }
    }

    public static void append(String pluginId, String level, String message) {
        if (message == null || message.isEmpty()) {
            return;
        }
        final String id = normalizeId(pluginId);
        final Entry entry = new Entry(System.currentTimeMillis(), id,
                level == null || level.isEmpty() ? "I" : level,
                Thread.currentThread().getName(), message);
        buffer(id).add(entry);
        if (fileOutput) {
            final DispatchQueue q = queue();
            if (q != null) {
                q.postRunnable(() -> write(entry));
            }
        }
    }

    /** Entries of one plugin, oldest first. */
    public static List<Entry> read(String pluginId) {
        final Buffer buffer = BUFFERS.get(normalizeId(pluginId));
        return buffer == null ? new ArrayList<Entry>() : buffer.snapshot();
    }

    /** Entries of all plugins, oldest first. */
    public static List<Entry> readAll() {
        final List<Entry> out = new ArrayList<>();
        for (Buffer buffer : BUFFERS.values()) {
            out.addAll(buffer.snapshot());
        }
        Collections.sort(out, new Comparator<Entry>() {
            @Override
            public int compare(Entry a, Entry b) {
                return Long.compare(a.time, b.time);
            }
        });
        return out;
    }

    /** Plugin ids that currently have entries, sorted. */
    public static List<String> pluginIds() {
        final List<String> ids = new ArrayList<>(BUFFERS.keySet());
        Collections.sort(ids);
        return ids;
    }

    public static JSONArray exportJson(String pluginId) {
        final JSONArray array = new JSONArray();
        for (Entry entry : read(pluginId)) {
            try {
                array.put(entry.toJson());
            } catch (JSONException ignored) {
                // A single bad entry must not break the export.
            }
        }
        return array;
    }

    public static JSONObject exportJson() {
        final JSONObject root = new JSONObject();
        try {
            root.put("generatedAt", System.currentTimeMillis());
            root.put("appVersion", BuildVars.BUILD_VERSION_STRING);
            root.put("android", Build.VERSION.RELEASE);
            root.put("device", Build.MANUFACTURER + " " + Build.MODEL);
            final JSONObject plugins = new JSONObject();
            for (String id : pluginIds()) {
                plugins.put(id, exportJson(id));
            }
            root.put("plugins", plugins);
        } catch (JSONException ignored) {
        }
        return root;
    }

    /** Writes the JSON export to the app logs directory; returns the file or null. */
    public static File export() {
        final File target = AndroidUtilities.getLogsDir();
        if (target == null) {
            return null;
        }
        final File out = new File(target, "plugins-" + format(FILE_TIME, System.currentTimeMillis()) + ".json");
        try (Writer writer = new OutputStreamWriter(new FileOutputStream(out), StandardCharsets.UTF_8)) {
            writer.write(exportJson().toString(2));
            writer.write('\n');
        } catch (Exception e) {
            FileLog.e("PluginLog: export failed", e);
            return null;
        }
        return out;
    }

    /** All mirrored log files, current and rotated. */
    public static File[] files() {
        final File dir = dir();
        if (dir == null) {
            return new File[0];
        }
        final File[] list = dir.listFiles();
        if (list == null) {
            return new File[0];
        }
        final List<File> out = new ArrayList<>();
        for (File file : list) {
            if (file.isFile() && file.getName().endsWith(CURRENT_SUFFIX)) {
                out.add(file);
            }
        }
        Collections.sort(out, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return a.getName().compareTo(b.getName());
            }
        });
        return out.toArray(new File[0]);
    }

    /** Mirrored files of one plugin: rotated file first, then the current one. */
    public static File[] files(String pluginId) {
        final File dir = dir();
        if (dir == null) {
            return new File[0];
        }
        final String base = fileName(normalizeId(pluginId));
        final File previous = new File(dir, base + PREVIOUS_SUFFIX);
        final File current = new File(dir, base + CURRENT_SUFFIX);
        if (previous.exists() && current.exists()) {
            return new File[]{previous, current};
        }
        if (current.exists()) {
            return new File[]{current};
        }
        if (previous.exists()) {
            return new File[]{previous};
        }
        return new File[0];
    }

    /** Drops every buffer and deletes the mirrored files. */
    public static void clear() {
        BUFFERS.clear();
        final File dir = dir();
        final DispatchQueue q = queue();
        if (dir != null && q != null) {
            q.postRunnable(() -> deleteAll(dir));
        }
    }

    public static void clear(String pluginId) {
        final String id = normalizeId(pluginId);
        BUFFERS.remove(id);
        final File dir = dir();
        final DispatchQueue q = queue();
        if (dir != null && q != null) {
            final String base = fileName(id);
            q.postRunnable(() -> {
                new File(dir, base + CURRENT_SUFFIX).delete();
                new File(dir, base + PREVIOUS_SUFFIX).delete();
            });
        }
    }

    public static void setFileOutputEnabled(boolean enabled) {
        fileOutput = enabled;
    }

    public static boolean isFileOutputEnabled() {
        return fileOutput;
    }

    private static final class Buffer {
        private final ArrayDeque<Entry> entries = new ArrayDeque<>();
        private long bytes;

        synchronized void add(Entry entry) {
            entries.addLast(entry);
            bytes += entry.size();
            while (!entries.isEmpty()
                    && (entries.size() > MAX_ENTRIES_PER_PLUGIN || bytes > MAX_BYTES_PER_PLUGIN)) {
                final Entry removed = entries.pollFirst();
                if (removed != null) {
                    bytes -= removed.size();
                }
            }
        }

        synchronized List<Entry> snapshot() {
            return new ArrayList<>(entries);
        }
    }

    private static Buffer buffer(String id) {
        Buffer buffer = BUFFERS.get(id);
        if (buffer == null) {
            final Buffer created = new Buffer();
            buffer = BUFFERS.putIfAbsent(id, created);
            if (buffer == null) {
                buffer = created;
            }
        }
        return buffer;
    }

    private static String normalizeId(String pluginId) {
        return pluginId == null || pluginId.isEmpty() ? ENGINE_ID : pluginId;
    }

    private static String fileName(String id) {
        final StringBuilder builder = new StringBuilder(id.length());
        for (int i = 0; i < id.length(); i++) {
            final char c = id.charAt(i);
            final boolean safe = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9') || c == '.' || c == '_' || c == '-';
            builder.append(safe ? c : '_');
        }
        return builder.toString();
    }

    private static File dir() {
        try {
            final File dir = ApplicationLoader.getFilesDirFixed(DIR);
            if (dir != null) {
                return dir;
            }
        } catch (Throwable t) {
            FileLog.e(t);
        }
        try {
            final Context context = ApplicationLoader.applicationContext;
            if (context != null) {
                final File dir = new File(context.getCacheDir(), DIR);
                if (dir.exists() || dir.mkdirs()) {
                    return dir;
                }
            }
        } catch (Throwable t) {
            FileLog.e(t);
        }
        return null;
    }

    private static DispatchQueue queue() {
        DispatchQueue local = queue;
        if (local == null) {
            synchronized (PluginLog.class) {
                local = queue;
                if (local == null) {
                    try {
                        local = new DispatchQueue("pluginLogQueue");
                        queue = local;
                    } catch (Throwable t) {
                        FileLog.e("PluginLog: cannot start log queue", t);
                        return null;
                    }
                }
            }
        }
        return local;
    }

    private static void write(Entry entry) {
        if (!fileOutput) {
            return;
        }
        final File dir = dir();
        if (dir == null) {
            return;
        }
        final String base = fileName(entry.pluginId);
        File current = new File(dir, base + CURRENT_SUFFIX);
        if (current.length() > MAX_BYTES_PER_PLUGIN) {
            final File previous = new File(dir, base + PREVIOUS_SUFFIX);
            previous.delete();
            current.renameTo(previous);
            current = new File(dir, base + CURRENT_SUFFIX);
        }
        final String prefix = format(LINE_TIME, entry.time) + " " + entry.level + "/"
                + entry.pluginId + " [" + entry.thread + "] ";
        try (Writer writer = new OutputStreamWriter(new FileOutputStream(current, true), StandardCharsets.UTF_8)) {
            final String[] lines = entry.message.split("\n", -1);
            int last = lines.length;
            while (last > 0 && lines[last - 1].trim().isEmpty()) {
                last--;
            }
            for (int i = 0; i < last; i++) {
                writer.write(prefix);
                writer.write(lines[i]);
                writer.write('\n');
            }
        } catch (IOException e) {
            FileLog.e(e);
        }
    }

    private static void deleteAll(File dir) {
        final File[] files = dir.listFiles();
        if (files == null) {
            return;
        }
        for (File file : files) {
            if (file.isFile() && file.getName().endsWith(CURRENT_SUFFIX)) {
                file.delete();
            }
        }
    }

    private static String format(SimpleDateFormat format, long time) {
        synchronized (format) {
            return format.format(new Date(time));
        }
    }

    private static int utf8(String value) {
        return value == null ? 0 : value.getBytes(StandardCharsets.UTF_8).length;
    }
}
