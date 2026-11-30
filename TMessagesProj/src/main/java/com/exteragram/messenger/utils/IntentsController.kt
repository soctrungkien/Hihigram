/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.utils

import android.content.Intent

/**
 * Minimal stand-in for the upstream deep-link IntentsController.
 *
 * <p>The workspace already has {@code com.exteragram.messenger.plugins.IntentsController}
 * for plugin file-open hooks. This wrapper keeps the deeplink constants and
 * entry point used by the ported plugin catalog code without pulling in the
 * unsupported settings/supporter/file-handler dependencies.
 */
object IntentsController {
    const val SAFE_MODE_INTENT: String = "com.exteragram.plugins.safemode"
    const val PLUGIN_REPOSITORY_LINK: String = "exteraPluginRepo"
    const val PLUGIN_REPOSITORY_QUERY_KEY: String = "c"
    const val PLUGIN_REPOSITORY_GIT_QUERY_KEY: String = "git"

    fun handleIntent(intent: Intent): Boolean = false
}
