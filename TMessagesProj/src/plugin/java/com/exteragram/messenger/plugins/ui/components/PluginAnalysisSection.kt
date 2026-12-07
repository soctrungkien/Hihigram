/*
 * Installation threat/capability presentation, reusing the exteraGram analyzer model.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.exteragram.messenger.plugins.ui.components

import android.content.Context
import android.graphics.PorterDuff
import android.view.Gravity
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.exteragram.messenger.plugins.PluginStrings
import com.exteragram.messenger.plugins.analyzer.AnalysisCatalog
import com.exteragram.messenger.plugins.analyzer.AnalyzerReport
import com.exteragram.messenger.plugins.analyzer.LocalPluginHeuristics
import com.exteragram.messenger.plugins.analyzer.PluginAnalyzer
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.LayoutHelper

/** No permission or safety verdict: these are static indicators in the selected file. */
class PluginAnalysisSection(context: Context, private val provider: Theme.ResourcesProvider?) : LinearLayout(context) {
    private val panel = AyuStyleAnalysisPanel(context)
    private var content: LinearLayout = panel.mainPage

    init {
        orientation = VERTICAL
        setPadding(dp(16), dp(16), dp(16), dp(16))
        background = Theme.createRoundRectDrawable(dp(16), color(Theme.key_windowBackgroundWhite))
        addView(panel, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT))
        showLoading()
    }

    fun showLoading() {
        panel.reset()
        content = panel.mainPage
        panel.mainPage.removeAllViews()
        panel.detailPage.removeAllViews()
        heading(PluginStrings.get(R.string.HihigramPluginAnalysisTitle))
        paragraph(PluginStrings.get(R.string.HihigramPluginAnalysisLoading))
    }

    fun showResult(result: PluginAnalyzer.Result, integrityMatches: Boolean, retry: Runnable) =
        showResult(result, integrityMatches, true, retry)

    fun showResult(result: PluginAnalyzer.Result, integrityMatches: Boolean, metadataMatches: Boolean, retry: Runnable) {
        panel.reset()
        content = panel.mainPage
        panel.mainPage.removeAllViews()
        panel.detailPage.removeAllViews()

        // Main page: title, severity, short summary and the row that opens the detail page.
        heading(PluginStrings.get(R.string.HihigramPluginAnalysisTitle))
        if (!integrityMatches && result.sha256 != null) {
            paragraph(PluginStrings.get(R.string.HihigramPluginIntegrityMismatch), Theme.key_text_RedRegular)
        } else if (result.snapshot == null && result.status != PluginAnalyzer.STATUS_TOO_LARGE) {
            paragraph(PluginStrings.get(R.string.HihigramPluginAnalysisNoSnapshot), Theme.key_text_RedRegular)
        }
        if (!metadataMatches && result.snapshot != null) {
            paragraph(PluginStrings.get(R.string.HihigramPluginMetadataMismatch), Theme.key_text_RedRegular)
        }
        val report = result.report
        val local = report?.version == LocalPluginHeuristics.VERSION
        if (result.status != PluginAnalyzer.STATUS_DONE || report == null) {
            paragraph(PluginStrings.get(when (result.status) {
                PluginAnalyzer.STATUS_TIMEOUT -> R.string.HihigramPluginAnalysisTimeout
                PluginAnalyzer.STATUS_TOO_LARGE -> R.string.HihigramPluginAnalysisTooLarge
                PluginAnalyzer.STATUS_MEMORY -> R.string.HihigramPluginAnalysisMemory
                PluginAnalyzer.STATUS_UNAVAILABLE -> R.string.HihigramPluginAnalysisUnavailable
                else -> R.string.HihigramPluginAnalysisFailed
            }), Theme.key_text_RedRegular)
        }
        if (local) {
            paragraph(PluginStrings.get(R.string.HihigramPluginAnalysisHeuristic), Theme.key_windowBackgroundWhiteBlueText)
        } else if (report != null) {
            paragraph(PluginStrings.get(R.string.HihigramPluginAnalysisStatic))
        } else if (result.snapshot != null) {
            paragraph(PluginStrings.get(R.string.HihigramPluginAnalysisUnsupported))
        }
        val maximumSeverity = report?.let {
            maxOf(it.maxSeverity, it.statements.maxOfOrNull { statement -> statement.severity }
                ?: AnalyzerReport.SEVERITY_NONE)
        } ?: AnalyzerReport.SEVERITY_NONE
        chip(maximumSeverity)?.let {
            panel.mainPage.addView(it, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 0f, 0f, 0f, 8f))
        }

        val openDetails = action(PluginStrings.get(R.string.HihigramPluginAnalysisShowDetails)) { panel.openDetail() }
        openDetails.typeface = AndroidUtilities.bold()
        openDetails.setTextColor(color(Theme.key_windowBackgroundWhiteBlueText))
        openDetails.setCompoundDrawablesWithIntrinsicBounds(0, 0, R.drawable.msg_arrowright, 0)
        openDetails.compoundDrawables[2]?.mutate()?.setColorFilter(color(Theme.key_windowBackgroundWhiteBlueText), PorterDuff.Mode.SRC_IN)
        openDetails.compoundDrawablePadding = dp(6)
        openDetails.contentDescription = openDetails.text
        panel.mainPage.addView(openDetails, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT))

        // Detail page: the full report, limits, checksum and retry row.
        content = panel.detailPage
        val closeDetails = action(PluginStrings.get(R.string.HihigramPluginAnalysisHideDetails)) { panel.closeDetail() }
        closeDetails.typeface = AndroidUtilities.bold()
        closeDetails.setTextColor(color(Theme.key_windowBackgroundWhiteBlueText))
        closeDetails.setCompoundDrawablesWithIntrinsicBounds(R.drawable.msg_arrow_back, 0, 0, 0)
        closeDetails.compoundDrawables[0]?.mutate()?.setColorFilter(color(Theme.key_windowBackgroundWhiteBlueText), PorterDuff.Mode.SRC_IN)
        closeDetails.compoundDrawablePadding = dp(6)
        panel.detailPage.addView(closeDetails, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT))

        val required = listOf(AnalysisCatalog.Category.APP, AnalysisCatalog.Category.CODE,
            AnalysisCatalog.Category.MESSAGES, AnalysisCatalog.Category.NETWORK, AnalysisCatalog.Category.FILES,
            AnalysisCatalog.Category.DEVICE)
        if (report == null) {
            for (category in required) {
                categoryHeader(category)
                paragraph(PluginStrings.get(R.string.HihigramPluginAnalysisCategoryUnavailable))
            }
        } else {
            if (report.statements.isEmpty()) {
                // Deliberately neutral: absence of known patterns does not mean low risk.
                paragraph(PluginStrings.get(R.string.HihigramPluginAnalysisNoIndicators))
            }
            val ordered = required + listOf(AnalysisCatalog.Category.ACCOUNT, AnalysisCatalog.Category.STEALTH,
                AnalysisCatalog.Category.PACKAGES, AnalysisCatalog.Category.OTHER)
            var shown = 0
            for (category in ordered) {
                val statements = report.statements.filter { report.catalog.category(it) == category }
                if (statements.isEmpty() && category !in required) continue
                categoryHeader(category, statements.maxOfOrNull { it.severity })
                if (statements.isEmpty()) {
                    paragraph(PluginStrings.get(R.string.HihigramPluginAnalysisCategoryEmpty))
                }
                for (statement in statements) {
                    if (++shown > MAX_ROWS) continue
                    val name = report.catalog.name(statement).take(MAX_TEXT)
                    val row = action("${severityName(statement.severity)} · $name") {
                        showDetails(report, statement, local)
                    }
                    row.contentDescription = PluginStrings.format(R.string.HihigramPluginAnalysisDetails, row.text)
                    row.setPadding(dp(4), dp(8), dp(4), dp(8))
                    row.background = Theme.createSelectorDrawable(color(Theme.key_listSelector), 1, dp(8))
                    content.addView(row, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT))
                }
            }
            if (shown > MAX_ROWS) paragraph(PluginStrings.get(R.string.HihigramPluginAnalysisTruncated))
            if (!local && report.limits.isNotEmpty()) {
                paragraph(PluginStrings.get(R.string.HihigramPluginAnalysisIncomplete), Theme.key_text_RedRegular)
                for (limit in report.catalog.limits(report)) {
                    paragraph("${limit.title}: ${limit.subtitle}")
                }
            }
            result.diff?.takeUnless { it.isEmpty }?.let {
                paragraph(PluginStrings.get(R.string.HihigramPluginAnalysisChanged), Theme.key_text_RedRegular)
            }
        }
        if (result.diffUnavailable) paragraph(PluginStrings.get(R.string.HihigramPluginAnalysisNoComparison))
        paragraph(PluginStrings.get(if (local) R.string.HihigramPluginHeuristicLimits else R.string.HihigramPluginStaticLimits))
        result.sha256?.let { hash ->
            content.addView(label("SHA-256\n$hash", 12f).apply { setTextIsSelectable(true) },
                LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0f, 10f, 0f, 0f))
        }

        val retryLabel = action(PluginStrings.get(R.string.HihigramPluginAnalysisRetry)) { retry.run() }.apply {
            typeface = AndroidUtilities.bold()
            setTextColor(color(Theme.key_windowBackgroundWhiteBlueText))
        }
        panel.detailPage.addView(retryLabel, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT))
    }

    private fun showDetails(report: AnalyzerReport, statement: AnalyzerReport.Statement, local: Boolean) {
        val description = buildList {
            add("${severityName(statement.severity)} · ${categoryName(report.catalog.category(statement))}")
            report.catalog.description(statement)?.takeIf { it.isNotBlank() }?.let { add(it.take(MAX_TEXT)) }
            addAll(report.catalog.notes(statement).take(8).map { it.take(MAX_TEXT) })
            addAll(report.catalog.values(report, statement).take(8).map { it.take(240) })
            val evidence = report.findingsOf(statement).flatMap { it.evidence }.filter { it.line > 0 }
                .distinctBy { it.artifact to it.line }.take(8)
            if (evidence.isEmpty()) add(PluginStrings.get(R.string.HihigramPluginAnalysisNoEvidence))
            for (item in evidence) {
                val artifact = report.artifacts[item.artifact]?.name?.take(160)
                add(if (artifact.isNullOrBlank()) PluginStrings.format(R.string.HihigramPluginAnalysisLine, item.line)
                    else PluginStrings.format(R.string.HihigramPluginAnalysisArtifactLine, artifact, item.line))
            }
            add(PluginStrings.get(if (local) R.string.HihigramPluginHeuristicLimits else R.string.HihigramPluginStaticLimits))
        }.joinToString("\n\n")
        AlertDialog.Builder(context, provider)
            .setTitle(report.catalog.name(statement).take(MAX_TEXT))
            .setMessage(description)
            .setPositiveButton(org.telegram.messenger.LocaleController.getString(R.string.OK), null)
            .show()
    }

    private fun action(text: String, clicked: () -> Unit) = object : TextView(context) {
        override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
            super.onInitializeAccessibilityNodeInfo(info)
            info.className = "android.widget.Button"
        }
    }.apply {
        this.text = text
        textSize = 14f
        typeface = AndroidUtilities.regular()
        setTextColor(color(Theme.key_windowBackgroundWhiteBlackText))
        minHeight = dp(48)
        gravity = Gravity.CENTER_VERTICAL
        isFocusable = true
        setOnClickListener { clicked() }
    }

    private fun categoryHeader(category: AnalysisCatalog.Category, severity: Int? = null) {
        val header = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        header.addView(ImageView(context).apply {
            setImageResource(category.iconRes)
            setColorFilter(color(Theme.key_windowBackgroundWhiteGrayIcon))
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, LayoutHelper.createLinear(20, 20, 0f, 0f, 8f, 0f))
        header.addView(label(categoryName(category), 15f, true), LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f))
        severity?.let { chip(it)?.let { badge -> header.addView(badge) } }
        content.addView(header, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0f, 12f, 0f, 4f))
    }

    private fun heading(text: String) = content.addView(label(text, 17f, true), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0f, 0f, 0f, 8f))

    private fun paragraph(text: String, key: Int = Theme.key_windowBackgroundWhiteGrayText) {
        content.addView(label(text, 13f).apply { setTextColor(color(key)) },
            LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0f, 0f, 0f, 8f))
    }

    private fun label(value: String, size: Float, bold: Boolean = false) = TextView(context).apply {
        text = value
        textSize = size
        setTextColor(color(Theme.key_windowBackgroundWhiteBlackText))
        typeface = if (bold) AndroidUtilities.bold() else AndroidUtilities.regular()
    }

    private fun chip(severity: Int): TextView? {
        if (severity < AnalyzerReport.SEVERITY_INFO) return null
        val tone = color(when (severity) {
            AnalyzerReport.SEVERITY_INFO -> Theme.key_windowBackgroundWhiteBlueText
            AnalyzerReport.SEVERITY_CAUTION -> Theme.key_avatar_nameInMessageOrange
            else -> Theme.key_text_RedRegular
        })
        return label(severityName(severity), 12f, true).apply {
            setTextColor(tone)
            setPadding(dp(10), dp(5), dp(10), dp(5))
            background = Theme.createRoundRectDrawable(dp(12), AndroidUtilities.multiplyAlphaComponent(tone, 0.1f))
        }
    }

    private fun severityName(severity: Int) = PluginStrings.get(when (severity) {
        AnalyzerReport.SEVERITY_CRITICAL -> R.string.HihigramPluginSeverityCritical
        AnalyzerReport.SEVERITY_DANGER -> R.string.HihigramPluginSeverityDanger
        AnalyzerReport.SEVERITY_CAUTION -> R.string.HihigramPluginSeverityCaution
        AnalyzerReport.SEVERITY_INFO -> R.string.HihigramPluginSeverityInfo
        else -> R.string.HihigramPluginSeverityUnknown
    })

    private fun categoryName(category: AnalysisCatalog.Category) = PluginStrings.get(when (category) {
        AnalysisCatalog.Category.APP -> R.string.HihigramPluginCategoryApp
        AnalysisCatalog.Category.CODE -> R.string.HihigramPluginCategoryCode
        AnalysisCatalog.Category.MESSAGES -> R.string.HihigramPluginCategoryMessages
        AnalysisCatalog.Category.NETWORK -> R.string.HihigramPluginCategoryNetwork
        AnalysisCatalog.Category.FILES -> R.string.HihigramPluginCategoryFiles
        AnalysisCatalog.Category.DEVICE -> R.string.HihigramPluginCategoryDevice
        AnalysisCatalog.Category.ACCOUNT -> R.string.HihigramPluginCategoryAccount
        AnalysisCatalog.Category.STEALTH -> R.string.HihigramPluginCategoryStealth
        AnalysisCatalog.Category.PACKAGES -> R.string.HihigramPluginCategoryPackages
        else -> R.string.HihigramPluginCategoryOther
    })

    private fun dp(value: Int) = AndroidUtilities.dp(value.toFloat())
    private fun color(key: Int) = Theme.getColor(key, provider)

    companion object {
        private const val MAX_ROWS = 60
        private const val MAX_TEXT = 1200
    }
}
