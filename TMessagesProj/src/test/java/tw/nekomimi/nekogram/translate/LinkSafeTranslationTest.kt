package tw.nekomimi.nekogram.translate

import java.util.Locale
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine

/** Standalone JVM tests: run via src/test/translation/run-link-safe-translation.ps1 (no Android/Gradle). */
object LinkSafeTranslationTest {
    @JvmStatic
    fun main(args: Array<String>) {
        preservesRawUrlsAndPunctuation()
        preservesSchemeLessUnicodeAndEmailLinks()
        preservesCustomSchemesAndUrlSyntax()
        linkedLabelsNeverReachProvider()
        overlappingFormattingIsRemapped()
        repeatedAndAdjacentLinksStayInPlace()
        onlyLinksMakeNoRequests()
        paragraphBoundariesAndWhitespaceArePreserved()
        utf16OffsetsRemainValid()
        providersCannotConsumeOrReorderProtectedText()
        contextLinksAndKnownLabelsAreRedacted()
        invalidRangesFailBeforeAnyRequest()
        providerFailureDoesNotReturnPartialText()
        emptyProviderResultFails()
        noLinksCanUseOriginalRequest()
        partialSelectionsExpandToWholeLinks()
        contextLabelsContainingLinksStayPrivate()
        internationalDomainSeparatorsAndCombiningMarksStayPrivate()
        supplementaryLettersAreTranslated()
        brokenSurrogateRangesFailBeforeRequests()
        explicitSchemesBesideNonLatinTextStayPrivate()
        println("LinkSafeTranslation: 21 tests passed")
    }

    private fun preservesRawUrlsAndPunctuation() {
        val url = "https://example.com/a_(b)?q=Hello&token=secret#part"
        val calls = ArrayList<String>()
        val result = translate("Read ($url), thanks.", calls)
        check(result.text == "READ ($url), THANKS.") { result.text }
        check(calls == listOf("Read (", "), thanks.")) { calls }
        check(calls.none { "example" in it || "secret" in it })
    }

    private fun preservesSchemeLessUnicodeAndEmailLinks() {
        val links = listOf("www.example.org/a?q=Secret", "t.me/SomeBot", "example.net", "m\u00fcnchen.de/\u00fcber", "\u4f8b\u5b50.\u516c\u53f8/\u79d8\u5bc6", "xn--bcher-kva.de", "example.xn--p1ai", "User.Name+tag@example.org")
        val calls = ArrayList<String>()
        val result = translate("Visit ${links.joinToString(" and ")}, now", calls)
        check(result.text == "VISIT ${links.joinToString(" AND ")}, NOW") { result.text }
        check(calls.none { call -> links.any { it in call } }) { calls }
        check(calls.none { "User.Name" in it || "Secret" in it })
    }

    private fun preservesCustomSchemesAndUrlSyntax() {
        val links = listOf("tg://resolve?domain=Secret", "mailto:User@Example.com", "ftp://127.0.0.1/a", "https://example.com/O'Reilly", "custom+app://token/secret", "192.168.1.2:8080/private", "//example.org/private")
        val calls = ArrayList<String>()
        val result = translate("Open ${links.joinToString(" or ")}", calls)
        check(result.text == "OPEN ${links.joinToString(" OR ")}") { result.text }
        check(calls == listOf("Open") + List(links.lastIndex) { "or" }) { calls }
    }

    private fun linkedLabelsNeverReachProvider() {
        val source = "Read Private linked label please"
        val value = "https://private.invalid/secret"
        val range = LinkSafeTranslation.Range(5, 25, value, true)
        val calls = ArrayList<String>()
        val result = runSuspend {
            LinkSafeTranslation.prepare(source, listOf(range)).translate {
                calls.add(it)
                when (it) {
                    "Read" -> "Please read this"
                    "please" -> "thank you very much"
                    else -> error("Linked label leaked: $it")
                }
            }
        }
        check(result.text == "Please read this Private linked label thank you very much") { result.text }
        check(calls == listOf("Read", "please"))
        val restored = result.ranges.single()
        check(result.text.substring(restored.start, restored.end) == "Private linked label")
        check(restored.value === value)
    }

    private fun overlappingFormattingIsRemapped() {
        val source = "hello label bye"
        val ranges = listOf(
            LinkSafeTranslation.Range(0, source.length, "bold"),
            LinkSafeTranslation.Range(3, 13, "italic"),
            LinkSafeTranslation.Range(6, 11, "https://hidden.invalid", true),
            LinkSafeTranslation.Range(6, 11, "underline")
        )
        val result = runSuspend { LinkSafeTranslation.prepare(source, ranges).translate { "[$it changed]" } }
        val bold = result.ranges[0]
        val italic = result.ranges[1]
        val link = result.ranges[2]
        check(bold.start == 0 && bold.end == result.text.length)
        check(italic.start > bold.start && italic.start < link.start && italic.end > link.end)
        check(result.text.substring(link.start, link.end) == "label")
        check(link.start == result.ranges[3].start && link.end == result.ranges[3].end)
        check(ranges[0].end == source.length) // Caller metadata remains untouched.
    }

