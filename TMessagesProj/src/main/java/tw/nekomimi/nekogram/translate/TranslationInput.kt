package tw.nekomimi.nekogram.translate

import android.os.Parcel
import android.text.NoCopySpan
import android.text.ParcelableSpan
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextUtils
import android.text.style.CharacterStyle
import android.text.style.ClickableSpan
import android.text.style.ParagraphStyle
import android.text.style.ReplacementSpan
import android.text.style.URLSpan
import org.telegram.tgnet.SerializedData
import org.telegram.tgnet.TLRPC
import org.telegram.ui.Components.AnimatedEmojiSpan
import org.telegram.ui.Components.FormattedDateSpan
import org.telegram.ui.Components.QuoteSpan
import org.telegram.ui.Components.TextStyleSpan
import org.telegram.ui.Components.URLSpanReplacement
import org.telegram.utils.code.highlight.CodeHighlighting
import java.util.IdentityHashMap

/** Keeps the editor's actual spans, including link targets, instead of round-tripping them via HTML. */
internal object TranslationInput {
    private data class Span(val value: Any, val flags: Int)

    // These are app-owned classes, not hidden Android APIs. Their constructor-only metadata has no
    // getters; copying just the public TextStyleRun would silently lose custom size/color or routing.
    // An incompatible class change fails through the translation callback instead of flattening it.
    private val styleSize by lazy { TextStyleSpan::class.java.getDeclaredField("textSize").apply { isAccessible = true } }
    private val styleColor by lazy { TextStyleSpan::class.java.getDeclaredField("color").apply { isAccessible = true } }
    private val premiumNavigation by lazy {
        URLSpanReplacement::class.java.getDeclaredField("navigateToPremiumBot").apply { isAccessible = true }
    }
    private val appliedDate by lazy {
        FormattedDateSpan::class.java.getDeclaredConstructor(FormattedDateSpan::class.java, Boolean::class.javaPrimitiveType)
            .apply { isAccessible = true }
    }

    private data class DraftSpan(
        val value: Any,
        val start: Int,
        val end: Int,
        val flags: Int,
        val metadata: List<Any?>
    )

    fun snapshotDraft(source: CharSequence, skipLinks: Boolean): InputTranslationSnapshot {
        val original = source.toString()
        val spans = captureDraftSpans(source)
        val text = if (skipLinks) copyText(source) else original
        return InputTranslationSnapshot(text) { draft ->
            if (!TextUtils.equals(original, draft)) {
                false
            } else {
                val current = captureDraftSpans(draft)
                spans.size == current.size && spans.all { saved ->
                    current.any { it.value === saved.value && it.start == saved.start &&
                        it.end == saved.end && it.flags == saved.flags && it.metadata == saved.metadata }
                }
            }
        }
    }

    private fun captureDraftSpans(source: CharSequence): List<DraftSpan> = captureRanges(source).map {
        DraftSpan(it.value.value, it.start, it.end, it.value.flags, spanMetadata(it.value.value))
    }

    private fun styleMetadata(style: TextStyleSpan.TextStyleRun?): List<Any?>? = style?.let {
        listOf(it.flags, it.start, it.end, it.lng, it.header, it.urlEntity?.let(::entityMetadata))
    }

    private fun entityMetadata(entity: TLRPC.MessageEntity): List<Any?> {
        val copy = LinkSafeEntities.copyEntity(entity)
        val output = SerializedData()
        return try {
            copy.serializeToStream(output)
            listOf(copy.javaClass, output.toByteArray().toList(), copy.url, copy.language)
        } finally {
            output.cleanup()
        }
    }

    private fun spanMetadata(span: Any): List<Any?> = when (span) {
        is TextStyleSpan -> listOf(styleMetadata(span.textStyleRun), styleSize.getInt(span), styleColor.getInt(span))
        is URLSpanReplacement -> listOf(span.url, styleMetadata(span.textStyleRun), premiumNavigation.getBoolean(span))
        is FormattedDateSpan -> listOf(span.url, span.originalText, span.applied,
            styleMetadata(span.style), entityMetadata(span.entity))
        is URLSpan -> listOf(span.url)
        is QuoteSpan -> listOf(span.edit, span.isCollapsing)
        is QuoteSpan.QuoteStyleSpan -> listOf(span.span.edit, span.span.isCollapsing)
        is AnimatedEmojiSpan -> listOf(span.documentId, span.document, span.emoji, span.standard,
            span.full, span.top, span.invert, span.documentAbsolutePath)
        is CodeHighlighting.Span -> listOf(span.smallerSize, span.currentType, span.lng, span.code,
            styleMetadata(span.style))
        // Identity/positions/flags still protect custom spans without making assumptions about their
        // internals or serializing Telegram subclasses as lossy platform base types.
        else -> emptyList()
    }

