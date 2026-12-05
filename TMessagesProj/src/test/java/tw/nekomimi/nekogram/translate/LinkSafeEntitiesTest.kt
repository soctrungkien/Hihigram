package tw.nekomimi.nekogram.translate

import org.telegram.tgnet.TLRPC
import java.util.Locale
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine

/** Runs against real compiled Telegram entity classes; no Android runtime/native library is needed. */
object LinkSafeEntitiesTest {
    @JvmStatic
    fun main(args: Array<String>) {
        preservesLinkAndAllFormattingMetadata()
        preservesSemanticEntityMetadata()
        unlinkedMessagesUseOriginalRequest()
        linkOnlyMessageMakesNoRequests()
        invalidEntityFailsBeforeAnyRequest()
        copiesLocalOnlyBaseMetadata()
        snapshotsMetadataBeforeSuspending()
        privateValuesIncludeLabelAndHiddenTarget()
        println("LinkSafeEntities: 8 tests passed")
    }

    private fun preservesLinkAndAllFormattingMetadata() {
        val source = "hello private label bye"
        val link = TLRPC.TL_messageEntityTextUrl().apply {
            offset = 6
            length = 13
            url = "https://private.example/secret"
        }
        val bold = TLRPC.TL_messageEntityBold().apply { offset = 0; length = source.length }
        val italic = TLRPC.TL_messageEntityItalic().apply { offset = 3; length = 18 }
        val underline = TLRPC.TL_messageEntityUnderline().apply { offset = 6; length = 13 }
        val strike = TLRPC.TL_messageEntityStrike().apply { offset = 6; length = 13 }
        val spoiler = TLRPC.TL_messageEntitySpoiler().apply { offset = 6; length = 13 }
        val code = TLRPC.TL_messageEntityCode().apply { offset = 6; length = 13 }
        val pre = TLRPC.TL_messageEntityPre().apply { offset = 0; length = source.length; language = "kotlin" }
        val quote = TLRPC.TL_messageEntityBlockquote().apply {
            offset = 0
            length = source.length
            collapsed = true
            flags = 128
        }
        val entities = arrayListOf<TLRPC.MessageEntity>(link, bold, italic, underline, strike, spoiler, code, pre, quote)
        val calls = ArrayList<String>()
        val translated = runSuspend {
            LinkSafeEntities.translate(source, entities, {
                calls.add(it)
                "[$it extended]"
            }, { error("Must not use original request with links") })
        }
        check(calls.none { "private" in it || "secret" in it })
        check(translated.entities.size == entities.size)
        check(translated.text.substring(translated.entities[0].offset, translated.entities[0].offset + translated.entities[0].length) == "private label")
        check(translated.entities[0].url == link.url)
        for (i in entities.indices) {
            check(translated.entities[i] !== entities[i])
            check(translated.entities[i].javaClass == entities[i].javaClass)
            check(translated.entities[i].offset + translated.entities[i].length <= translated.text.length)
        }
        check(translated.entities[1].length == translated.text.length)
        check(translated.entities[7].language == "kotlin")
        check(translated.entities[8].collapsed)
        check(translated.entities[8].flags == 129)
        check(quote.flags == 128 && quote.length == source.length)
        check(link.offset == 6 && link.length == 13)
    }

