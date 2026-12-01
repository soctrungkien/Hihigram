/**
 * Minimal stub of Cherrygram FirebaseAnalyticsHelper for Hihigram compile.
 * Full Cherrygram analytics stack is not ported.
 */
package uz.unnarsx.cherrygram.core.firebase

import android.content.Context
import android.os.Bundle

object FirebaseAnalyticsHelper {

    fun init(context: Context) {
        // no-op
    }

    fun onPrivacyConfigChanged(isEnabled: Boolean) {
        // no-op
    }

    fun trackEventWithEmptyBundle(eventName: String) {
        trackEvent(eventName, Bundle.EMPTY)
    }

    fun trackEvent(eventName: String, bundle: Bundle) {
        // no-op
    }
}
