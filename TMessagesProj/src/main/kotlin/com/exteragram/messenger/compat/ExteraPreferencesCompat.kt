/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

@file:JvmName("ExteraPreferencesCompat")

package com.exteragram.messenger.compat

import android.graphics.drawable.GradientDrawable
import android.view.View
import androidx.core.graphics.ColorUtils
import com.exteragram.messenger.preferences.BasePreferencesActivity
import com.exteragram.messenger.utils.ui.PopupUtils
import org.telegram.messenger.AndroidUtilities
import org.telegram.ui.Components.BulletinFactory
import org.telegram.messenger.LocaleController
import org.telegram.messenger.NotificationCenter
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.ActionBar
import org.telegram.ui.ActionBar.ActionBarMenuItem
import org.telegram.ui.Cells.CheckBoxCell
import org.telegram.ui.Cells.TextCell
import org.telegram.ui.Cells.TextCheckCell
import org.telegram.ui.Components.FilterTabsView
import org.telegram.ui.Components.ItemOptions
import org.telegram.ui.Components.UItem
import java.util.Collections
import java.util.HashSet

/**
 * Equivalents of the small BasePreferencesActivity/UItem conveniences that the
 * ported exteraGram screens use. Hihigram's [BasePreferencesActivity] is a thin
 * wrapper around UniversalFragment, and its UItem has no search/link-alias
 * metadata, so the features that do not exist here are represented by
 * chainable, behaviour-preserving shims.
 */

/** The upstream `UIUtil.createBottomFade(@ColorInt color)` helper. */
fun createBottomFade(color: Int): GradientDrawable = GradientDrawable(
    GradientDrawable.Orientation.TOP_BOTTOM,
    intArrayOf(
        ColorUtils.setAlphaComponent(color, 0),
        ColorUtils.setAlphaComponent(color, 60),
        color,
    ),
)

/**
 * exteraGram declares this in NotificationCenter. Some flavors do not carry the
 * constant yet, so resolve it reflectively; when it is present the real id is
 * used, otherwise observers simply register an unused id.
 */
val exportStateChangedNotificationId: Int by lazy {
    try {
        NotificationCenter::class.java.getField("exportStateChanged").getInt(null)
    } catch (ignored: Throwable) {
        -1
    }
}

/** Mirrors `BasePreferencesActivity.toggleBooleanSettingAndRefresh`. */
fun BasePreferencesActivity.toggleBooleanSettingAndRefresh(
    item: UItem,
    stateSetter: (Boolean) -> Unit,
) {
    val newValue = !item.checked
    stateSetter(newValue)
    item.setChecked(newValue)
    when (val view = listView.findViewByItemId(item.id)) {
        is CheckBoxCell -> view.setChecked(newValue, true)
        is TextCheckCell -> view.setChecked(newValue)
    }
    listView.adapter?.update(true)
}

/** Mirrors `BasePreferencesActivity.showListDialog` (the simple, radio-cell variant). */
fun BasePreferencesActivity.showListDialog(
    item: UItem,
    options: Array<out CharSequence>,
    title: String,
    currentValue: Int,
    onSelected: (Int) -> Unit,
) {
    val context = context ?: return
    val items = Array(options.size) { options[it] }
    PopupUtils.showDialog(items, null, title, currentValue, context, { which ->
        onSelected(which)
        val view = listView.findViewByItemId(item.id)
        if (view is TextCell) {
            view.setValue(items[which], true)
        }
        listView.adapter?.update(true)
    }, resourceProvider, true)
}

/** Mirrors the Enum overload of the upstream `uButton`. */
fun BasePreferencesActivity.uButton(
    enumEntry: Enum<*>,
    text: CharSequence,
    icon: Int = 0,
    value: CharSequence? = null,
    subtext: CharSequence? = null,
    searchable: Boolean = true,
    linkAlias: String? = null,
    red: Boolean = false,
    accent: Boolean = false,
): UItem = uButton(enumEntry.ordinal + 1, text, icon, value, subtext, searchable, linkAlias, red, accent)

