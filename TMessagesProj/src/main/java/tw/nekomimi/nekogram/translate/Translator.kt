package tw.nekomimi.nekogram.translate

import android.text.TextUtils
import android.view.View
import androidx.core.content.edit
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.LocaleController
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.messenger.TranslateController
import org.telegram.tgnet.TLRPC
import tw.nekomimi.nekogram.NekoConfig
import tw.nekomimi.nekogram.helpers.ChatsHelper
import tw.nekomimi.nekogram.translate.source.*
import org.telegram.ui.ActionBar.AlertDialog
import tw.nekomimi.nekogram.utils.AppScope
import tw.nekomimi.nekogram.utils.receiveLazy
import xyz.nextalone.nagram.NaConfig
import java.io.IOException
import java.util.Arrays
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

val String.code2Locale: Locale by receiveLazy<String, Locale> {
    val ret: Locale = if (this.isBlank()) {
        LocaleController.getInstance().currentLocale
    } else {
        val args = replace('-', '_').split('_')

        if (args.size == 1) {
            Locale(args[0])
        } else {
            Locale(args[0], args[1])
        }
    }
    ret
}

val Locale.locale2code by receiveLazy<Locale, String> {
    if (TextUtils.isEmpty(country)) {
        language
    } else {
        "$language-$country"
    }
}

val LocaleController.LocaleInfo.locale by receiveLazy<LocaleController.LocaleInfo, Locale> { pluralLangCode.code2Locale }

@Suppress("ConstPropertyName")
interface Translator {

    suspend fun doTranslate(
        from: String, to: String, query: String, entities: ArrayList<TLRPC.MessageEntity>
    ): TLRPC.TL_textWithEntities