    private fun repeatedAndAdjacentLinksStayInPlace() {
        val url = "https://example.org/Secret"
        val source = "hi $url $url bye"
        val calls = ArrayList<String>()
        check(translate(source, calls).text == "HI $url $url BYE")
        check(calls == listOf("hi", "bye"))

        val result = runSuspend {
            LinkSafeTranslation.prepare("AB end", listOf(
                LinkSafeTranslation.Range(0, 1, "a", true),
                LinkSafeTranslation.Range(1, 2, "b", true)
            )).translate { it.uppercase(Locale.ROOT) }
        }
        check(result.text == "AB END")
        check(result.ranges.map { it.end - it.start } == listOf(1, 1))
    }

    private fun onlyLinksMakeNoRequests() {
        val calls = ArrayList<String>()
        val source = "https://example.org/secret\n@SomeUser #Topic /start@SomeBot \$USD"
        check(translate(source, calls).text == source)
        check(calls.isEmpty()) { calls }
        check(translate("", calls).text.isEmpty())
        check(calls.isEmpty())
    }

    private fun paragraphBoundariesAndWhitespaceArePreserved() {
        val source = "  hello\t https://example.org/Secret\r\n\r\nthere  \n  again\t"
        val calls = ArrayList<String>()
        val result = translate(source, calls)
        check(result.text == "  HELLO\t https://example.org/Secret\r\n\r\nTHERE  \n  AGAIN\t") { result.text }
        check(calls == listOf("hello", "there", "again"))
    }

    private fun utf16OffsetsRemainValid() {
        val source = "\ud83d\ude00 hi \ud83e\uddf7 label end"
        val start = source.indexOf("label")
        val emoji = source.indexOf("\ud83e\uddf7")
        val result = runSuspend {
            LinkSafeTranslation.prepare(source, listOf(
                LinkSafeTranslation.Range(start, start + 5, "link", true),
                LinkSafeTranslation.Range(emoji, emoji + 2, "custom emoji", true)
            )).translate { "long $it" }
        }
        check(result.text.substring(result.ranges[0].start, result.ranges[0].end) == "label")
        check(result.text.substring(result.ranges[1].start, result.ranges[1].end) == "\ud83e\uddf7")
        check(result.ranges[1].end - result.ranges[1].start == 2)
    }

    private fun providersCannotConsumeOrReorderProtectedText() {
        val source = "before [LINK_0] https://example.org/secret after"
        val calls = ArrayList<String>()
        val result = runSuspend {
            LinkSafeTranslation.prepare<Unit>(source).translate {
                calls.add(it)
                "a provider is free to rewrite every character"
            }
        }
        check("https://example.org/secret" in result.text)
        check(calls.none { "example.org" in it })
        check(result.text.count { it == ':' } == 1)
    }

    private fun contextLinksAndKnownLabelsAreRedacted() {
        val context = "Reply: Private label https://example.org/secret and @Someone"
        val result = LinkSafeTranslation.redactLinks(context, listOf("Private label"))!!
        check("Private label" !in result && "example.org" !in result && "@Someone" !in result)
        check(result.startsWith("Reply: [link omitted]"))
        check(LinkSafeTranslation.redactLinks(null) == null)
        check(LinkSafeTranslation.redactLinks("Ordinary words") == "Ordinary words")
    }

    private fun contextLabelsContainingLinksStayPrivate() {
        val label = "private https://example.org/secret label"
        val context = "Reply: $label and $label"
        check(LinkSafeTranslation.redactLinks(context, listOf(label)) ==
            "Reply: [link omitted] and [link omitted]")
        // Overlapping private values must be merged in source coordinates, not replaced in order.
        check(LinkSafeTranslation.redactLinks("abcde", listOf("abc", "cde")) == "[link omitted]")
    }

    private fun invalidRangesFailBeforeAnyRequest() {
        for (range in listOf(
            LinkSafeTranslation.Range(-1, 2, "x"),
            LinkSafeTranslation.Range(2, 1, "x"),
            LinkSafeTranslation.Range(0, Int.MAX_VALUE, "x")
        )) {
            check(runCatching { LinkSafeTranslation.prepare("hello", listOf(range)) }.exceptionOrNull() is IllegalArgumentException)
        }
    }

