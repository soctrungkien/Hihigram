package tw.nekomimi.nekogram.translate

import java.util.TreeSet
import java.util.regex.Pattern

/**
 * A provider-independent translation plan. Protected text and range metadata never leave the device.
 *
 * Splitting at every range boundary also lets us move arbitrary overlapping formatting ranges without
 * asking a provider to preserve HTML or opaque placeholders. Offsets are UTF-16, as in Telegram and
 * Android spans. This file deliberately has no Android or Telegram dependencies so it can be JVM-tested.
 */
internal object LinkSafeTranslation {
    data class Range<T>(val start: Int, val end: Int, val value: T, val keepText: Boolean = false)
    data class Result<T>(val text: String, val ranges: List<Range<T>>)

    private data class Interval(val start: Int, val end: Int)

    // Recognize explicit schemes as well as scheme-less links, including IDN and punycode domains.
    // This is intentionally conservative: leaving a possible link untranslated is safer than sending
    // part of a private URL to a provider. Terminal sentence punctuation is handled separately.
    private const val DOMAIN_LABEL = "[\\p{L}\\p{N}](?:[\\p{L}\\p{M}\\p{N}-]{0,61}[\\p{L}\\p{M}\\p{N}])?"
    private const val DOMAIN_DOT = "[.\\u3002\\uff0e\\uff61]"
    private const val DOMAIN = "(?:$DOMAIN_LABEL$DOMAIN_DOT)+(?:xn--[a-z0-9-]{2,59}|[\\p{L}\\p{M}]{2,63})(?![\\p{L}\\p{M}\\p{N}_-])"
    private const val URL_TAIL = "[^\\s\\p{Z}<>\"`]+"
    private val links = Pattern.compile(
        "(?iu)(?:" +
            "[a-z][a-z0-9+.-]*://$URL_TAIL" +
            "|(?:mailto:|tel:|tg:)$URL_TAIL" +
            "|(?<![\\p{L}\\p{N}_])(?:" +
            "//$DOMAIN(?::[0-9]{1,5})?(?:[/#?]$URL_TAIL)?" +
            "|[\\p{L}\\p{M}\\p{N}.!#$%&'*+/=?^_`{|}~-]+@$DOMAIN" +
            "|(?:www\\.)?$DOMAIN(?::[0-9]{1,5})?(?:[/#?]$URL_TAIL)?" +
            "|(?:[0-9]{1,3}\\.){3}[0-9]{1,3}(?::[0-9]{1,5})?(?:[/#?]$URL_TAIL)?" +
            "))"
    )
    private val chatLinks = Pattern.compile(
        "(?u)(?<![\\p{L}\\p{N}_])(?:@[a-zA-Z0-9_]{1,32}|#[\\p{L}\\p{N}_]+|\\$[A-Z]{1,8}|/[a-zA-Z0-9_]+(?:@[a-zA-Z0-9_]+)?)(?![\\p{L}\\p{N}_])"
    )

    class Plan<T> internal constructor(
        private val source: String,
        private val ranges: List<Range<T>>,
        private val boundaries: List<Int>,
        private val protected: List<Pair<Int, Int>>
    ) {
        val hasProtectedText: Boolean get() = protected.isNotEmpty()

        /** Never let an editor selection slice a URL/linked label into an unrecognizable fragment. */
        fun expandSelection(start: Int, end: Int): Pair<Int, Int> {
            require(start >= 0 && end >= start && end <= source.length)
            if (start == end) return start to end
            var left = if (isCodePointBoundary(source, start)) start else start - 1
            var right = if (isCodePointBoundary(source, end)) end else end + 1
            for (interval in protected) {
                if (interval.first < right && interval.second > left) {
                    left = minOf(left, interval.first)
                    right = maxOf(right, interval.second)
                }
            }
            return left to right
        }

        suspend fun translate(translatePart: suspend (String) -> String): Result<T> {
            val output = StringBuilder()
            val positions = HashMap<Int, Int>()
            var protectedIndex = 0
            positions[0] = 0
            for (index in 0 until boundaries.lastIndex) {
                val start = boundaries[index]
                val end = boundaries[index + 1]
                while (protectedIndex < protected.size && protected[protectedIndex].second <= start) {
                    protectedIndex++
                }
                val keepText = protectedIndex < protected.size && protected[protectedIndex].first < end
                val part = source.substring(start, end)
                output.append(if (keepText) part else translateKeepingWhitespace(part, translatePart))
                positions[end] = output.length
            }
            return Result(output.toString(), ranges.map {
                it.copy(start = positions.getValue(it.start), end = positions.getValue(it.end))
            })
        }
    }

