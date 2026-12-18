package com.exteragram.messenger.plugins.utils;

import org.telegram.messenger.FileLog;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Unpacks exteraGram plugin archives (.elyx / .eaf) into a folder with the plugin sources.
 *
 * <p>Unlike a plain single-file .plugin, an archive carries the whole plugin: the main Python
 * module plus assets, strings, bundled libraries and requirements. The whole tree is kept so the
 * plugin can be loaded through elyxcore instead of losing everything but the main module.</p>
 */
public final class PluginArchiveHelper {

    /** Hard limits so a hostile archive cannot exhaust storage. */
    public static final int MAX_ENTRIES = 20000;
    public static final long MAX_TOTAL_UNCOMPRESSED = 256L * 1024 * 1024;
    public static final long MAX_SINGLE_FILE = 64L * 1024 * 1024;
    public static final long MAX_COMPRESSION_RATIO = 500L;

    private static final String[] MAIN_FILE_NAMES = {"main.py", "plugin.py", "__init__.py"};

    private PluginArchiveHelper() {
    }

    /** Result of unpacking an archive. */
    public static final class Unpacked {
        /** Directory the archive was extracted into. */
        public final File extractDir;
        /** Plugin root: {@link #extractDir} or its single top-level wrapper directory. */
        public final File dir;
        /** Main Python module of the plugin. */
        public final File mainFile;
        /** Deterministic SHA-256 of the plugin tree (see {@link #treeSha256(File)}). */
        public final String sha256;

        Unpacked(File extractDir, File dir, File mainFile, String sha256) {
            this.extractDir = extractDir;
            this.dir = dir;
            this.mainFile = mainFile;
            this.sha256 = sha256;
        }

        public boolean isValid() {
            return dir != null && dir.isDirectory() && (mainFile != null && mainFile.isFile() || containsDex(dir));
        }
    }