    /** Materialize spans on the UI thread, not while the editable is being drawn on another thread. */
    class Result internal constructor(private val restore: () -> CharSequence) {
        fun toCharSequence(): CharSequence = restore()
    }

    class Snapshot internal constructor(private val source: CharSequence) {
        private val ranges = captureRanges(source)
        private val plan = LinkSafeTranslation.prepare(source.toString(), ranges)

        val privateValues: List<String> = ranges.filter { it.keepText }.flatMap { range ->
            val span = range.value.value
            listOfNotNull(
                source.subSequence(range.start, range.end).toString(),
                (span as? URLSpan)?.url,
                (span as? TextStyleSpan)?.textStyleRun?.urlEntity?.url,
                (span as? CodeHighlighting.Span)?.style?.urlEntity?.url
            )
        }

        suspend fun translate(translatePart: suspend (String) -> String): Result {
            // Preserve the legacy single request for plain unlinked text. Rich text retains its own
            // metadata without relying on a provider's lossy HTML support, even when it has no links.
            if (ranges.isEmpty() && !plan.hasProtectedText) {
                val translated = translatePart(source.toString())
                return Result { translated }
            }
            val translated = plan.translate(translatePart)
            return Result { restoreSpans(translated) }
        }
    }

    fun expandSelection(source: CharSequence, start: Int, end: Int): Pair<Int, Int> =
        LinkSafeTranslation.prepare(source.toString(), captureRanges(source)).expandSelection(start, end)

    fun snapshot(source: CharSequence): Snapshot = Snapshot(copyText(source))

    private fun copyText(source: CharSequence): CharSequence {
        if (source !is Spanned) return source.toString()
        // Text/spans are captured on the caller's UI thread. Clone editable styles so subsequent
        // user edits cannot mutate this snapshot, and so insertion will not collide with old spans.
        return restoreSpans(LinkSafeTranslation.Result(source.toString(), captureRanges(source)))
    }

    private fun captureRanges(source: CharSequence): List<LinkSafeTranslation.Range<Span>> {
        if (source !is Spanned) return emptyList()
        return source.getSpans(0, source.length, Any::class.java).mapNotNull { span ->
            val start = source.getSpanStart(span)
            val end = source.getSpanEnd(span)
            val flags = source.getSpanFlags(span)
            // Selection/composition/watchers are editor state, not message formatting. Collapsed
            // quote overlays are derived layout state; QuoteSpan rebuilds them after insertion.
            if (end <= start || span is NoCopySpan || flags and Spanned.SPAN_COMPOSING != 0 ||
                span is QuoteSpan.QuoteCollapsedPart ||
                span !is CharacterStyle && span !is ParagraphStyle) {
                null
            } else {
                LinkSafeTranslation.Range(start, end, Span(span, flags), keepText(span))
            }
        }
    }

