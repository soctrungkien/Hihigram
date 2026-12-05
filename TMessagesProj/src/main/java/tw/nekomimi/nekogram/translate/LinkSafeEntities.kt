package tw.nekomimi.nekogram.translate

import org.telegram.tgnet.SerializedData
import org.telegram.tgnet.TLRPC

/** Telegram adapter for [LinkSafeTranslation]; providers only receive unformatted, unlinked text. */
internal object LinkSafeEntities {
    suspend fun translate(
        query: String,
        entities: ArrayList<TLRPC.MessageEntity>,
        translatePart: suspend (String) -> String,
        translateOriginal: suspend () -> TLRPC.TL_textWithEntities
    ): TLRPC.TL_textWithEntities {
        val ranges = entities.map { entity ->
            require(entity.offset >= 0 && entity.offset <= query.length && entity.length >= 0 &&
                entity.length <= query.length - entity.offset) { "Invalid translation entity range" }
            LinkSafeTranslation.Range(
                entity.offset,
                entity.offset + entity.length,
                entity,
                !isFormatting(entity)
            )
        }
        val plan = LinkSafeTranslation.prepare(query, ranges)
        // Do not change request shape, provider behavior or formatting handling when there are no links.
        if (!plan.hasProtectedText) return translateOriginal()

        // Snapshot metadata before suspending; never mutate caller entities while translating.
        val copies = entities.map(::copyEntity)
        val translated = plan.translate(translatePart)
        return TLRPC.TL_textWithEntities().apply {
            text = translated.text
            this.entities = ArrayList(translated.ranges.mapIndexed { index, range ->
                check(range.start == range.end && copies[index].length == 0 || range.end > range.start) {
                    "Translation lost a formatted entity range"
                }
                copies[index].apply {
                    offset = range.start
                    length = range.end - range.start
                }
            })
        }
    }

    fun privateValues(query: String, entities: List<TLRPC.MessageEntity>): List<String> {
        val values = ArrayList<String>()
        for (entity in entities) {
            if (!isFormatting(entity)) {
                if (entity.offset >= 0 && entity.offset <= query.length && entity.length > 0 &&
                    entity.length <= query.length - entity.offset) {
                    values.add(query.substring(entity.offset, entity.offset + entity.length))
                }
                entity.url?.let { values.add(it) }
            }
        }
        return values
    }

    private fun isFormatting(entity: TLRPC.MessageEntity): Boolean =
        entity is TLRPC.TL_messageEntityBold || entity is TLRPC.TL_messageEntityItalic ||
            entity is TLRPC.TL_messageEntityUnderline || entity is TLRPC.TL_messageEntityStrike ||
            entity is TLRPC.TL_messageEntitySpoiler || entity is TLRPC.TL_messageEntityBlockquote ||
            entity is TLRPC.TL_messageEntityCode || entity is TLRPC.TL_messageEntityPre

    fun copyEntity(entity: TLRPC.MessageEntity): TLRPC.MessageEntity {
        // SerializedData is JVM-only. Unlike NativeByteBuffer/getObjectSize, it requires no native
        // library. Serialization preserves subtype-specific data, including future entity types.
        val output = SerializedData()
        val flags = entity.flags
        val bytes = try {
            entity.serializeToStream(output)
            output.toByteArray()
        } finally {
            entity.flags = flags
            output.cleanup()
        }
        val input = SerializedData(bytes)
        return try {
            checkNotNull(TLRPC.MessageEntity.TLdeserialize(input, input.readInt32(true), true)).also {
                // These base fields can also carry local-only metadata on entities whose TL schema
                // does not serialize them (e.g. URL targets attached by the editor's link detector).
                it.url = entity.url
                it.language = entity.language
                if (it is TLRPC.TL_messageEntityCustomEmoji && entity is TLRPC.TL_messageEntityCustomEmoji) {
                    it.document = entity.document
                }
            }
        } finally {
            input.cleanup()
        }
    }
}
