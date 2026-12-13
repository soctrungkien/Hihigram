/*

  This is the source code of exteraGram for Android.

  We do not and cannot prevent the use of our code,
  but be respectful and credit the original author.

  Copyright @exteraGram, 2022-2026

  Licensed under the GNU GPL v. 3 or later, with the additional terms
  in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.icons

import android.util.Log
import androidx.core.graphics.drawable.IconCompat
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.R
import xyz.nextalone.nagram.NaConfig

/**
 * Bridge between the ported exteraGram icon APIs and the static icon packs that
 * are already bundled in this fork (Solar / Remix drawables from NagramXF).
 *
 * <p>Upstream exteraGram has a dynamic pack format (IconPack/IconPackStorage/pickers).
 * That module is not part of this port; instead the packaged drawables are exposed
 * through the same API so the pill icon picker and update notifier keep working and
 * follow the "Icon replacements" setting.
 */
object IconManager {

    private const val TAG = "IconManager"
    private val cache = HashMap<String, MutableMap<String, Int>>()

    @JvmStatic
    fun getNotificationIcon(): IconCompat =
        IconCompat.createWithResource(ApplicationLoader.applicationContext, resolveNotificationIcon())

    @JvmStatic
    fun getNotificationSystemIcon() = getNotificationIcon().toIcon(ApplicationLoader.applicationContext)

    /** Drawable resource name -> resource id for the currently selected icon pack. */
    @JvmStatic
    fun getSystemIcons(): Map<String, Int> {
        val pack = currentPack()
        if (pack == 0) return emptyMap()
        val suffix = if (pack == 2) "_remix" else "_solar"
        cache[suffix]?.let { return it }
        val result = HashMap<String, Int>()
        try {
            for (field in R.drawable::class.java.fields) {
                val name = field.name
                if (name.endsWith(suffix)) {
                    result[name] = field.getInt(null)
                }
            }
        } catch (e: Throwable) {
            Log.w(TAG, "Cannot enumerate icon pack drawables", e)
        }
        cache[suffix] = result
        return result
    }

    /** Map a stock drawable to its icon-pack variant when one exists. */
    @JvmStatic
    fun getIcon(resId: Int): Int {
        val pack = currentPack()
        if (pack == 0) return resId
        return try {
            val name = ApplicationLoader.applicationContext.resources.getResourceEntryName(resId)
            getSystemIcons()[name + if (pack == 2) "_remix" else "_solar"] ?: resId
        } catch (e: Throwable) {
            resId
        }
    }

    @Synchronized
    fun initialize(update: Boolean = false) {
        if (update) cache.clear()
    }

    private fun currentPack(): Int = try {
        NaConfig.iconReplacements.Int()
    } catch (e: Throwable) {
        1
    }

    private fun resolveNotificationIcon(): Int {
        val pack = currentPack()
        if (pack == 0) return R.drawable.notification
        val suffix = if (pack == 2) "_remix" else "_solar"
        return getSystemIcons()["notifications_on$suffix"] ?: R.drawable.notification
    }
}