    /** True when the tree contains at least one .dex payload. */
    public static boolean containsDex(File dir) {
        File[] children = dir != null ? dir.listFiles() : null;
        if (children == null) {
            return false;
        }
        for (File child : children) {
            if (child.isFile() && child.getName().toLowerCase(Locale.ROOT).endsWith(".dex")) {
                return true;
            }
            if (child.isDirectory() && containsDex(child)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isArchive(String name) {
        if (name == null) {
            return false;
        }
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.endsWith(".elyx") || lower.endsWith(".eaf");
    }

    /**
     * Unpacks {@code input} into {@code targetDir}, resolving a single top-level wrapper folder,
     * and returns the plugin root together with the main Python module.
     */
    public static Unpacked unpack(InputStream input, File targetDir) {
        if (input == null || targetDir == null) {
            return null;
        }
        if (!extractSafely(input, targetDir)) {
            return null;
        }
        File root = resolvePluginRoot(targetDir);
        if (!root.equals(targetDir)) {
            // Flatten a single wrapper directory so the plugin root is always the install dir.
            File[] children = root.listFiles();
            if (children != null) {
                for (File child : children) {
                    File destination = new File(targetDir, child.getName());
                    if (!child.renameTo(destination)) {
                        if (copyTree(child, destination)) {
                            deleteRecursive(child);
                        }
                    }
                }
            }
            if (isEmptyDir(root)) {
                deleteRecursive(root);
            }
            pruneEmptyDirs(targetDir);
            root = targetDir;
        }
        File main = findMain(root);
        return new Unpacked(targetDir, root, main, treeSha256(root));
    }

    public static Unpacked unpackArchive(File archive, File targetDir) {
        if (archive == null || !archive.isFile()) {
            return null;
        }
        try (InputStream input = new FileInputStream(archive)) {
            return unpack(input, targetDir);
        } catch (Throwable t) {
            FileLog.e("PluginArchiveHelper: cannot read archive " + archive, t);
            return null;
        }
    }

    /**
     * Extracts every entry of the archive into {@code targetDir}. Path traversal, huge entries and
     * zip bombs are rejected. Returns true when the archive was extracted.
     */
    public static boolean extractSafely(InputStream input, File targetDir) {
        if (input == null || targetDir == null) {
            return false;
        }
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            return false;
        }
        String root;
        try {
            root = targetDir.getCanonicalPath() + File.separator;
        } catch (IOException e) {
            return false;
        }
        int entries = 0;
        long total = 0L;
        try (ZipInputStream zip = new ZipInputStream(input)) {
            ZipEntry entry;
            byte[] buffer = new byte[8192];
            while ((entry = zip.getNextEntry()) != null) {
                entries++;
                if (entries > MAX_ENTRIES) {
                    throw new IOException("Archive has too many entries");
                }
                String name = entry.getName();
                if (name == null || name.isEmpty()) {
                    continue;
                }
                File out = new File(targetDir, name);
                String canonical = out.getCanonicalPath();
                if (!canonical.equals(targetDir.getCanonicalPath()) && !canonical.startsWith(root)) {
                    throw new IOException("Unsafe archive entry path: " + name);
                }
                if (entry.isDirectory()) {
                    if (!out.exists() && !out.mkdirs()) {
                        throw new IOException("Failed to create directory: " + out);
                    }
                    continue;
                }
                File parent = out.getParentFile();
                if (parent != null && !parent.exists() && !parent.mkdirs()) {
                    throw new IOException("Failed to create directory: " + parent);
                }
                long declared = entry.getSize();
                if (declared > MAX_SINGLE_FILE) {
                    throw new IOException("Archive entry is too large: " + name);
                }
                long written = 0L;
                try (OutputStream output = new FileOutputStream(out)) {
                    int read;
                    while ((read = zip.read(buffer)) != -1) {
                        written += read;
                        total += read;
                        if (written > MAX_SINGLE_FILE || total > MAX_TOTAL_UNCOMPRESSED) {
                            throw new IOException("Archive expands beyond the allowed size");
                        }
                        output.write(buffer, 0, read);
                    }
                    output.flush();
                }
                long compressed = entry.getCompressedSize();
                if (compressed > 0 && written / compressed > MAX_COMPRESSION_RATIO) {
                    throw new IOException("Suspicious compression ratio in archive entry: " + name);
                }
            }
            return true;
        } catch (Throwable t) {
            FileLog.e("PluginArchiveHelper: failed to unpack archive", t);
            deleteRecursive(targetDir);
            return false;
        }
    }

    /** Removes empty directories left behind by wrapper flattening. */
    private static void pruneEmptyDirs(File dir) {
        File[] children = dir.listFiles();
        if (children == null) {
            return;
        }
        for (File child : children) {
            if (child.isDirectory()) {
                pruneEmptyDirs(child);
                if (isEmptyDir(child)) {
                    deleteRecursive(child);
                }
            }
        }
    }

    /** True when the directory has no children. */
    private static boolean isEmptyDir(File dir) {
        if (dir == null || !dir.isDirectory()) {
            return false;
        }
        File[] children = dir.listFiles();
        return children == null || children.length == 0;
    }

    /** Descends through a single top-level wrapper directory, as many archives ship one. */
    public static File resolvePluginRoot(File dir) {
        File current = dir;
        for (int i = 0; i < 8; i++) {
            File[] children = current.listFiles();
            if (children == null || children.length != 1 || !children[0].isDirectory()) {
                break;
            }
            current = children[0];
        }
        return current;
    }

    /**
     * Finds the main Python file: a well-known name at the root first, then the largest .py file
     * (recursively), preferring modules that declare {@code __id__}.
     */
    public static File findMain(File dir) {
        if (dir == null || !dir.isDirectory()) {
            return null;
        }
        for (String name : MAIN_FILE_NAMES) {
            File candidate = new File(dir, name);
            if (candidate.isFile()) {
                return candidate;
            }
        }
        // Directory plugins and extracted archives often wrap the sources in a single
        // top-level folder (plugin/, src/, <name>/). Descend through it before giving up.
        File root = resolvePluginRoot(dir);
        if (!root.equals(dir)) {
            for (String name : MAIN_FILE_NAMES) {
                File candidate = new File(root, name);
                if (candidate.isFile()) {
                    return candidate;
                }
            }
        }
        // Structured .elyx/.eaf archives point at their entry module from refmap.
        File refMain = readRefmapMain(dir);
        if (refMain == null && !root.equals(dir)) {
            refMain = readRefmapMain(root);
        }
        if (refMain != null) {
            return refMain;
        }
        List<File> pythonFiles = new ArrayList<>();
        collectPythonFiles(dir, pythonFiles, 0);
        if (pythonFiles.isEmpty()) {
            return null;
        }
        Collections.sort(pythonFiles, (a, b) -> {
            int byId = Boolean.compare(declaresId(b), declaresId(a));
            if (byId != 0) {
                return byId;
            }
            int bySize = Long.compare(b.length(), a.length());
            return bySize != 0 ? bySize : a.getAbsolutePath().compareTo(b.getAbsolutePath());
        });
        return pythonFiles.get(0);
    }

    /** Reads the {@code main:} pointer of a refmap file (YAML or JSON), or null. */
    private static File readRefmapMain(File dir) {
        if (dir == null) {
            return null;
        }
        File[] children = dir.listFiles();
        if (children == null) {
            return null;
        }
        for (File child : children) {
            String name = child.getName().toLowerCase(Locale.ROOT);
            if (!child.isFile() || !(name.equals("refmap.yaml") || name.equals("refmap.yml") || name.equals("refmap.json"))) {
                continue;
            }
            try {
                String text = new String(java.nio.file.Files.readAllBytes(child.toPath()),
                        java.nio.charset.StandardCharsets.UTF_8);
                java.util.regex.Matcher matcher = java.util.regex.Pattern
                        .compile("(?m)^\\s*\"?main\"?\\s*:\\s*[\"']?([^\"'\\r\\n#]+)")
                        .matcher(text);
                if (matcher.find()) {
                    File main = new File(dir, matcher.group(1).trim());
                    if (main.isFile()) {
                        return main;
                    }
                }
            } catch (Throwable t) {
                FileLog.e("PluginArchiveHelper: cannot read " + child, t);
            }
        }
        return null;
    }

    private static void collectPythonFiles(File dir, List<File> out, int depth) {
        if (dir == null || depth > 8) {
            return;
        }
        File[] files = dir.listFiles();
        if (files == null) {
            return;
        }
        for (File file : files) {
            if (file.isDirectory()) {
                if (!file.getName().startsWith("__")) {
                    collectPythonFiles(file, out, depth + 1);
                }
            } else if (file.getName().toLowerCase(Locale.ROOT).endsWith(".py")) {
                out.add(file);
            }
        }
    }

    private static boolean declaresId(File file) {
        if (file == null || file.length() > 512 * 1024) {
            return false;
        }
        try (InputStream input = new FileInputStream(file)) {
            byte[] data = new byte[(int) file.length()];
            int offset = 0;
            int read;
            while (offset < data.length && (read = input.read(data, offset, data.length - offset)) != -1) {
                offset += read;
            }
            String text = new String(data, 0, offset, java.nio.charset.StandardCharsets.UTF_8);
            return text.contains("__id__");
        } catch (Throwable t) {
            return false;
        }
    }

    /** Deterministic SHA-256 over the sorted relative paths and contents of a tree. */
    public static String treeSha256(File dir) {
        if (dir == null || !dir.exists()) {
            return null;
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            updateDigest(digest, dir, dir);
            StringBuilder result = new StringBuilder(64);
            for (byte value : digest.digest()) {
                result.append(Character.forDigit((value & 0xff) >>> 4, 16));
                result.append(Character.forDigit(value & 0xf, 16));
            }
            return result.toString();
        } catch (Throwable t) {
            FileLog.e("PluginArchiveHelper: cannot hash plugin tree", t);
            return null;
        }
    }

    private static void updateDigest(MessageDigest digest, File base, File current) throws IOException {
        File[] children = current.listFiles();
        if (children == null) {
            return;
        }
        java.util.Arrays.sort(children, (a, b) -> a.getName().compareTo(b.getName()));
        for (File child : children) {
            String relative = base.toURI().relativize(child.toURI()).getPath();
            // Runtime state, not plugin code: settings are rewritten by the app at any time.
            if (current == base && child.getName().equals("settings.json")) {
                continue;
            }
            if (child.isDirectory()) {
                if (child.getName().equals("__pycache__")) {
                    continue;
                }
                digest.update(("D:" + relative + "\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
                updateDigest(digest, base, child);
            } else {
                digest.update(("F:" + relative + "\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
                try (InputStream input = new FileInputStream(child)) {
                    byte[] buffer = new byte[8192];
                    int read;
                    while ((read = input.read(buffer)) != -1) {
                        digest.update(buffer, 0, read);
                    }
                }
            }
        }
    }

    /** SHA-256 of a single file, or null when it cannot be read. */
    public static String fileSha256(File file) {
        if (file == null || !file.isFile()) {
            return null;
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream input = new FileInputStream(file)) {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = input.read(buffer)) != -1) {
                    digest.update(buffer, 0, read);
                }
            }
            StringBuilder result = new StringBuilder(64);
            for (byte value : digest.digest()) {
                result.append(Character.forDigit((value & 0xff) >>> 4, 16));
                result.append(Character.forDigit(value & 0xf, 16));
            }
            return result.toString();
        } catch (Throwable t) {
            FileLog.e("PluginArchiveHelper: cannot hash " + file, t);
            return null;
        }
    }

    /** Packs a directory tree into a ZIP archive with deterministic entry order. */
    public static boolean zipTree(File sourceDir, File outputFile) {
        if (sourceDir == null || outputFile == null || !sourceDir.isDirectory()) {
            return false;
        }
        File parent = outputFile.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            return false;
        }
        try (java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(new FileOutputStream(outputFile))) {
            writeZipEntries(zip, sourceDir, sourceDir);
            return true;
        } catch (Throwable t) {
            FileLog.e("PluginArchiveHelper: cannot pack plugin", t);
            //noinspection ResultOfMethodCallIgnored
            outputFile.delete();
            return false;
        }
    }

    private static void writeZipEntries(java.util.zip.ZipOutputStream zip, File base, File current) throws IOException {
        File[] children = current.listFiles();
        if (children == null) {
            return;
        }
        java.util.Arrays.sort(children, (a, b) -> a.getName().compareTo(b.getName()));
        byte[] buffer = new byte[8192];
        for (File child : children) {
            String relative = base.toURI().relativize(child.toURI()).getPath();
            if (child.isDirectory()) {
                zip.putNextEntry(new ZipEntry(relative.endsWith("/") ? relative : relative + "/"));
                zip.closeEntry();
                writeZipEntries(zip, base, child);
            } else {
                zip.putNextEntry(new ZipEntry(relative));
                try (InputStream input = new FileInputStream(child)) {
                    int read;
                    while ((read = input.read(buffer)) != -1) {
                        zip.write(buffer, 0, read);
                    }
                }
                zip.closeEntry();
            }
        }
    }

    /** Recursively deletes a file or directory. */
    public static void deleteRecursive(File file) {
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

    /** Copies a directory tree into {@code target}. */
    public static boolean copyTree(File source, File target) {
        if (source == null || target == null || !source.exists()) {
            return false;
        }
        if (source.isFile()) {
            File parent = target.getParentFile();
            if (parent != null && !parent.exists() && !parent.mkdirs()) {
                return false;
            }
            try (InputStream input = new FileInputStream(source);
                 OutputStream output = new FileOutputStream(target)) {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = input.read(buffer)) != -1) {
                    output.write(buffer, 0, read);
                }
                output.flush();
                return true;
            } catch (IOException e) {
                FileLog.e("PluginArchiveHelper: copy failed", e);
                return false;
            }
        }
        if (!target.exists() && !target.mkdirs()) {
            return false;
        }
        File[] children = source.listFiles();
        if (children == null) {
            return true;
        }
        for (File child : children) {
            if (!copyTree(child, new File(target, child.getName()))) {
                return false;
            }
        }
        return true;
    }

    /** True when the file starts with a ZIP signature (whatever its extension). */
    public static boolean isZip(File file) {
        if (file == null || !file.isFile()) {
            return false;
        }
        try (InputStream input = new FileInputStream(file)) {
            byte[] magic = new byte[4];
            int read = input.read(magic);
            return read == 4 && magic[0] == 'P' && magic[1] == 'K'
                    && (magic[2] == 3 || magic[2] == 5) && (magic[3] == 4 || magic[3] == 6);
        } catch (Throwable t) {
            return false;
        }
    }
}