    fun <T> prepare(source: String, ranges: List<Range<T>> = emptyList()): Plan<T> {
        val boundaries = TreeSet<Int>()
        boundaries.add(0)
        boundaries.add(source.length)
        val protected = findLinks(source).toMutableList()
        for (range in ranges) {
            require(range.start >= 0 && range.end >= range.start && range.end <= source.length &&
                isCodePointBoundary(source, range.start) && isCodePointBoundary(source, range.end)) {
                "Invalid translation range ${range.start}..${range.end} for ${source.length} UTF-16 units"
            }
            boundaries.add(range.start)
            boundaries.add(range.end)
            if (range.keepText && range.end > range.start) {
                protected.add(Interval(range.start, range.end))
            }
        }
        // Keep paragraph boundaries, CRLF and blank lines intact even if a provider trims its output.
        var index = 0
        while (index < source.length) {
            if (source[index] == '\r' || source[index] == '\n') {
                val start = index++
                if (source[start] == '\r' && index < source.length && source[index] == '\n') index++
                boundaries.add(start)
                boundaries.add(index)
            } else {
                index++
            }
        }
        val merged = ArrayList<Pair<Int, Int>>()
        for (interval in protected.sortedWith(compareBy({ it.start }, { it.end }))) {
            boundaries.add(interval.start)
            boundaries.add(interval.end)
            if (merged.isNotEmpty() && interval.start <= merged.last().second) {
                val previous = merged.removeAt(merged.lastIndex)
                merged.add(previous.first to maxOf(previous.second, interval.end))
            } else {
                merged.add(interval.start to interval.end)
            }
        }
        return Plan(source, ranges.toList(), boundaries.toList(), merged)
    }

    /** Also remove links from optional LLM context, not just from the text being translated. */
    fun redactLinks(source: String?, privateValues: List<String> = emptyList()): String? {
        if (source == null) return null
        val protected = findLinks(source).toMutableList()
        // Find known linked labels/targets in the original context, before any replacements. A label
        // can itself contain a URL, and sequential replacements would expose the rest of that label.
        for (value in privateValues.distinct()) {
            if (value.isBlank()) continue
            var index = source.indexOf(value)
            while (index >= 0) {
                protected.add(Interval(index, index + value.length))
                index = source.indexOf(value, index + 1)
            }
        }
        val result = StringBuilder()
        var start = 0
        for (interval in merge(protected)) {
            result.append(source, start, interval.start).append("[link omitted]")
            start = interval.end
        }
        return result.append(source, start, source.length).toString()
    }

    private fun findLinks(source: String): List<Interval> {
        val result = ArrayList<Interval>()
        for (pattern in listOf(links, chatLinks)) {
            val matcher = pattern.matcher(source)
            while (matcher.find()) {
                val end = trimLinkEnd(source, matcher.start(), matcher.end())
                if (end > matcher.start()) result.add(Interval(matcher.start(), end))
            }
        }
        return result
    }

    private fun merge(intervals: List<Interval>): List<Interval> {
        val result = ArrayList<Interval>()
        for (interval in intervals.sortedWith(compareBy({ it.start }, { it.end }))) {
            if (result.isNotEmpty() && interval.start <= result.last().end) {
                val previous = result.removeAt(result.lastIndex)
                result.add(Interval(previous.start, maxOf(previous.end, interval.end)))
            } else {
                result.add(interval)
            }
        }
        return result
    }

    private fun trimLinkEnd(source: String, start: Int, originalEnd: Int): Int {
        var end = originalEnd
        while (end > start) {
            val last = source[end - 1]
            if (last in ".,;:!?\u3002\uff0c\uff01\uff1f\u2026") {
                end--
                continue
            }
            val opening = when (last) {
                ')' -> '('
                ']' -> '['
                '}' -> '{'
                else -> break
            }
            var balance = 0
            for (index in start until end) {
                if (source[index] == opening) balance++
                if (source[index] == last) balance--
            }
            if (balance >= 0) break
            end--
        }
        return end
    }

    private fun isCodePointBoundary(source: String, index: Int): Boolean =
        index == 0 || index == source.length ||
            !Character.isHighSurrogate(source[index - 1]) || !Character.isLowSurrogate(source[index])

    private suspend fun translateKeepingWhitespace(part: String, translatePart: suspend (String) -> String): String {
        // Punctuation, line breaks, emoji and numbers alone need no external request. Iterate code
        // points so supplementary-plane letters (e.g. CJK Extension B) are still translated.
        var index = 0
        var hasLetters = false
        while (index < part.length) {
            val codePoint = Character.codePointAt(part, index)
            if (Character.isLetter(codePoint)) {
                hasLetters = true
                break
            }
            index += Character.charCount(codePoint)
        }
        if (!hasLetters) return part
        val start = part.indexOfFirst { !it.isWhitespace() }
        val end = part.indexOfLast { !it.isWhitespace() } + 1
        val translated = translatePart(part.substring(start, end))
        check(translated.isNotBlank()) { "Translation provider returned empty text" }
        return part.substring(0, start) + translated.trim() + part.substring(end)
    }
}
