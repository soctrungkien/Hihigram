package com.exteragram.messenger.plugins.dex;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Minimal DEX reader: lists class descriptors and finds classes implementing an interface
 * without loading (or initializing) a single class. Only the header, string table, type table
 * and class definitions are parsed.
 */
public final class DexFileInspector {

    private static final int HEADER_SIZE = 112;
    private static final int CLASS_DEF_SIZE = 32;

    private final byte[] data;

    private String[] strings;
    private String[] types;

    private DexFileInspector(byte[] data) {
        this.data = data;
    }

    public static DexFileInspector open(File file) throws IOException {
        if (file == null || !file.isFile()) {
            throw new IOException("DEX file not found: " + file);
        }
        if (file.length() > 64L * 1024 * 1024) {
            throw new IOException("DEX file is too large: " + file);
        }
        byte[] bytes = Files.readAllBytes(file.toPath());
        DexFileInspector inspector = new DexFileInspector(bytes);
        inspector.parseTables();
        return inspector;
    }

    private void parseTables() throws IOException {
        if (data.length < HEADER_SIZE || data[0] != 'd' || data[1] != 'e' || data[2] != 'x' || data[3] != '\n') {
            throw new IOException("Not a DEX file");
        }
        int stringIdsSize = readInt(56);
        int stringIdsOff = readInt(60);
        int typeIdsSize = readInt(64);
        int typeIdsOff = readInt(68);
        if (stringIdsSize < 0 || stringIdsOff < 0 || typeIdsSize < 0 || typeIdsOff < 0
                || stringIdsSize > 1_000_000 || typeIdsSize > 1_000_000) {
            throw new IOException("Corrupt DEX header");
        }
        strings = new String[stringIdsSize];
        for (int i = 0; i < stringIdsSize; i++) {
            int offset = readInt(stringIdsOff + i * 4);
            if (offset < 0 || offset >= data.length) {
                throw new IOException("Corrupt DEX string id");
            }
            int[] cursor = {offset};
            readUleb128(cursor);
            strings[i] = decodeMutf8(cursor[0]);
        }
        types = new String[typeIdsSize];
        for (int i = 0; i < typeIdsSize; i++) {
            int stringIndex = readInt(typeIdsOff + i * 4);
            if (stringIndex < 0 || stringIndex >= strings.length) {
                throw new IOException("Corrupt DEX type id");
            }
            types[i] = strings[stringIndex];
        }
    }

    /** All class descriptors ({@code Lcom/example/Foo;}) defined in the DEX. */
    public List<String> classDescriptors() {
        int classDefsSize = readInt(96);
        int classDefsOff = readInt(100);
        if (classDefsSize <= 0 || classDefsOff <= 0) {
            return Collections.emptyList();
        }
        List<String> result = new ArrayList<>(classDefsSize);
        for (int i = 0; i < classDefsSize; i++) {
            int classIndex = readInt(classDefsOff + i * CLASS_DEF_SIZE);
            if (classIndex >= 0 && classIndex < types.length) {
                result.add(types[classIndex]);
            }
        }
        return result;
    }

    /** Classes whose {@code interfaces} list contains {@code interfaceDescriptor}. */
    public List<String> implementationsOf(String interfaceDescriptor) {
        int classDefsSize = readInt(96);
        int classDefsOff = readInt(100);
        if (classDefsSize <= 0 || classDefsOff <= 0) {
            return Collections.emptyList();
        }
        Set<String> result = new LinkedHashSet<>();
        for (int i = 0; i < classDefsSize; i++) {
            int base = classDefsOff + i * CLASS_DEF_SIZE;
            int classIndex = readInt(base);
            int interfacesOff = readInt(base + 12);
            if (interfacesOff <= 0 || interfacesOff + 4 > data.length) {
                continue;
            }
            int count = readInt(interfacesOff);
            if (count < 0 || count > 4096 || interfacesOff + 4 + count * 2 > data.length) {
                continue;
            }
            for (int j = 0; j < count; j++) {
                int typeIndex = readShort(interfacesOff + 4 + j * 2);
                if (typeIndex >= 0 && typeIndex < types.length
                        && interfaceDescriptor.equals(types[typeIndex])) {
                    if (classIndex >= 0 && classIndex < types.length) {
                        result.add(types[classIndex]);
                    }
                    break;
                }
            }
        }
        return new ArrayList<>(result);
    }

