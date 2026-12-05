import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Copies declarations from production, never a second implementation of the emoji renderer. */
public final class ExtractMessageObjectEmoji {
    private static final Pattern FIELD = Pattern.compile(
            "(?m)^    private static final Pattern HIHIGRAM_EMOJI_TAG = [^\\r\\n]+;");
    private static final Pattern METHODS = Pattern.compile(
            "(?m)^    (?:public|private) static Spannable "
                    + "(?:replaceAnimatedEmoji|replaceHihigramEmojiTags)\\([^\\r\\n]*\\) \\{");
    private static final Pattern TAG_SPAN = Pattern.compile(
            "(?m)^    private static final class HihigramEmojiSpan extends AnimatedEmojiSpan \\{");

    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            throw new IllegalArgumentException("Expected MessageObject.java and output directory");
        }
        Path source = Paths.get(args[0]);
        byte[] bytes = Files.readAllBytes(source);
        String text = new String(bytes, StandardCharsets.UTF_8);
        Matcher field = FIELD.matcher(text);
        if (!field.find()) {
            throw new IllegalStateException("Production HIHIGRAM_EMOJI_TAG declaration not found");
        }
        String fieldDeclaration = field.group();
        if (field.find()) {
            throw new IllegalStateException("Ambiguous production tag pattern");
        }

        Matcher tagSpan = TAG_SPAN.matcher(text);
        if (!tagSpan.find()) {
            throw new IllegalStateException("Production HihigramEmojiSpan marker subclass not found");
        }
        String tagSpanDeclaration = text.substring(tagSpan.start(), endOfMethod(text, tagSpan.end() - 1));
        if (tagSpan.find()) {
            throw new IllegalStateException("Ambiguous production tag span subclass");
        }
        List<String> methods = new ArrayList<>();
        int tagMethods = 0;
        Matcher matcher = METHODS.matcher(text);
        while (matcher.find()) {
            int openBrace = matcher.end() - 1;
            int end = endOfMethod(text, openBrace);
            String declaration = text.substring(matcher.start(), end);
            methods.add(declaration);
            if (declaration.startsWith("    private static Spannable replaceHihigramEmojiTags(")) {
                tagMethods++;
            }
        }
        // Fail closed if extraction no longer describes the current production API.
        if (methods.size() != 4 || tagMethods != 1) {
            throw new IllegalStateException("Expected three static replaceAnimatedEmoji overloads and "
                    + "one tag helper; found " + methods.size() + " methods / " + tagMethods + " helpers");
        }
        StringBuilder generated = new StringBuilder();
        generated.append("// Generated verbatim from ").append(source).append('\n');
        generated.append("import java.util.ArrayList;\n");
        generated.append("import java.util.regex.Matcher;\n");
        generated.append("import java.util.regex.Pattern;\n");
        generated.append("public final class MessageObject {\n");
        generated.append(fieldDeclaration).append('\n');
        generated.append(tagSpanDeclaration).append('\n');
        for (String method : methods) {
            generated.append(method).append('\n');
        }
        generated.append("}\n");
        Path output = Paths.get(args[1]).resolve("MessageObject.java");
        Files.write(output, generated.toString().getBytes(StandardCharsets.UTF_8));
        StringBuilder hash = new StringBuilder();
        for (byte value : MessageDigest.getInstance("SHA-256").digest(bytes)) {
            hash.append(String.format("%02x", value & 0xff));
        }
        System.out.println("Extracted production tag pattern, tag span subclass and 4 methods, without rewriting their bodies.");
        System.out.println("MessageObject.java SHA-256: " + hash);
    }

    /** Match Java braces without treating strings, characters or comments as code. */
    private static int endOfMethod(String source, int openBrace) {
        int depth = 0;
        int state = 0; // 0 = code, 1 = string, 2 = character, 3 = line comment, 4 = block comment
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
        throw new IllegalStateException("Unterminated production method at " + openBrace);
    }
}
