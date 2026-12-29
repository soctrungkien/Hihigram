package org.telegram.ui.hihigram;

import android.text.TextUtils;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.hihigram.HihigramChatRemarks;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** P2-4 Chat Remarks: private per-chat notes shown after the chat title. */
public class HihigramChatRemarksActivity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramP2ChatRemarksTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramP2ChatRemarksInfo));
        page.toggle(HihigramFeatureKeys.CHAT_REMARKS_ENABLED,
                LocaleController.getString(R.string.HihigramP2ChatRemarksEnabled),
                LocaleController.getString(R.string.HihigramP2ChatRemarksEnabledAbout), false);
        page.info(LocaleController.formatString(R.string.HihigramP2ChatRemarksCount,
                HihigramChatRemarks.entries().size()));
        page.action(LocaleController.getString(R.string.HihigramP2ChatRemarksEdit),
                LocaleController.getString(R.string.HihigramP2ChatRemarksEditAbout), R.drawable.msg_edit,
                a -> editRemark());
        page.action(LocaleController.getString(R.string.HihigramP2ChatRemarksList),
                LocaleController.getString(R.string.HihigramP2ChatRemarksListAbout), R.drawable.msg_info,
                a -> showRemarks());
        page.multiline(HihigramFeatureKeys.CHAT_REMARKS_MAP,
                LocaleController.getString(R.string.HihigramP2ChatRemarksJson),
                LocaleController.getString(R.string.HihigramP2ChatRemarksJsonAbout), "{}");
        page.action(LocaleController.getString(R.string.HihigramP2ChatRemarksClear),
                LocaleController.getString(R.string.HihigramP2ChatRemarksClearAbout), R.drawable.msg_delete,
                a -> {
                    HihigramPrefs.setString(HihigramFeatureKeys.CHAT_REMARKS_MAP, "{}");
                    rebuild();
                    toast(R.string.HihigramP2ChatRemarksCleared);
                });
    }

    private void editRemark() {
        promptText(getString(R.string.HihigramP2ChatRemarksDialogId), "", false, idText -> {
            long dialogId;
            try {
                dialogId = Long.parseLong(idText.trim());
            } catch (Exception e) {
                toast(R.string.HihigramP2ChatRemarksInvalidId);
                return;
            }
            promptText(getString(R.string.HihigramP2ChatRemarksRemark), HihigramChatRemarks.get(dialogId), false,
                    remark -> {
                        HihigramChatRemarks.set(dialogId, remark);
                        rebuild();
                        toast(R.string.HihigramP2ChatRemarksSaved);
                    });
        });
    }

    private void showRemarks() {
        StringBuilder builder = new StringBuilder();
        for (String[] entry : HihigramChatRemarks.entries()) {
            builder.append(entry[0]).append(": ").append(entry[1]).append('\n');
        }
        if (builder.length() == 0) {
            builder.append(LocaleController.getString(R.string.HihigramP2ChatRemarksEmpty));
        }
        showMessage(LocaleController.getString(R.string.HihigramP2ChatRemarksList), builder.toString().trim());
    }
}
