import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Extracts working-tree production declarations verbatim, without maintaining test implementations. */
public final class ExtractSettingsSelections {
    private static final String PREAMBLE = "package settingsregression;\n"
            + "import static settingsregression.SettingsSelectionStubs.getString;\n";

    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            throw new IllegalArgumentException("Expected production Java root and temporary output directory");
        }
        Path root = Path.of(args[0]);
        Path output = Path.of(args[1]);
        Files.createDirectories(output);

        String selector = read(root.resolve("tw/nekomimi/nekogram/config/cell/ConfigCellSelectBox.java"));
        write(output, "ConfigCellSelectBox", PREAMBLE + block(selector,
                "public class ConfigCellSelectBox extends AbstractConfigCell implements WithBindConfig, WithKey {") + "\n");

        String config = read(root.resolve("tw/nekomimi/nekogram/config/ConfigItem.java"));
        write(output, "ConfigItem", PREAMBLE
                + "import java.io.ByteArrayOutputStream;\nimport java.io.ObjectOutputStream;\n"
                + "import java.util.HashMap;\nimport java.util.HashSet;\n"
                + "import java.util.Objects;\nimport java.util.Set;\n"
                + block(config, "public class ConfigItem {") + "\n");

        String activity = read(root.resolve("tw/nekomimi/nekogram/settings/BaseNekoXSettingsActivity.java"));
        write(output, "BaseNekoXSettingsActivity", PREAMBLE + "import java.util.HashMap;\n"
                + "public class BaseNekoXSettingsActivity extends SettingsActivityStub {\n"
                + declaration(activity, "    protected HashMap<String, Integer> rowMap = new HashMap<>(20);") + "\n"
                + declaration(activity, "    protected HashMap<Integer, ConfigItem> rowConfigMapReverse = new HashMap<>(20);") + "\n"
                + block(activity, "    public void importToRow(String key, String value, Runnable unknown) {") + "\n"
                + block(activity, "    public interface RunnableInt {") + "\n}\n");
        System.out.println("Extracted unchanged selector/ConfigItem class bodies and importToRow/RunnableInt declarations.");
    }

    private static String read(Path path) throws Exception {
        byte[] bytes = Files.readAllBytes(path);
        StringBuilder hash = new StringBuilder();
        for (byte value : MessageDigest.getInstance("SHA-256").digest(bytes)) {
            hash.append(String.format("%02x", value & 0xff));
        }
        System.out.println(path.getFileName() + " SHA-256: " + hash);
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static void write(Path output, String name, String text) throws Exception {
        Files.writeString(output.resolve(name + ".java"), "// Generated from working-tree production; do not edit.\n"
                + text, StandardCharsets.UTF_8);
    }

    private static Matcher unique(String source, String signature) {
        Matcher matcher = Pattern.compile("(?m)^" + Pattern.quote(signature)).matcher(source);
        if (!matcher.find()) {
            throw new IllegalStateException("Production declaration not found: " + signature);
        }
        int start = matcher.start();
        if (matcher.find()) {
            throw new IllegalStateException("Ambiguous production declaration: " + signature);
        }
        matcher.reset();
        if (!matcher.find(start)) {
            throw new IllegalStateException("Could not restore production declaration match");
        }
        return matcher;
    }

    private static String declaration(String source, String signature) {
        return unique(source, signature).group();
    }

    private static String block(String source, String signature) {
        Matcher matcher = unique(source, signature);
        return source.substring(matcher.start(), endOfBlock(source, matcher.end() - 1));
    }

    /** Match braces while excluding Java strings, character literals, and comments. */
    private static int endOfBlock(String source, int openBrace) {
        int depth = 0;
        int state = 0; // code, string, character, line comment, block comment
        for (int i = openBrace; i < source.length(); i++) {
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
        throw new IllegalStateException("Unterminated production block at " + openBrace);
    }
}
