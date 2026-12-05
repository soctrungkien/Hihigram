package tw.nekomimi.nekogram.translate

/**
 * A UI-thread snapshot for a manual input translation, including retries. [text] is independent of
 * the editable for known mutable message spans. Callers must additionally guard editable identity,
 * text/selection changes, cancellation, and the view's lifetime before inserting a result.
 */
class InputTranslationSnapshot internal constructor(
    val text: CharSequence,
    private val matchesDraft: (CharSequence) -> Boolean
) {
    /** Ignores selection/composition/layout spans, but checks message spans and their known metadata. */
    fun matches(draft: CharSequence): Boolean = try {
        matchesDraft(draft)
    } catch (_: Exception) {
        // If metadata can no longer be read safely, do not overwrite the current draft.
        false
    }
}