    /**
     * Picks the entry class for a plugin: a class implementing {@code interfaceDescriptor},
     * preferring a name matching the plugin id or ending in {@code Plugin}.
     */
    public static String findEntryClass(File dex, String interfaceDescriptor, String pluginId) {
        try {
            DexFileInspector inspector = open(dex);
            List<String> candidates = new ArrayList<>(inspector.implementationsOf(interfaceDescriptor));
            if (candidates.isEmpty()) {
                return null;
            }
            final String expected = pluginId != null ? pluginId.toLowerCase(Locale.ROOT) : null;
            candidates.sort((a, b) -> {
                int scoreA = score(a, expected);
                int scoreB = score(b, expected);
                int byScore = Integer.compare(scoreB, scoreA);
                return byScore != 0 ? byScore : a.compareTo(b);
            });
            return descriptorToClassName(candidates.get(0));
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static int score(String descriptor, String expected) {
        String name = descriptorToClassName(descriptor);
        String simple = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        int score = 0;
        if (expected != null && simple.equals(expected)) {
            score += 4;
        }
        if (simple.endsWith("plugin")) {
            score += 2;
        }
        if (!name.contains("$")) {
            score += 1;
        }
        return score;
    }

    public static String descriptorToClassName(String descriptor) {
        if (descriptor == null || descriptor.length() < 3 || descriptor.charAt(0) != 'L'
                || descriptor.charAt(descriptor.length() - 1) != ';') {
            return descriptor;
        }
        return descriptor.substring(1, descriptor.length() - 1).replace('/', '.');
    }

    public static String classToDescriptor(String className) {
        return "L" + className.replace('.', '/') + ";";
    }

    private int readInt(int offset) {
        if (offset < 0 || offset + 4 > data.length) {
            return 0;
        }
        return (data[offset] & 0xff)
                | ((data[offset + 1] & 0xff) << 8)
                | ((data[offset + 2] & 0xff) << 16)
                | ((data[offset + 3] & 0xff) << 24);
    }

    private int readShort(int offset) {
        if (offset < 0 || offset + 2 > data.length) {
            return 0;
        }
        return (data[offset] & 0xff) | ((data[offset + 1] & 0xff) << 8);
    }

    private int readUleb128(int[] cursor) {
        int result = 0;
        int shift = 0;
        while (cursor[0] < data.length && shift < 35) {
            int value = data[cursor[0]++] & 0xff;
            result |= (value & 0x7f) << shift;
            if ((value & 0x80) == 0) {
                break;
            }
            shift += 7;
        }
        return result;
    }

    private String decodeMutf8(int offset) {
        StringBuilder builder = new StringBuilder();
        while (offset < data.length) {
            int a = data[offset++] & 0xff;
            if (a == 0) {
                break;
            }
            if (a < 0x80) {
                builder.append((char) a);
            } else if ((a & 0xe0) == 0xc0 && offset < data.length) {
                int b = data[offset++] & 0xff;
                builder.append((char) (((a & 0x1f) << 6) | (b & 0x3f)));
            } else if ((a & 0xf0) == 0xe0 && offset + 1 < data.length) {
                int b = data[offset++] & 0xff;
                int c = data[offset++] & 0xff;
                builder.append((char) (((a & 0x0f) << 12) | ((b & 0x3f) << 6) | (c & 0x3f)));
            } else {
                break;
            }
        }
        return builder.toString();
    }
}