    private fun providerFailureDoesNotReturnPartialText() {
        var calls = 0
        val failure = runCatching {
            runSuspend {
                LinkSafeTranslation.prepare<Unit>("before https://secret.example after").translate {
                    if (++calls == 2) error("provider failed")
                    "translated"
                }
            }
        }.exceptionOrNull()
        check(failure?.message == "provider failed")
    }

    private fun emptyProviderResultFails() {
        val failure = runCatching {
            runSuspend { LinkSafeTranslation.prepare<Unit>("hello https://secret.example").translate { " " } }
        }.exceptionOrNull()
        check(failure is IllegalStateException)
    }

    private fun noLinksCanUseOriginalRequest() {
        check(!LinkSafeTranslation.prepare<Unit>("ordinary words").hasProtectedText)
        check(!LinkSafeTranslation.prepare("bold text", listOf(LinkSafeTranslation.Range(0, 4, "bold"))).hasProtectedText)
        check(LinkSafeTranslation.prepare("blue text", listOf(LinkSafeTranslation.Range(0, 4, "link", true))).hasProtectedText)
    }

    private fun partialSelectionsExpandToWholeLinks() {
        val source = "hi https://example.org/private then label bye"
        val linkStart = source.indexOf("https")
        val linkEnd = source.indexOf(" then")
        val labelStart = source.indexOf("label")
        val plan = LinkSafeTranslation.prepare(source, listOf(
            LinkSafeTranslation.Range(labelStart, labelStart + 5, "hidden target", true)
        ))
        check(plan.expandSelection(linkStart + 10, linkStart + 12) == linkStart to linkEnd)
        check(plan.expandSelection(labelStart + 1, labelStart + 3) == labelStart to labelStart + 5)
        check(plan.expandSelection(0, 2) == 0 to 2)
        check(plan.expandSelection(linkEnd, linkEnd + 2) == linkEnd to linkEnd + 2)
        check(plan.expandSelection(linkStart + 1, linkStart + 1) == linkStart + 1 to linkStart + 1)
        val unicode = LinkSafeTranslation.prepare<Unit>("\ud83d\ude00 hi")
        check(unicode.expandSelection(1, 3) == 0 to 3)
        check(unicode.expandSelection(0, 1) == 0 to 2)
    }

    private fun internationalDomainSeparatorsAndCombiningMarksStayPrivate() {
        val links = listOf("example\uff0eorg/private", "example\u3002org/Secret", "bu\u0308cher.de/private", "\u4f8b\u5b50\uff61\u516c\u53f8/\u79d8\u5bc6")
        val calls = ArrayList<String>()
        val result = translate("visit ${links.joinToString(" and ")} now", calls)
        check(result.text == "VISIT ${links.joinToString(" AND ")} NOW") { result.text }
        check(calls == listOf("visit", "and", "and", "and", "now")) { calls }
    }

    private fun supplementaryLettersAreTranslated() {
        val calls = ArrayList<String>()
        val source = "\ud840\udc00 https://example.org/Secret"
        val result = runSuspend {
            LinkSafeTranslation.prepare<Unit>(source).translate { calls.add(it); "translated" }
        }
        check(calls == listOf("\ud840\udc00"))
        check(result.text == "translated https://example.org/Secret")
    }

    private fun brokenSurrogateRangesFailBeforeRequests() {
        check(runCatching {
            LinkSafeTranslation.prepare("\ud83d\ude00 label", listOf(LinkSafeTranslation.Range(1, 2, "invalid")))
        }.exceptionOrNull() is IllegalArgumentException)
    }

    private fun explicitSchemesBesideNonLatinTextStayPrivate() {
        val calls = ArrayList<String>()
        val source = "\u8bf7\u770bhttps://example.org/Secret"
        val result = runSuspend {
            LinkSafeTranslation.prepare<Unit>(source).translate { calls.add(it); "READ" }
        }
        check(calls == listOf("\u8bf7\u770b")) { calls }
        check(result.text == "READhttps://example.org/Secret")
        check(LinkSafeTranslation.redactLinks(source) == "\u8bf7\u770b[link omitted]")
    }

    private fun translate(source: String, calls: MutableList<String>): LinkSafeTranslation.Result<Unit> = runSuspend {
        LinkSafeTranslation.prepare<Unit>(source).translate {
            calls.add(it)
            "  ${it.uppercase(Locale.ROOT)} \n"
        }
    }

    private fun <T> runSuspend(block: suspend () -> T): T {
        var completed: Result<T>? = null
        block.startCoroutine(object : Continuation<T> {
            override val context = EmptyCoroutineContext
            override fun resumeWith(result: Result<T>) { completed = result }
        })
        return checkNotNull(completed) { "Test unexpectedly suspended" }.getOrThrow()
    }
}
