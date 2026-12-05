import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.List;

/**
 * Small compile-only substitutes for the Android/Telegram types used by the extracted methods.
 * No stub parses tags or implements emoji replacement. Spans use Java/Android UTF-16 indices.
 */
interface Spanned extends CharSequence {
    int SPAN_EXCLUSIVE_EXCLUSIVE = 0x21;

    <T> T[] getSpans(int start, int end, Class<T> type);
    int getSpanStart(Object span);
    int getSpanEnd(Object span);
    int getSpanFlags(Object span);
}

interface Spannable extends Spanned {
    void setSpan(Object span, int start, int end, int flags);
    void removeSpan(Object span);
}

final class SpannableString implements Spannable {
    private static final class Range {
        final Object span;
        final int start;
        final int end;
        final int flags;

        Range(Object span, int start, int end, int flags) {
            this.span = span;
            this.start = start;
            this.end = end;
            this.flags = flags;
        }
    }

    private final String text;
    private final List<Range> spans = new ArrayList<>();

    SpannableString(CharSequence source) {
        text = source.toString();
        if (source instanceof Spanned) {
            Spanned original = (Spanned) source;
            for (Object span : original.getSpans(0, original.length(), Object.class)) {
                setSpan(span, original.getSpanStart(span), original.getSpanEnd(span),
                        original.getSpanFlags(span));
            }
        }
    }

    @Override
    public int length() {
        return text.length();
    }

    @Override
    public char charAt(int index) {
        return text.charAt(index);
    }

    @Override
    public CharSequence subSequence(int start, int end) {
        return text.substring(start, end);
    }

    @Override
    public String toString() {
        return text;
    }

    @Override
    public void setSpan(Object span, int start, int end, int flags) {
        checkRange(start, end);
        if (start == end && flags == SPAN_EXCLUSIVE_EXCLUSIVE) {
            return; // Android does not attach an empty exclusive-exclusive span.
        }
        removeSpan(span);
        spans.add(new Range(span, start, end, flags));
    }

    @Override
    public void removeSpan(Object span) {
        spans.removeIf(range -> range.span == span);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T[] getSpans(int start, int end, Class<T> type) {
        checkRange(start, end);
        List<T> result = new ArrayList<>();
        for (Range range : spans) {
            if (!type.isInstance(range.span) || range.start > end || range.end < start) {
                continue;
            }
            // Android Spanned: nonempty ranges which only touch do not intersect.
            // Empty spans/queries at the boundary do intersect.
            if (range.start != range.end && start != end
                    && (range.start == end || range.end == start)) {
                continue;
            }
            result.add(type.cast(range.span));
        }
        return result.toArray((T[]) Array.newInstance(type, result.size()));
    }

    @Override
    public int getSpanStart(Object span) {
        for (Range range : spans) {
            if (range.span == span) {
                return range.start;
            }
        }
        return -1;
    }

    @Override
    public int getSpanEnd(Object span) {
        for (Range range : spans) {
            if (range.span == span) {
                return range.end;
            }
        }
        return -1;
    }

    @Override
    public int getSpanFlags(Object span) {
        for (Range range : spans) {
            if (range.span == span) {
                return range.flags;
            }
        }
        return 0;
    }

    private void checkRange(int start, int end) {
        if (start < 0 || end < start || end > text.length()) {
            throw new IndexOutOfBoundsException(start + ".." + end + " / " + text.length());
        }
    }
}

final class TextUtils {
    static int indexOf(CharSequence text, String needle) {
        return text.toString().indexOf(needle);
    }
}

final class Paint {
    static final class FontMetricsInt {
        int top = -18;
        int ascent = -16;
        int descent = 4;
        int bottom = 6;
    }
}

final class SharedConfig {
    static final int PERFORMANCE_CLASS_LOW = 0;
    static final int PERFORMANCE_CLASS_AVERAGE = 1;
    static final int PERFORMANCE_CLASS_HIGH = 2;
    static int performanceClass = PERFORMANCE_CLASS_AVERAGE;

    static int getDevicePerformanceClass() {
        return performanceClass;
    }
}

final class Emoji {
    static final class EmojiSpan { }
}

class AnimatedEmojiSpan {
    final long documentId;
    final TLRPC.Document document;
    final float scale;
    Paint.FontMetricsInt fontMetrics;
    boolean top;
    boolean standard;

    AnimatedEmojiSpan(long documentId, float scale, Paint.FontMetricsInt fontMetrics) {
        this.documentId = documentId;
        this.document = null;
        this.scale = scale;
        this.fontMetrics = fontMetrics;
    }

    AnimatedEmojiSpan(TLRPC.Document document, float scale, Paint.FontMetricsInt fontMetrics) {
        this.documentId = document.id;
        this.document = document;
        this.scale = scale;
        this.fontMetrics = fontMetrics;
    }

    void replaceFontMetrics(Paint.FontMetricsInt fontMetrics) {
        this.fontMetrics = fontMetrics;
    }
}

final class AndroidUtilities {
    static boolean intersect1d(int x1, int x2, int y1, int y2) {
        return Math.max(x1, x2) > Math.min(y1, y2) && Math.max(y1, y2) > Math.min(x1, x2);
    }
}

final class TLRPC {
    static class MessageEntity {
        int offset;
        int length;
    }

    static final class Document {
        long id;
    }

    static final class TL_messageEntityCustomEmoji extends MessageEntity {
        long document_id;
        Document document;
    }

    static final class TL_messageEntityCode extends MessageEntity { }
    static final class TL_messageEntityPre extends MessageEntity { }
    static final class TL_messageEntityUrl extends MessageEntity { }
    static final class TL_messageEntityTextUrl extends MessageEntity { }
    static final class TL_messageEntityBold extends MessageEntity { }
}
