/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.config

import android.content.Context
import org.telegram.messenger.ApplicationLoader
import kotlin.reflect.KProperty

/**
 * Minimal preference delegates for [com.exteragram.messenger.debug.DebugConfig].
 *
 * <p>The upstream implementation depends on the full ExteraConfig preference
 * registry and on PreferencesUtils.BackupItem; this stand-in stores values in
 * a dedicated SharedPreferences file instead.
 */
private val debugPreferences by lazy {
    ApplicationLoader.applicationContext.getSharedPreferences("extera_debug_config", Context.MODE_PRIVATE)
}

abstract class BasePref<T>(private val defaultValue: T) {
    operator fun getValue(thisRef: Any?, property: KProperty<*>): T = fetch(keyOf(property), defaultValue)

    operator fun setValue(thisRef: Any?, property: KProperty<*>, value: T) = save(keyOf(property), value)

    private fun keyOf(property: KProperty<*>) = property.name

    protected abstract fun fetch(key: String, default: T): T
    protected abstract fun save(key: String, value: T)
}

class BooleanPref(def: Boolean, backupKey: String? = null) : BasePref<Boolean>(def) {
    override fun fetch(key: String, default: Boolean) = try {
        debugPreferences.getBoolean(key, default)
    } catch (_: Exception) {
        default
    }

    override fun save(key: String, value: Boolean) {
        debugPreferences.edit().putBoolean(key, value).apply()
    }
}

class IntegerPref(def: Int, backupKey: String? = null) : BasePref<Int>(def) {
    override fun fetch(key: String, default: Int) = try {
        debugPreferences.getInt(key, default)
    } catch (_: Exception) {
        default
    }

    override fun save(key: String, value: Int) {
        debugPreferences.edit().putInt(key, value).apply()
    }
}
