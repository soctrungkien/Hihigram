package uz.unnarsx.cherrygram.core.helpers

import org.telegram.messenger.MessageObject
import org.telegram.messenger.NotificationCenter
import org.telegram.messenger.UserConfig
import org.telegram.ui.LaunchActivity
import java.util.Locale

object CommandsListener : NotificationCenter.NotificationCenterDelegate {

    private const val COMMAND_PREFIX = "!"
    private const val MAX_COMMAND_LENGTH = 64

    private var registered = false

    @Synchronized
    fun register() {
        if (registered) return
        registered = true
        for (i in 0 until UserConfig.MAX_ACCOUNT_COUNT) {
            NotificationCenter.getInstance(i).addObserver(this, NotificationCenter.didReceiveNewMessages)
        }
    }

    @Suppress("UNCHECKED_CAST")
    override fun didReceivedNotification(id: Int, account: Int, vararg args: Any?) {
        if (id != NotificationCenter.didReceiveNewMessages) return

        val scheduled = args.getOrNull(2) as? Boolean ?: false
        if (scheduled) return

        val messages = args.getOrNull(1) as? ArrayList<MessageObject> ?: return
        val selfId = UserConfig.getInstance(account).clientUserId

        for (msg in messages) {
            if (!msg.isOut || msg.fromChatId != selfId) continue
            val text = msg.messageOwner?.message ?: continue
            if (text.length > MAX_COMMAND_LENGTH || !text.startsWith(COMMAND_PREFIX)) continue

            val command = text.removePrefix(COMMAND_PREFIX)
                .trim()
                .substringBefore(' ')
                .lowercase(Locale.US)
            if (command == "update") {
                LaunchActivity.instance?.checkAppUpdate(true, null)
            }
        }
    }
}