    private fun preservesSemanticEntityMetadata() {
        val emoji = TLRPC.TL_messageEntityCustomEmoji().apply {
            offset = 0; length = 2; document_id = 123456789L; document = TLRPC.TL_documentEmpty()
        }
        val mention = TLRPC.TL_messageEntityMentionName().apply {
            offset = 3; length = 5; user_id = 456L
        }
        val date = TLRPC.TL_messageEntityFormattedDate().apply {
            offset = 9; length = 4; date = 10000000; relative = true; short_time = true
        }
        val source = "\ud83d\ude00 label date hello"
        val entities = arrayListOf<TLRPC.MessageEntity>(emoji, mention, date)
        val calls = ArrayList<String>()
        val translated = runSuspend {
            LinkSafeEntities.translate(source, entities, { calls.add(it); it.uppercase(Locale.ROOT) }, { error("Original request") })
        }
        check(translated.text == "\ud83d\ude00 label date HELLO") { translated.text }
        check(calls == listOf("hello"))
        val newEmoji = translated.entities[0] as TLRPC.TL_messageEntityCustomEmoji
        val newMention = translated.entities[1] as TLRPC.TL_messageEntityMentionName
        val newDate = translated.entities[2] as TLRPC.TL_messageEntityFormattedDate
        check(newEmoji.document_id == emoji.document_id && newEmoji.document === emoji.document)
        check(newMention.user_id == mention.user_id)
        check(newDate.date == date.date && newDate.relative && newDate.short_time)
    }

    private fun unlinkedMessagesUseOriginalRequest() {
        val original = TLRPC.TL_textWithEntities().apply { text = "exact provider result" }
        var calls = 0
        val translated = runSuspend {
            LinkSafeEntities.translate("hello", arrayListOf(TLRPC.TL_messageEntityBold().apply { length = 5 }), {
                error("Must use unchanged provider request")
            }, { calls++; original })
        }
        check(translated === original && calls == 1)
    }

    private fun linkOnlyMessageMakesNoRequests() {
        val source = "https://example.org/secret"
        val translated = runSuspend {
            LinkSafeEntities.translate(source, arrayListOf(), { error("Link leaked") }, { error("Link leaked") })
        }
        check(translated.text == source && translated.entities.isEmpty())
    }

    private fun invalidEntityFailsBeforeAnyRequest() {
        val invalid = TLRPC.TL_messageEntityTextUrl().apply { offset = Int.MAX_VALUE; length = 1; url = "secret" }
        val failure = runCatching {
            runSuspend {
                LinkSafeEntities.translate("hello", arrayListOf(invalid), { error("Unexpected request") }, { error("Unexpected request") })
            }
        }.exceptionOrNull()
        check(failure is IllegalArgumentException)
    }

    private fun copiesLocalOnlyBaseMetadata() {
        val entity = TLRPC.TL_messageEntityUrl().apply {
            offset = 1; length = 5; url = "https://example.org/private"; language = "local metadata"
        }
        val copied = LinkSafeEntities.copyEntity(entity)
        check(copied !== entity && copied.javaClass == entity.javaClass)
        check(copied.offset == entity.offset && copied.length == entity.length)
        check(copied.url == entity.url && copied.language == entity.language)
    }

    private fun snapshotsMetadataBeforeSuspending() {
        val source = "hello label end"
        val entity = TLRPC.TL_messageEntityTextUrl().apply {
            offset = 6; length = 5; url = "https://example.org/original"
        }
        val translated = runSuspend {
            LinkSafeEntities.translate(source, arrayListOf(entity), {
                // A user can edit mutable entity/span metadata while the provider is suspended.
                entity.url = "https://example.org/changed"
                entity.offset = 0
                entity.length = 1
                it.uppercase(Locale.ROOT)
            }, { error("Unexpected unprotected request") })
        }
        check(translated.text == "HELLO label END")
        val copied = translated.entities.single()
        check(copied.url == "https://example.org/original" && copied.offset == 6 && copied.length == 5)
    }

    private fun privateValuesIncludeLabelAndHiddenTarget() {
        val source = "hello label end"
        val link = TLRPC.TL_messageEntityTextUrl().apply {
            offset = 6; length = 5; url = "custom://private-token"
        }
        val bold = TLRPC.TL_messageEntityBold().apply { offset = 0; length = source.length }
        check(LinkSafeEntities.privateValues(source, listOf(link, bold)) ==
            listOf("label", "custom://private-token"))
        val context = LinkSafeTranslation.redactLinks("Reply: label custom://private-token", LinkSafeEntities.privateValues(source, listOf(link)))
        check(context == "Reply: [link omitted] [link omitted]")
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