    private fun restoreSpans(result: LinkSafeTranslation.Result<Span>): CharSequence {
        val output = SpannableStringBuilder(result.text)
        val rangesBySpan = IdentityHashMap<Any, LinkSafeTranslation.Range<Span>>()
        result.ranges.forEach { rangesBySpan[it.value.value] = it }
        val quotes = IdentityHashMap<QuoteSpan, QuoteSpan>()
        fun copyQuote(quote: QuoteSpan, fallback: LinkSafeTranslation.Range<Span>): QuoteSpan =
            quotes.getOrPut(quote) {
                val range = rangesBySpan[quote] ?: fallback
                val style = QuoteSpan.QuoteStyleSpan()
                QuoteSpan(quote.edit, quote.isCollapsing, style).apply {
                    style.span = this
                    adaptLineHeight = quote.adaptLineHeight
                    start = range.start
                    end = range.end
                }
            }

        for (range in result.ranges) {
            check(range.end > range.start) { "Translation lost a formatted text range" }
            val original = range.value.value
            val copy = when (original) {
                is TextStyleSpan -> if (original.javaClass == TextStyleSpan::class.java) {
                    TextStyleSpan(copyStyle(original.textStyleRun, range.start, range.end),
                        styleSize.getInt(original), styleColor.getInt(original))
                } else {
                    original
                }
                is URLSpanReplacement -> if (original.javaClass == URLSpanReplacement::class.java) {
                    URLSpanReplacement(original.url,
                        original.textStyleRun?.let { copyStyle(it, range.start, range.end) }).apply {
                        setNavigateToPremiumBot(premiumNavigation.getBoolean(original))
                    }
                } else {
                    original
                }
                is FormattedDateSpan -> if (original.javaClass == FormattedDateSpan::class.java) {
                    val copy = FormattedDateSpan(original.originalText,
                        original.style?.let { copyStyle(it, range.start, range.end) },
                        LinkSafeEntities.copyEntity(original.entity) as TLRPC.TL_messageEntityFormattedDate)
                    if (original.applied) appliedDate.newInstance(copy, true) else copy
                } else {
                    original
                }
                is QuoteSpan -> copyQuote(original, range)
                is QuoteSpan.QuoteStyleSpan -> copyQuote(original.span, range).styleSpan
                is AnimatedEmojiSpan -> if (original.javaClass == AnimatedEmojiSpan::class.java) {
                    AnimatedEmojiSpan.cloneSpan(original, null).apply {
                        size = original.size
                        cacheType = original.cacheType
                        emoji = original.emoji
                        standard = original.standard
                        full = original.full
                        top = original.top
                        invert = original.invert
                        documentAbsolutePath = original.documentAbsolutePath
                    }
                } else {
                    original
                }
                is CodeHighlighting.Span -> CodeHighlighting.Span(
                    original.smallerSize, original.currentType,
                    original.style?.let { copyStyle(it, range.start, range.end) }, original.lng,
                    result.text.substring(range.start, range.end)
                )
                // Telegram URL/emoji/date subclasses inherit ParcelableSpan but parcel as their
                // Android base type, losing semantic metadata. Only round-trip actual platform spans.
                is ParcelableSpan -> if (original.javaClass.name.startsWith("android.text.style.")) {
                    copyPlatformSpan(original)
                } else {
                    original
                }
                // Retain unknown semantic spans intact and protect their text, rather than dropping
                // plugin-defined metadata or guessing how to reconstruct it.
                else -> original
            }
            output.setSpan(copy, range.start, range.end, range.value.flags)
        }
        return output
    }

    private fun copyStyle(style: TextStyleSpan.TextStyleRun, start: Int, end: Int) =
        TextStyleSpan.TextStyleRun().apply {
            flags = style.flags
            this.start = start
            this.end = end
            lng = style.lng
            header = style.header
            urlEntity = style.urlEntity?.let { entity ->
                LinkSafeEntities.copyEntity(entity).apply { offset = start; length = end - start }
            }
        }

    private fun copyPlatformSpan(span: ParcelableSpan): Any {
        // TextUtils handles every platform ParcelableSpan without reflection/hidden APIs. This also
        // preserves newer StyleSpan/TypefaceSpan metadata not exposed by their simple constructors.
        val parcel = Parcel.obtain()
        return try {
            val holder = SpannableStringBuilder("x")
            holder.setSpan(span, 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            TextUtils.writeToParcel(holder, parcel, 0)
            parcel.setDataPosition(0)
            val copied = TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(parcel) as Spanned
            copied.getSpans(0, copied.length, Any::class.java).single()
        } finally {
            parcel.recycle()
        }
    }

    private fun isLinkedStyle(style: TextStyleSpan.TextStyleRun): Boolean =
        style.urlEntity != null || style.flags and (TextStyleSpan.FLAG_STYLE_URL or
            TextStyleSpan.FLAG_STYLE_TEXT_URL or TextStyleSpan.FLAG_STYLE_MENTION) != 0

    private fun keepText(span: Any): Boolean = when (span) {
        is ClickableSpan, is ReplacementSpan -> true
        is TextStyleSpan -> span.javaClass != TextStyleSpan::class.java || isLinkedStyle(span.textStyleRun)
        is CodeHighlighting.Span -> span.style?.let(::isLinkedStyle) == true
        is QuoteSpan, is QuoteSpan.QuoteStyleSpan, is ParagraphStyle, is ParcelableSpan -> false
        // Custom emoji, formatted dates, and unknown semantic spans must not be rewritten/dropped.
        else -> true
    }
}
