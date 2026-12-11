package org.telegram.ui.Components;

/**
 * Maps plain ASCII letters and digits to stylized Unicode look-alike characters.
 * These are real characters, so the styled text is sent as-is and renders even in
 * clients without styles support.
 */
public final class FancyText {

    public static final int STYLE_ITALIC = 0;
    public static final int STYLE_BOLD_ITALIC = 1;
    public static final int STYLE_SANS_BOLD = 2;
    public static final int STYLE_MONOSPACE = 3;
    public static final int STYLE_CIRCLED = 4;
    public static final int STYLE_SQUARED = 5;

    private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
    private static final String[] ITALIC = {
            "\uD835\uDC34", "\uD835\uDC35", "\uD835\uDC36", "\uD835\uDC37", "\uD835\uDC38", "\uD835\uDC39", "\uD835\uDC3A", "\uD835\uDC3B",
            "\uD835\uDC3C", "\uD835\uDC3D", "\uD835\uDC3E", "\uD835\uDC3F", "\uD835\uDC40", "\uD835\uDC41", "\uD835\uDC42", "\uD835\uDC43",
            "\uD835\uDC44", "\uD835\uDC45", "\uD835\uDC46", "\uD835\uDC47", "\uD835\uDC48", "\uD835\uDC49", "\uD835\uDC4A", "\uD835\uDC4B",
            "\uD835\uDC4C", "\uD835\uDC4D", "\uD835\uDC4E", "\uD835\uDC4F", "\uD835\uDC50", "\uD835\uDC51", "\uD835\uDC52", "\uD835\uDC53",
            "\uD835\uDC54", "\u210E", "\uD835\uDC56", "\uD835\uDC57", "\uD835\uDC58", "\uD835\uDC59", "\uD835\uDC5A", "\uD835\uDC5B",
            "\uD835\uDC5C", "\uD835\uDC5D", "\uD835\uDC5E", "\uD835\uDC5F", "\uD835\uDC60", "\uD835\uDC61", "\uD835\uDC62", "\uD835\uDC63",
            "\uD835\uDC64", "\uD835\uDC65", "\uD835\uDC66", "\uD835\uDC67", "\u0030", "\u0031", "\u0032", "\u0033",
            "\u0034", "\u0035", "\u0036", "\u0037", "\u0038", "\u0039",
    };
    private static final String[] BOLD_ITALIC = {
            "\uD835\uDC68", "\uD835\uDC69", "\uD835\uDC6A", "\uD835\uDC6B", "\uD835\uDC6C", "\uD835\uDC6D", "\uD835\uDC6E", "\uD835\uDC6F",
            "\uD835\uDC70", "\uD835\uDC71", "\uD835\uDC72", "\uD835\uDC73", "\uD835\uDC74", "\uD835\uDC75", "\uD835\uDC76", "\uD835\uDC77",
            "\uD835\uDC78", "\uD835\uDC79", "\uD835\uDC7A", "\uD835\uDC7B", "\uD835\uDC7C", "\uD835\uDC7D", "\uD835\uDC7E", "\uD835\uDC7F",
            "\uD835\uDC80", "\uD835\uDC81", "\uD835\uDC82", "\uD835\uDC83", "\uD835\uDC84", "\uD835\uDC85", "\uD835\uDC86", "\uD835\uDC87",
            "\uD835\uDC88", "\uD835\uDC89", "\uD835\uDC8A", "\uD835\uDC8B", "\uD835\uDC8C", "\uD835\uDC8D", "\uD835\uDC8E", "\uD835\uDC8F",
            "\uD835\uDC90", "\uD835\uDC91", "\uD835\uDC92", "\uD835\uDC93", "\uD835\uDC94", "\uD835\uDC95", "\uD835\uDC96", "\uD835\uDC97",
            "\uD835\uDC98", "\uD835\uDC99", "\uD835\uDC9A", "\uD835\uDC9B", "\u0030", "\u0031", "\u0032", "\u0033",
            "\u0034", "\u0035", "\u0036", "\u0037", "\u0038", "\u0039",
    };
    private static final String[] SANS_BOLD = {
            "\uD835\uDDD4", "\uD835\uDDD5", "\uD835\uDDD6", "\uD835\uDDD7", "\uD835\uDDD8", "\uD835\uDDD9", "\uD835\uDDDA", "\uD835\uDDDB",
            "\uD835\uDDDC", "\uD835\uDDDD", "\uD835\uDDDE", "\uD835\uDDDF", "\uD835\uDDE0", "\uD835\uDDE1", "\uD835\uDDE2", "\uD835\uDDE3",
            "\uD835\uDDE4", "\uD835\uDDE5", "\uD835\uDDE6", "\uD835\uDDE7", "\uD835\uDDE8", "\uD835\uDDE9", "\uD835\uDDEA", "\uD835\uDDEB",
            "\uD835\uDDEC", "\uD835\uDDED", "\uD835\uDDEE", "\uD835\uDDEF", "\uD835\uDDF0", "\uD835\uDDF1", "\uD835\uDDF2", "\uD835\uDDF3",
            "\uD835\uDDF4", "\uD835\uDDF5", "\uD835\uDDF6", "\uD835\uDDF7", "\uD835\uDDF8", "\uD835\uDDF9", "\uD835\uDDFA", "\uD835\uDDFB",
            "\uD835\uDDFC", "\uD835\uDDFD", "\uD835\uDDFE", "\uD835\uDDFF", "\uD835\uDE00", "\uD835\uDE01", "\uD835\uDE02", "\uD835\uDE03",
            "\uD835\uDE04", "\uD835\uDE05", "\uD835\uDE06", "\uD835\uDE07", "\uD835\uDFEC", "\uD835\uDFED", "\uD835\uDFEE", "\uD835\uDFEF",
            "\uD835\uDFF0", "\uD835\uDFF1", "\uD835\uDFF2", "\uD835\uDFF3", "\uD835\uDFF4", "\uD835\uDFF5",
    };
    private static final String[] MONOSPACE = {
            "\uD835\uDE70", "\uD835\uDE71", "\uD835\uDE72", "\uD835\uDE73", "\uD835\uDE74", "\uD835\uDE75", "\uD835\uDE76", "\uD835\uDE77",
            "\uD835\uDE78", "\uD835\uDE79", "\uD835\uDE7A", "\uD835\uDE7B", "\uD835\uDE7C", "\uD835\uDE7D", "\uD835\uDE7E", "\uD835\uDE7F",
            "\uD835\uDE80", "\uD835\uDE81", "\uD835\uDE82", "\uD835\uDE83", "\uD835\uDE84", "\uD835\uDE85", "\uD835\uDE86", "\uD835\uDE87",
            "\uD835\uDE88", "\uD835\uDE89", "\uD835\uDE8A", "\uD835\uDE8B", "\uD835\uDE8C", "\uD835\uDE8D", "\uD835\uDE8E", "\uD835\uDE8F",
            "\uD835\uDE90", "\uD835\uDE91", "\uD835\uDE92", "\uD835\uDE93", "\uD835\uDE94", "\uD835\uDE95", "\uD835\uDE96", "\uD835\uDE97",
            "\uD835\uDE98", "\uD835\uDE99", "\uD835\uDE9A", "\uD835\uDE9B", "\uD835\uDE9C", "\uD835\uDE9D", "\uD835\uDE9E", "\uD835\uDE9F",
            "\uD835\uDEA0", "\uD835\uDEA1", "\uD835\uDEA2", "\uD835\uDEA3", "\uD835\uDFF6", "\uD835\uDFF7", "\uD835\uDFF8", "\uD835\uDFF9",
            "\uD835\uDFFA", "\uD835\uDFFB", "\uD835\uDFFC", "\uD835\uDFFD", "\uD835\uDFFE", "\uD835\uDFFF",
    };
    private static final String[] CIRCLED = {
            "\u24B6", "\u24B7", "\u24B8", "\u24B9", "\u24BA", "\u24BB", "\u24BC", "\u24BD",
            "\u24BE", "\u24BF", "\u24C0", "\u24C1", "\u24C2", "\u24C3", "\u24C4", "\u24C5",
            "\u24C6", "\u24C7", "\u24C8", "\u24C9", "\u24CA", "\u24CB", "\u24CC", "\u24CD",
            "\u24CE", "\u24CF", "\u24D0", "\u24D1", "\u24D2", "\u24D3", "\u24D4", "\u24D5",
            "\u24D6", "\u24D7", "\u24D8", "\u24D9", "\u24DA", "\u24DB", "\u24DC", "\u24DD",
            "\u24DE", "\u24DF", "\u24E0", "\u24E1", "\u24E2", "\u24E3", "\u24E4", "\u24E5",
            "\u24E6", "\u24E7", "\u24E8", "\u24E9", "\u24EA", "\u2460", "\u2461", "\u2462",
            "\u2463", "\u2464", "\u2465", "\u2466", "\u2467", "\u2468",
    };
    private static final String[] SQUARED = {
            "\uD83C\uDD30", "\uD83C\uDD31", "\uD83C\uDD32", "\uD83C\uDD33", "\uD83C\uDD34", "\uD83C\uDD35", "\uD83C\uDD36", "\uD83C\uDD37",
            "\uD83C\uDD38", "\uD83C\uDD39", "\uD83C\uDD3A", "\uD83C\uDD3B", "\uD83C\uDD3C", "\uD83C\uDD3D", "\uD83C\uDD3E", "\uD83C\uDD3F",
            "\uD83C\uDD40", "\uD83C\uDD41", "\uD83C\uDD42", "\uD83C\uDD43", "\uD83C\uDD44", "\uD83C\uDD45", "\uD83C\uDD46", "\uD83C\uDD47",
            "\uD83C\uDD48", "\uD83C\uDD49", "\uD83C\uDD30", "\uD83C\uDD31", "\uD83C\uDD32", "\uD83C\uDD33", "\uD83C\uDD34", "\uD83C\uDD35",
            "\uD83C\uDD36", "\uD83C\uDD37", "\uD83C\uDD38", "\uD83C\uDD39", "\uD83C\uDD3A", "\uD83C\uDD3B", "\uD83C\uDD3C", "\uD83C\uDD3D",
            "\uD83C\uDD3E", "\uD83C\uDD3F", "\uD83C\uDD40", "\uD83C\uDD41", "\uD83C\uDD42", "\uD83C\uDD43", "\uD83C\uDD44", "\uD83C\uDD45",
            "\uD83C\uDD46", "\uD83C\uDD47", "\uD83C\uDD48", "\uD83C\uDD49", "\u0030", "\u0031", "\u0032", "\u0033",
            "\u0034", "\u0035", "\u0036", "\u0037", "\u0038", "\u0039",
    };

    private static final String[][] MAPS = {ITALIC, BOLD_ITALIC, SANS_BOLD, MONOSPACE, CIRCLED, SQUARED};

    private FancyText() {
    }

    public static String map(int style, CharSequence source) {
        if (source == null || source.length() == 0) {
            return "";
        }
        final String[] table = MAPS[style];
        final StringBuilder builder = new StringBuilder(source.length());
        for (int i = 0; i < source.length(); i++) {
            final char c = source.charAt(i);
            final int index = ALPHABET.indexOf(c);
            if (index >= 0) {
                builder.append(table[index]);
            } else {
                builder.append(c);
            }
        }
        return builder.toString();
    }
}