    companion object {

        const val providerGoogle = 1
        const val providerGoogleCN = 2 // deprecated
        const val providerYandex = 3
        const val providerLingo = 4
        const val providerMicrosoft = 5
        const val providerRealMicrosoft = 6
        const val providerDeepL = 7
        const val providerTelegram = 8
        const val providerTranSmart = 9
        const val providerLLMTranslator = 10

        @JvmStatic
        fun getInputTranslateLangForChat(chatId: Long): String {
            val key = "translateInputLang_$chatId"
            return NekoConfig.getPreferences().getString(key, null)
                ?: NekoConfig.translateInputLang.String()
        }

        @JvmStatic
        fun setInputTranslateLangForChat(chatId: Long, langCode: String) {
            val key = "translateInputLang_$chatId"
            NekoConfig.getPreferences().edit {
                putString(key, langCode)
            }
        }

        @JvmStatic
        fun getInputTranslateLangLocaleForChat(chatId: Long): Locale {
            return getInputTranslateLangForChat(chatId).code2Locale
        }

        @Throws(Exception::class)
        suspend fun translate(to: Locale, query: String, provider: Int = 0): String {
            val result: TLRPC.TL_textWithEntities = translateBase(to, query, ArrayList(), provider.takeIf { it != 0 } ?: NekoConfig.translationProvider.Int())
            return result.text.toString()
        }

        @Throws(Exception::class)
        suspend fun translate(to: Locale, query: String, entities: ArrayList<TLRPC.MessageEntity>, provider: Int = 0): TLRPC.TL_textWithEntities {
            val result: TLRPC.TL_textWithEntities = translateBase(to, query, entities, provider.takeIf { it != 0 } ?: NekoConfig.translationProvider.Int())
            return result
        }

        @JvmStatic
        @JvmOverloads
        fun translate(
            to: Locale = NekoConfig.translateToLang.String()?.code2Locale
                ?: LocaleController.getInstance().currentLocale,
            query: String,
            provider: Int = 0,
            translateCallBack: TranslateCallBack
        ) {

            AppScope.io.launch {
                runCatching {
                    val result: String = translate(to, query, provider.takeIf { it != 0 } ?: NekoConfig.translationProvider.Int())

                    AndroidUtilities.runOnUIThread {
                        translateCallBack.onSuccess(result)
                    }
                }.onFailure {
                    AndroidUtilities.runOnUIThread {
                        translateCallBack.onFailed(
                            it is UnsupportedOperationException,
                            it.message ?: it.javaClass.simpleName
                        )
                    }
                }
            }
        }

        @JvmStatic
        @JvmOverloads
        fun translate(
            to: Locale = NekoConfig.translateToLang.String()?.code2Locale
                ?: LocaleController.getInstance().currentLocale,
            query: String,
            entities: ArrayList<TLRPC.MessageEntity>,
            translateCallBack: TranslateCallBack2
        ) {

            AppScope.io.launch {
                runCatching {
                    val result = translateBase(
                        to, query, entities, NekoConfig.translationProvider.Int()
                    )

                    AndroidUtilities.runOnUIThread { translateCallBack.onSuccess(result) }
                }.onFailure {
                    AndroidUtilities.runOnUIThread {
                        translateCallBack.onFailed(
                            it is UnsupportedOperationException,
                            it.message ?: it.javaClass.simpleName
                        )
                    }
                }
            }
        }

        @JvmStatic
        fun translateWithContext(
            to: Locale,
            query: String,
            entities: ArrayList<TLRPC.MessageEntity>,
            context: String?,
            translateCallBack: TranslateCallBack2
        ) {
            translateWithContext(
                to,
                query,
                entities,
                context,
                getBulkTranslateProvider(NekoConfig.translationProvider.Int()),
                translateCallBack
            )
        }

        @JvmStatic
        fun translateWithContext(
            to: Locale,
            query: String,
            entities: ArrayList<TLRPC.MessageEntity>,
            context: String?,
            provider: Int,
            translateCallBack: TranslateCallBack2
        ) {
            AppScope.io.launch {
                runCatching {
                    val effectiveProvider = provider.takeIf { it != 0 } ?: NekoConfig.translationProvider.Int()
                    val safeContext = if (NaConfig.skipLinksWhenTranslating.Bool()) {
                        LinkSafeTranslation.redactLinks(context, LinkSafeEntities.privateValues(query, entities))
                    } else {
                        context
                    }
                    val result = LLMTranslator.withTranslationContext(safeContext) {
                        translateBase(to, query, entities, effectiveProvider)
                    }
                    AndroidUtilities.runOnUIThread { translateCallBack.onSuccess(result) }
                }.onFailure {
                    AndroidUtilities.runOnUIThread {
                        translateCallBack.onFailed(
                            it is UnsupportedOperationException,
                            it.message ?: it.javaClass.simpleName
                        )
                    }
                }
            }
        }

        /** Preserve link privacy when building context from messages that still have their entities. */
        @JvmStatic
        fun redactTranslationContext(query: String?, entities: ArrayList<TLRPC.MessageEntity>?): String? {
            if (query == null || !NaConfig.skipLinksWhenTranslating.Bool()) return query
            return LinkSafeTranslation.redactLinks(query, LinkSafeEntities.privateValues(query, entities.orEmpty()))
        }

        /** Freeze a draft for rich-input retries and compare message spans before replacing it. */
        @JvmStatic
        fun snapshotInputTranslation(query: CharSequence): InputTranslationSnapshot =
            TranslationInput.snapshotDraft(query, NaConfig.skipLinksWhenTranslating.Bool())

        /** Expand a selected range to whole links before taking a subsequence; unchanged when off. */
        @JvmStatic
        fun getInputTranslationRange(query: CharSequence, start: Int, end: Int): IntArray {
            val left = minOf(start, end).coerceIn(0, query.length)
            val right = maxOf(start, end).coerceIn(left, query.length)
            if (!NaConfig.skipLinksWhenTranslating.Bool() || left == right) return intArrayOf(left, right)
            val range = TranslationInput.expandSelection(query, left, right)
            return intArrayOf(range.first, range.second)
        }

        /**
         * Manual input translation that retains the editor's link and formatting spans when skipping
         * links is enabled. Callers must pass the selected CharSequence before converting it to String
         * and insert the returned CharSequence, not translation.toString(). This never sends a message.
         */
        @JvmStatic
        fun translateInput(
            to: Locale,
            query: CharSequence,
            context: String?,
            provider: Int,
            translateCallBack: TranslateInputCallBack
        ) {
            // Capture spans on the calling (UI) thread, before the editable can change. A span we
            // cannot safely restore must fail through the callback, not crash or flatten the draft.
            val snapshot: TranslationInput.Snapshot?
            val original: String
            val safeContext: String?
            try {
                val skipLinks = NaConfig.skipLinksWhenTranslating.Bool()
                snapshot = if (skipLinks) TranslationInput.snapshot(query) else null
                original = query.toString()
                safeContext = if (skipLinks) {
                    LinkSafeTranslation.redactLinks(context, snapshot?.privateValues.orEmpty())
                } else {
                    context
                }
            } catch (error: Exception) {
                AndroidUtilities.runOnUIThread {
                    translateCallBack.onFailed(
                        error is UnsupportedOperationException,
                        error.message ?: error.javaClass.simpleName
                    )
                }
                return
            }
            AppScope.io.launch {
                runCatching {
                    val effectiveProvider = provider.takeIf { it != 0 } ?: NekoConfig.translationProvider.Int()
                    val result = LLMTranslator.withTranslationContext(safeContext) {
                        if (snapshot != null) {
                            snapshot.translate { part ->
                                translateBase(to, part, ArrayList(), effectiveProvider).text
                            }
                        } else {
                            val translated = translateBase(to, original, ArrayList(), effectiveProvider).text
                            TranslationInput.Result { translated }
                        }
                    }
                    AndroidUtilities.runOnUIThread {
                        val translation = try {
                            result.toCharSequence()
                        } catch (error: Exception) {
                            translateCallBack.onFailed(
                                error is UnsupportedOperationException,
                                error.message ?: error.javaClass.simpleName
                            )
                            return@runOnUIThread
                        }
                        translateCallBack.onSuccess(translation)
                    }
                }.onFailure {
                    AndroidUtilities.runOnUIThread {
                        translateCallBack.onFailed(
                            it is UnsupportedOperationException,
                            it.message ?: it.javaClass.simpleName
                        )
                    }
                }
            }
        }

        @JvmStatic
        fun translatePoll(
            to: Locale = NekoConfig.translateToLang.String()?.code2Locale
                ?: LocaleController.getInstance().currentLocale,
            query: TranslateController.PollText,
            translateCallBack: TranslateCallBack3
        ) {
            AppScope.io.launch {
                runCatching {
                    val effectiveProvider = getBulkTranslateProvider(NekoConfig.translationProvider.Int())
                    var translatedPoll = TranslateController.PollText()
                    if (query.question != null) {
                        translatedPoll.question = translateBase(
                            to, query.question.text, ArrayList(), effectiveProvider
                        )
                    }
                    for (answer in query.answers) {
                        var translatedAnswer = TLRPC.TL_pollAnswer()
                        translatedAnswer.text = translateBase(
                            to, answer.text.text, ArrayList(), effectiveProvider
                        )
                        translatedAnswer.option = answer.option
                        translatedPoll.answers.add(translatedAnswer)
                    }
                    if (query.solution != null) {
                        translatedPoll.solution = translateBase(
                            to, query.solution.text, ArrayList(), effectiveProvider
                        )
                    }

                    AndroidUtilities.runOnUIThread { translateCallBack.onSuccess(translatedPoll) }
                }.onFailure {
                    AndroidUtilities.runOnUIThread {
                        translateCallBack.onFailed(
                            it is UnsupportedOperationException,
                            it.message ?: it.javaClass.simpleName
                        )
                    }
                }
            }
        }

        @Throws(Exception::class)
        suspend fun translateArticle(query: String) = translateArticle(
            NekoConfig.translateToLang.String()?.code2Locale
                ?: LocaleController.getInstance().currentLocale, query
        )

        @Throws(Exception::class)
        suspend fun translateArticle(to: Locale, query: String): String {
            val provider = if (NaConfig.enableSeparateArticleTranslator.Bool()) {
                NaConfig.articleTranslationProvider.Int()
            } else {
                NekoConfig.translationProvider.Int()
            }
            val result: TLRPC.TL_textWithEntities = translateBase(
                to,
                query,
                ArrayList(),
                getBulkTranslateProvider(provider)
            )
            return result.text.toString()
        }

        private fun getBulkTranslateProvider(provider: Int): Int {
            return when (provider) {
                providerDeepL -> providerGoogle
                else -> provider
            }
        }

        @Throws(Exception::class)
        private suspend fun translateBase(
            to: Locale, query: String, entities: ArrayList<TLRPC.MessageEntity>, provider: Int
        ): TLRPC.TL_textWithEntities {
            var language = to.language
            var country = to.country

            if (language == "in") language = "id"
            if (country.lowercase() == "duang") country = "CN"

            when (provider) {
                providerDeepL -> language = language.uppercase()
                providerMicrosoft, providerRealMicrosoft, providerGoogle -> if (language == "zh") {
                    val countryUpperCase = country.uppercase()
                    if (countryUpperCase == "CN" || countryUpperCase == "DUANG") {
                        language =
                            if (provider == providerMicrosoft || provider == providerRealMicrosoft) "zh-Hans" else "zh-CN"
                    } else if (countryUpperCase == "TW" || countryUpperCase == "HK") {
                        language =
                            if (provider == providerMicrosoft || provider == providerRealMicrosoft) "zh-HanT" else "zh-TW"
                    }
                }

                providerTelegram -> language =
                    TelegramAPITranslator.convertLanguageCode(language, country)
            }
            val translator = when (provider) {
                providerGoogle -> GoogleAppTranslator
                providerYandex -> YandexTranslator
                providerLingo -> LingoTranslator
                providerMicrosoft -> MicrosoftTranslator
                providerRealMicrosoft -> RealMicrosoftTranslator
                providerDeepL -> DeepLTranslator
                providerTelegram -> TelegramAPITranslator
                providerTranSmart -> TranSmartTranslator
                providerLLMTranslator -> LLMTranslator
                else -> throw IllegalArgumentException()
            }

            // Keep the disabled path byte-for-byte compatible with the previous provider request.
            if (!NaConfig.skipLinksWhenTranslating.Bool()) {
                return translator.doTranslate("auto", language, query, entities)
            }
            return LinkSafeEntities.translate(
                query,
                entities,
                translatePart = { part -> translator.doTranslate("auto", language, part, ArrayList()).text },
                translateOriginal = { translator.doTranslate("auto", language, query, entities) }
            )
        }

        private val availableLocaleList: Array<Locale> = Locale.getAvailableLocales().also {
            Arrays.sort(it, Comparator.comparing(Locale::toString))
        }

        private val firstLevelTargetLanguageCodes = listOf("ja")

        data class ProviderInfo(val providerConstant: Int, val nameResId: Int) {
            companion object {
                val PROVIDERS = arrayOf(
                    ProviderInfo(providerGoogle, R.string.ProviderGoogleTranslate),
                    ProviderInfo(providerYandex, R.string.ProviderYandexTranslate),
                    ProviderInfo(providerLingo, R.string.ProviderLingocloud),
                    ProviderInfo(providerMicrosoft, R.string.ProviderMicrosoftTranslator),
                    ProviderInfo(providerRealMicrosoft, R.string.ProviderRealMicrosoftTranslator),
                    ProviderInfo(providerDeepL, R.string.ProviderDeepLTranslate),
                    ProviderInfo(providerTelegram, R.string.ProviderTelegramAPI),
                    ProviderInfo(providerTranSmart, R.string.ProviderTranSmartTranslate),
                    ProviderInfo(providerLLMTranslator, R.string.ProviderLLMTranslator),
                )
            }
        }

        @JvmStatic
        @JvmOverloads
        fun showTargetLangSelect(
            anchor: View, input: Boolean = false, full: Boolean = false, callback: (Locale) -> Unit
        ) {
            val context = anchor.context

            val locales: MutableList<Locale> = availableLocaleList.filter { it.variant.isBlank() }.toMutableList()

            val firstLocale = if (!input) {
                LocaleController.getInstance().currentLocale
            } else {
                Locale.ENGLISH
            }

            locales.remove(firstLocale)
            locales.add(0, firstLocale)

            val preferredLocales = NaConfig.preferredTranslateTargetLangList.mapNotNull { lang ->
                try {
                    lang.code2Locale
                } catch (e: Exception) {
                    null
                }
            }

            if (preferredLocales.isNotEmpty()) {
                locales.removeAll(preferredLocales.toSet())
                locales.addAll(1, preferredLocales)
            }

            val firstLevelLocales = if (full) {
                emptyList()
            } else {
                firstLevelTargetLanguageCodes.map { it.code2Locale }
                    .filter { it != firstLocale && it !in preferredLocales }
            }

            if (firstLevelLocales.isNotEmpty()) {
                locales.removeAll(firstLevelLocales.toSet())
                locales.addAll(firstLevelLocales)
            }

            val currLocale = LocaleController.getInstance().currentLocale
            val currentLang = if (input) {
                getInputTranslateLangForChat(ChatsHelper.getChatId())
            } else {
                NekoConfig.translateToLang.String() ?: ""
            }

            val builder = AlertDialog.Builder(context)
            builder.setTitle(getString(R.string.Language))

            val linearLayout = android.widget.LinearLayout(context)
            linearLayout.orientation = android.widget.LinearLayout.VERTICAL
            builder.setView(linearLayout)

            for (i in locales.indices) {
                val name = if (i == 0) {
                    getString(R.string.Default) + " ( " + locales[i].getDisplayName(currLocale) + " )"
                } else if (i <= preferredLocales.size) {
                    "\u2B50 " + locales[i].getDisplayName(currLocale)
                } else {
                    locales[i].getDisplayName(currLocale)
                }
                val isChecked = (i == 0 && currentLang.isEmpty()) || locales[i].toLanguageTag() == currentLang
                val cell = org.telegram.ui.Cells.RadioColorCell(context)
                cell.setPadding(AndroidUtilities.dp(4f), 0, AndroidUtilities.dp(4f), 0)
                cell.setTag(i)
                cell.setCheckColor(
                    org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_radioBackground),
                    org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_dialogRadioBackgroundChecked)
                )
                cell.setTextAndValue(name, isChecked)
                cell.background = org.telegram.ui.ActionBar.Theme.createSelectorDrawable(
                    org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_listSelector), 2
                )
                cell.setOnClickListener {
                    val index = it.tag as Int
                    callback(locales[index])
                    builder.dismissRunnable.run()
                }
                linearLayout.addView(cell)
            }

            builder.setNegativeButton(getString(R.string.Cancel), null)
            builder.show()
        }

        @JvmStatic
        fun showProviderSelect(anchor: View, callback: (Int) -> Unit) {
            showProviderSelect(anchor, NekoConfig.translationProvider.Int(), ProviderInfo.PROVIDERS.toList(), callback)
        }

        @JvmStatic
        fun showProviderSelect(anchor: View, currentProvider: Int, providers: List<ProviderInfo>, callback: (Int) -> Unit) {
            val context = anchor.context

            val builder = AlertDialog.Builder(context)
            builder.setTitle(getString(R.string.TranslationProvider))

            val linearLayout = android.widget.LinearLayout(context).apply {
                orientation = android.widget.LinearLayout.VERTICAL
            }
            builder.setView(linearLayout)

            for (i in providers.indices) {
                val cell = org.telegram.ui.Cells.RadioColorCell(context)
                cell.setPadding(AndroidUtilities.dp(4f), 0, AndroidUtilities.dp(4f), 0)
                cell.setTag(i)
                cell.setCheckColor(
                    org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_radioBackground),
                    org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_dialogRadioBackgroundChecked)
                )
                cell.setTextAndValue(getString(providers[i].nameResId), providers[i].providerConstant == currentProvider)
                cell.background = org.telegram.ui.ActionBar.Theme.createSelectorDrawable(
                    org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_listSelector), 2
                )
                cell.setOnClickListener {
                    val index = it.tag as Int
                    callback(providers[index].providerConstant)
                    builder.dismissRunnable.run()
                }
                linearLayout.addView(cell)
            }

            builder.setNegativeButton(getString(R.string.Cancel), null)
            builder.show()
        }

        interface TranslateCallBack {
            fun onSuccess(translation: String)
            fun onFailed(unsupported: Boolean, message: String)
        }

        interface TranslateCallBack2 {
            fun onSuccess(finalText: TLRPC.TL_textWithEntities)
            fun onFailed(unsupported: Boolean, message: String)
        }

        interface TranslateCallBack3 {
            fun onSuccess(pollText: TranslateController.PollText)
            fun onFailed(unsupported: Boolean, message: String)
        }

        interface TranslateInputCallBack {
            fun onSuccess(translation: CharSequence)
            fun onFailed(unsupported: Boolean, message: String)
        }
    }

    suspend fun Call.await(): Response {
        return suspendCancellableCoroutine { continuation ->
            enqueue(object : Callback {
                override fun onResponse(call: Call, response: Response) {
                    continuation.resume(response)
                }

                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isCancelled) return
                    continuation.resumeWithException(e)
                }
            })

            continuation.invokeOnCancellation {
                try {
                    cancel()
                } catch (_: Throwable) {
                    // ignore cancel exception
                }
            }
        }
    }
}
