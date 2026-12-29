package org.telegram.ui.hihigram;

import android.os.Bundle;
import android.widget.Toast;

import org.telegram.messenger.DialogObject;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.hihigram.HihigramReadingCheckpoints;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ChatActivity;

import java.util.List;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** P0-3 Reading checkpoints and Bookmarks 2.0 settings. */
public class HihigramReadingCheckpointsActivity extends HihigramSettingsPageActivity {
    private final int account;

    public HihigramReadingCheckpointsActivity() {
        this(UserConfig.selectedAccount);
    }

    public HihigramReadingCheckpointsActivity(int account) {
        this.account = Math.max(0, Math.min(UserConfig.MAX_ACCOUNT_COUNT - 1, account));
        setCurrentAccount(this.account);
    }

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramReadingTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramReadingInfo));
        page.numeric(HihigramFeatureKeys.BOOKMARKS_LIMIT,
                LocaleController.getString(R.string.HihigramReadingBookmarkLimit), "10-1000", "500");
        page.toggle(HihigramFeatureKeys.READING_CHECKPOINTS_ENABLED,
                LocaleController.getString(R.string.HihigramReadingCheckpointsEnabled), true);
        page.toggle(HihigramFeatureKeys.READING_CHECKPOINT_PROMPT,
                LocaleController.getString(R.string.HihigramReadingPrompt), true);
        List<HihigramReadingCheckpoints.Checkpoint> checkpoints = HihigramReadingCheckpoints.getAll(account);
        page.header(LocaleController.formatString(R.string.HihigramReadingSavedHeader, checkpoints.size()));
        for (final HihigramReadingCheckpoints.Checkpoint checkpoint : checkpoints) {
            String title = checkpoint.title.isEmpty()
                    ? LocaleController.formatString(R.string.HihigramReadingChatId, checkpoint.dialogId)
                    : checkpoint.title;
            page.action(title,
                    LocaleController.formatString(R.string.HihigramReadingResume, checkpoint.messageId),
                    R.drawable.msg_saved,
                    a -> openCheckpoint(checkpoint));
        }
        if (checkpoints.isEmpty()) {
            page.info(LocaleController.getString(R.string.HihigramReadingEmpty));
        }
        page.action(LocaleController.getString(R.string.HihigramReadingClearAll),
                LocaleController.getString(R.string.HihigramReadingClearAllAbout), R.drawable.msg_delete, a -> {
                    HihigramReadingCheckpoints.clear(account);
                    if (a.getParentActivity() != null) {
                        Toast.makeText(a.getParentActivity(), R.string.HihigramReadingCleared, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void openCheckpoint(HihigramReadingCheckpoints.Checkpoint checkpoint) {
        Bundle args = new Bundle();
        long dialogId = checkpoint.dialogId;
        if (DialogObject.isEncryptedDialog(dialogId)) {
            args.putInt("enc_id", DialogObject.getEncryptedChatId(dialogId));
        } else if (DialogObject.isUserDialog(dialogId)) {
            args.putLong("user_id", dialogId);
        } else {
            TLRPC.Chat chat = MessagesController.getInstance(account).getChat(-dialogId);
            if (chat != null && chat.migrated_to != null) {
                args.putLong("migrated_to", dialogId);
                dialogId = -chat.migrated_to.channel_id;
            }
            args.putLong("chat_id", -dialogId);
        }
        args.putInt("message_id", checkpoint.messageId);
        NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.closeChats);
        ChatActivity chat = new ChatActivity(args);
        chat.setCurrentAccount(account);
        presentFragment(chat, false, false);
    }
}
