import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Extracts only the production open-attempt methods and their state; never rewrites their logic. */
public final class ExtractChatAutoRead {
    private static final List<String> METHODS = List.of(
            "hihigramTryAutoReadOnOpen", "hihigramScheduleAutoReadOnOpen");
    private static final List<String> FIELDS = List.of(
            "hihigramOpenOwnerId", "hihigramAutoReadAttempted", "hihigramAutoReadDeadline",
            "hihigramReadOnOpen", "firstLoading", "paused");

    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            throw new IllegalArgumentException("Expected production ChatActivity snapshot and output source root");
        }
        byte[] bytes = Files.readAllBytes(Path.of(args[0]));
        String source = new String(bytes, StandardCharsets.UTF_8);
        List<String> methods = new ArrayList<>();
        StringBuilder generated = new StringBuilder();
        generated.append("package org.telegram.ui;\n\n");
        generated.append("import android.os.SystemClock;\n");
        generated.append("import org.telegram.messenger.AndroidUtilities;\n\n");
        generated.append("// Generated: production methods/fields below are exact source substrings.\n");
        generated.append("public final class ExtractedChatAutoRead extends ChatActivity {\n");
        for (String name : FIELDS) {
            Matcher field = unique(source, Pattern.compile(
                    "(?m)^    private (?:final )?(?:long|boolean|Runnable) " + name + "(?: = [^\\r\\n;]+)?;"), name);
            generated.append(field.group()).append('\n');
        }
        for (String name : METHODS) {
            Matcher method = unique(source, Pattern.compile("(?m)^    private void " + name + "\\(\\) \\{"), name);
            String unchanged = source.substring(method.start(), methodEnd(source, method.end() - 1));
            methods.add(unchanged);
            generated.append('\n').append(unchanged).append('\n');
            System.out.println("Unchanged ChatActivity." + name + " SHA-256: "
                    + hash(unchanged.getBytes(StandardCharsets.UTF_8)));
        }
        // Test-only accessors/fragment state. No deadline, retry or consumption algorithm lives here.
        generated.append("\n    private boolean testFragmentPaused;\n");
        generated.append("    @Override public boolean isPaused() { return testFragmentPaused; }\n");
        generated.append("    public void testSetFragmentPaused(boolean value) { testFragmentPaused = value; }\n");
        generated.append("    public void testSetChatPaused(boolean value) { paused = value; }\n");
        generated.append("    public void testSetLoading(boolean value) { firstLoading = value; }\n");
        generated.append("    public void testSetOwner(long value) { hihigramOpenOwnerId = value; }\n");
        generated.append("    public boolean testAttempted() { return hihigramAutoReadAttempted; }\n");
        generated.append("    public long testDeadline() { return hihigramAutoReadDeadline; }\n");
        generated.append("    public void testTry() { hihigramTryAutoReadOnOpen(); }\n");
        generated.append("    public void testSchedule() { hihigramScheduleAutoReadOnOpen(); }\n");
        generated.append("}\n");
        Path output = Path.of(args[1]).resolve("org/telegram/ui/ExtractedChatAutoRead.java");
        Files.createDirectories(output.getParent());
        String text = generated.toString();
        for (String unchanged : methods) {
            if (!text.contains(unchanged)) {
                throw new IllegalStateException("Extracted production method was changed");
            }
        }
        Files.writeString(output, text, StandardCharsets.UTF_8);
        System.out.println("Extracted 2 production methods and 6 fields unchanged; ChatActivity.java SHA-256: " + hash(bytes));
    }

    private static Matcher unique(String source, Pattern pattern, String name) {
        Matcher matcher = pattern.matcher(source);
        if (!matcher.find()) {
            throw new IllegalStateException("Production declaration missing or changed: " + name);
        }
        if (matcher.find()) {
            throw new IllegalStateException("Ambiguous production declaration: " + name);
        }
        matcher.reset();
        matcher.find();
        return matcher;
    }

    /** Count braces in code only; preserve strings, comments, indentation and line endings verbatim. */
    private static int methodEnd(String source, int brace) {
        int depth = 0;
        int state = 0; // code, string, character, line comment, block comment
        for (int i = brace; i < source.length(); i++) {
            char c = source.charAt(i);
            char next = i + 1 < source.length() ? source.charAt(i + 1) : '\0';
            if (state == 1 || state == 2) {
                if (c == '\\') {
                    i++;
                } else if (c == (state == 1 ? '"' : '\'')) {
                    state = 0;
                }
            } else if (state == 3) {
                if (c == '\r' || c == '\n') {
                    state = 0;
                }
            } else if (state == 4) {
                if (c == '*' && next == '/') {
                    state = 0;
                    i++;
                }
            } else if (c == '"') {
                state = 1;
            } else if (c == '\'') {
                state = 2;
            } else if (c == '/' && next == '/') {
                state = 3;
                i++;
            } else if (c == '/' && next == '*') {
                state = 4;
                i++;
            } else if (c == '{') {
                depth++;
            } else if (c == '}' && --depth == 0) {
                return i + 1;
            }
        }
        throw new IllegalStateException("Unterminated production method at " + brace);
    }

    private static String hash(byte[] bytes) throws Exception {
        StringBuilder result = new StringBuilder();
        for (byte value : MessageDigest.getInstance("SHA-256").digest(bytes)) {
            result.append(String.format("%02x", value & 0xff));
        }
        return result.toString();
    }
}
