package xyz.nextalone.nagram.helper

import androidx.core.content.edit
import com.google.gson.Gson
import org.telegram.messenger.UserConfig
import org.telegram.tgnet.TLRPC
import tw.nekomimi.nekogram.NekoConfig
import xyz.nextalone.nagram.NaConfig

// Kept compatible with the existing per-UID preference JSON.
data class LocalEmojiStatusData(
    var documentId: Long?, var until: Int?
)

object LocalPremiumStatusHelper {
    const val KEY_PREFIX = "useLocalEmojiStatusData_"

    private val lock = Any()
    private val dataMap = LinkedHashMap<Long, LocalEmojiStatusData?>()

    @JvmStatic
    fun getDocumentId(user: TLRPC.User?): Long? {
        if (!NekoConfig.localPremium.Bool() || user == null || user.premium || !isLocalUser(user.id)) {
            return null
        }
        val data = getActiveDataForUser(user.id) ?: return null
        HihigramEmojiStatusHelper.onOwnStatusDisplayed(user.id)
        return data.documentId
    }

    @JvmStatic
    fun isLocalUser(userId: Long): Boolean {
        if (userId <= 0) return false
        return (0 until UserConfig.MAX_ACCOUNT_COUNT).any {
            val config = UserConfig.getInstance(it)
            config.isClientActivated && config.getClientUserId() == userId
        }
    }

    private fun ownsUser(account: Int, userId: Long): Boolean {
        if (account !in 0 until UserConfig.MAX_ACCOUNT_COUNT || userId <= 0) return false
        val config = UserConfig.getInstance(account)
        return config.isClientActivated && config.getCurrentUser()?.id == userId &&
            config.getClientUserId() == userId
    }

    internal fun getActiveData(account: Int, userId: Long): LocalEmojiStatusData? {
        if (!ownsUser(account, userId)) return null
        return getActiveDataForUser(userId)
    }

    private fun getActiveDataForUser(userId: Long): LocalEmojiStatusData? {
        initForUser(userId)
        val data = synchronized(lock) { dataMap[userId]?.copy() } ?: return null
        if ((data.documentId ?: 0L) <= 0L) return null
        val until = data.until ?: 0
        if (until != 0 && until.toLong() <= System.currentTimeMillis() / 1000L) return null
        return data
    }

    @JvmStatic
    @JvmOverloads
    fun initForUser(userId: Long, force: Boolean = false) {
        if (!isLocalUser(userId)) return
        synchronized(lock) {
            if (!force && dataMap.containsKey(userId)) return
            try {
                val preferences = NaConfig.getPreferences()
                val userKey = KEY_PREFIX + userId
                var json = preferences.getString(userKey, null)
                // A legacy global selection has no owner in a multi-account install. Do not
                // silently copy it to every account, or resurrect an explicitly cleared value.
                if (!preferences.contains(userKey) &&
                    UserConfig.getLoggedInAccountIds().size == 1
                ) {
                    val legacy = NaConfig.useLocalEmojiStatusData.String()
                    if (legacy.isNotEmpty()) {
                        json = legacy
                        preferences.edit { putString(userKey, legacy) }
                        NaConfig.useLocalEmojiStatusData.setConfigString("")
                    }
                }
                dataMap[userId] = if (json.isNullOrEmpty()) null else {
                    Gson().fromJson(json, LocalEmojiStatusData::class.java)
                }
            } catch (_: Exception) {
                dataMap[userId] = null
            }
            // Logged-out UID data stays on disk, not in an unbounded process cache.
            while (dataMap.size > UserConfig.MAX_ACCOUNT_COUNT) {
                dataMap.remove(dataMap.keys.first())
            }
        }
    }

    /** Only the caller's explicitly identified account can change a local selection. */
    @JvmStatic
    fun apply(account: Int, userId: Long, status: TLRPC.EmojiStatus?) {
        if (!NekoConfig.localPremium.Bool() || !ownsUser(account, userId)) return
        if (UserConfig.getInstance(account).getCurrentUser()?.premium != false) return

        val data = when (status) {
            is TLRPC.TL_emojiStatus -> LocalEmojiStatusData(
                status.document_id, if ((status.flags and 1) != 0) status.until else null
            )
            is TLRPC.TL_emojiStatusCollectible -> LocalEmojiStatusData(
                status.document_id, if ((status.flags and 1) != 0) status.until else null
            )
            else -> null
        }?.takeIf { (it.documentId ?: 0L) > 0L }

        synchronized(lock) {
            // Recheck ownership after entering the persistence boundary.
            if (!ownsUser(account, userId)) return
            dataMap[userId] = data
            NaConfig.getPreferences().edit {
                putString(KEY_PREFIX + userId, data?.let { Gson().toJson(it) } ?: "")
            }
            while (dataMap.size > UserConfig.MAX_ACCOUNT_COUNT) {
                dataMap.remove(dataMap.keys.first())
            }
        }
        // Clearing is local only: the service does not document a remote clear operation.
        HihigramEmojiStatusHelper.onLocalStatusChanged(account, userId)
    }
}
