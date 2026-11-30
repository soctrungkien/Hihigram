/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.icons

import androidx.core.graphics.drawable.IconCompat
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.R

/**
 * Minimal stand-in for the exteraGram icon-pack manager.
 *
 * <p>The upstream class pulls in the whole icons module (IconPack,
 * IconPackStorage, BaseIconPacks, IconPackProvider, pickers, etc.), which is
 * not part of this port. Only the APIs used by ported code are provided:
 * the notification icon and the system-icon map.
 */
object IconManager {

    @JvmStatic
    fun getNotificationIcon(): IconCompat =
        IconCompat.createWithResource(ApplicationLoader.applicationContext, R.drawable.notification)

    @JvmStatic
    fun getNotificationSystemIcon() = getNotificationIcon().toIcon(ApplicationLoader.applicationContext)

    fun getSystemIcons(): Map<String, Int> = emptyMap()

    fun getIcon(resId: Int): Int = resId

    @Synchronized
    fun initialize(update: Boolean = false) {
        // Icon packs are not supported in this port.
    }
}