/** Mirrors the id overload of the upstream `uButton`. */
fun BasePreferencesActivity.uButton(
    id: Int,
    text: CharSequence,
    icon: Int = 0,
    value: CharSequence? = null,
    subtext: CharSequence? = null,
    searchable: Boolean = true,
    linkAlias: String? = null,
    red: Boolean = false,
    accent: Boolean = false,
): UItem {
    val item = when {
        !subtext.isNullOrEmpty() -> UItem.asButton(id, text, subtext)
        !value.isNullOrEmpty() && icon != 0 -> UItem.asButton(id, icon, text, value)
        !value.isNullOrEmpty() -> UItem.asButton(id, text, value)
        icon != 0 -> UItem.asButton(id, icon, text)
        else -> UItem.asButton(id, text)
    }
    if (searchable) item.setSearchable(this)
    linkAlias?.let { item.setLinkAlias(it, this) }
    if (red) item.red()
    if (accent) item.accent()
    return item
}

/**
 * Upstream `UItem.asExteraExpandableSwitch`: the switch/collapse arrow is wired
 * directly to [switchClickCallback]. Hihigram's UniversalAdapter invokes
 * `clickCallback` for that arrow, so route the callback there.
 */
fun asExteraExpandableSwitch(
    id: Int,
    text: CharSequence,
    subText: CharSequence,
    switchClickCallback: View.OnClickListener,
): UItem = UItem.asExpandableSwitch(id, text, subText).setClickCallback(switchClickCallback)

/** Hihigram's UItem carries no search metadata; keep the fluent upstream API. */
fun UItem.setSearchable(activity: BasePreferencesActivity): UItem = this

/** Hihigram's UItem carries no link-alias metadata; keep the fluent upstream API. */
fun UItem.setLinkAlias(alias: String, activity: BasePreferencesActivity): UItem = this

/** Hihigram's ItemOptions always dismisses on outside movement; keep the fluent API. */
fun ItemOptions.setDismissOnMoveOutside(dismiss: Boolean): ItemOptions = this

/** Tracks aliases once per process, like the upstream `markAsNewFeature`. */
private val markedNewFeatures = Collections.synchronizedSet(HashSet<String>())

fun markAsNewFeature(alias: String): Boolean = markedNewFeatures.add(alias)

/** Upstream `LocaleUtils.applyNewSpan` maps to Telegram's TextCell helper here. */
fun CharSequence.applyNewSpan(): CharSequence = TextCell.applyNewSpan(this)

/** Hihigram's UItem has no shadow-only helper with a no-arg signature. */
fun UItem.Companion.asShadow(): UItem = UItem.asShadow("" as CharSequence)

/** Hihigram has no pinned-header mechanism in BasePreferencesActivity; keep the fluent API. */
fun BasePreferencesActivity.setPinnedHeaderVisible(visible: Boolean, animated: Boolean = false) {
    // no-op: pinned tabs are not available in this fork's preferences base.
}

/** Hihigram's ActionBarMenuItem opens the menu by default; keep the upstream fluent API. */
fun ActionBarMenuItem.setOpensMenuOnClick(enabled: Boolean): ActionBarMenuItem = this

/** Hihigram's ActionBar cannot host an ItemOptions overlay; show it via the fragment instead. */
fun ActionBar.showMenuOverlay(anchor: View, options: ItemOptions) {
    options.show()
}

/** FilterTabsView in Hihigram always fills available width; keep the fluent API. */
fun FilterTabsView.setFillWidth(fill: Boolean): FilterTabsView = this

/** Copies a repository link and shows the standard bulletin. */
fun BasePreferencesActivity.showShareLinkAlert(link: String, vararg actionLabels: Int) {
    if (AndroidUtilities.addToClipboard(link)) {
        BulletinFactory.of(this)
            .createCopyBulletin(LocaleController.getString(R.string.LinkCopied))
            .show()
    }
}
