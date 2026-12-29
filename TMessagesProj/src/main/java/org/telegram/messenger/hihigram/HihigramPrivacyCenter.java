package org.telegram.messenger.hihigram;

import org.telegram.messenger.DialogObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.DialogsActivity;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Set;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/** Hidden/locked chats and privacy gate queries for P0-7. */
public final class HihigramPrivacyCenter {
    private HihigramPrivacyCenter() {
    }

    /** Account-scoped token used by new entries while legacy plain dialog ids stay readable. */
    public static String chatKey(int account, long dialogId) {
        return account + ":" + dialogId;
    }

    public static String dialogKey(long dialogId) {
        return String.valueOf(dialogId);
    }

    public static Set<String> getHiddenChats() {
        return new LinkedHashSet<>(HihigramPrefs.getCsvSet(HihigramFeatureKeys.HIDDEN_CHATS));
    }

    public static Set<String> getLockedChats() {
        return new LinkedHashSet<>(HihigramPrefs.getCsvSet(HihigramFeatureKeys.LOCKED_CHATS));
    }

    public static void setHiddenChats(Set<String> ids) {
        HihigramPrefs.setCsvSet(HihigramFeatureKeys.HIDDEN_CHATS, ids);
    }

    public static void setLockedChats(Set<String> ids) {
        HihigramPrefs.setCsvSet(HihigramFeatureKeys.LOCKED_CHATS, ids);
    }

    public static void clearHiddenChats() {
        HihigramPrefs.setString(HihigramFeatureKeys.HIDDEN_CHATS, "");
    }

    public static void clearLockedChats() {
        HihigramPrefs.setString(HihigramFeatureKeys.LOCKED_CHATS, "");
    }

    public static boolean isHiddenChat(long dialogId) {
        return dialogId != 0 && HihigramPrefs.isCsvMember(HihigramFeatureKeys.HIDDEN_CHATS, String.valueOf(dialogId));
    }

    public static boolean isLockedChat(long dialogId) {
        return dialogId != 0 && HihigramPrefs.isCsvMember(HihigramFeatureKeys.LOCKED_CHATS, String.valueOf(dialogId));
    }

    public static boolean isHiddenChat(int account, long dialogId) {
        if (dialogId == 0) {
            return false;
        }
        Set<String> ids = getHiddenChats();
        return ids.contains(chatKey(account, dialogId)) || ids.contains(dialogKey(dialogId));
    }

    public static boolean isLockedChat(int account, long dialogId) {
        if (dialogId == 0) {
            return false;
        }
        Set<String> ids = getLockedChats();
        return ids.contains(chatKey(account, dialogId)) || ids.contains(dialogKey(dialogId));
    }

    public static boolean addHiddenChat(int account, long dialogId) {
        if (dialogId == 0) {
            return false;
        }
        Set<String> ids = getHiddenChats();
        boolean added = ids.add(chatKey(account, dialogId));
        if (added) {
            setHiddenChats(ids);
        }
        return added;
    }

    public static boolean removeHiddenChat(int account, long dialogId) {
        if (dialogId == 0) {
            return false;
        }
        Set<String> ids = getHiddenChats();
        boolean changed = ids.remove(chatKey(account, dialogId));
        changed |= ids.remove(dialogKey(dialogId));
        if (changed) {
            setHiddenChats(ids);
        }
        return changed;
    }

    public static boolean toggleHiddenChat(int account, long dialogId) {
        if (isHiddenChat(account, dialogId)) {
            removeHiddenChat(account, dialogId);
            return false;
        }
        addHiddenChat(account, dialogId);
        return true;
    }

    public static boolean addLockedChat(int account, long dialogId) {
        if (dialogId == 0) {
            return false;
        }
        Set<String> ids = getLockedChats();
        boolean added = ids.add(chatKey(account, dialogId));
        if (added) {
            setLockedChats(ids);
        }
        return added;
    }

    public static boolean removeLockedChat(int account, long dialogId) {
        if (dialogId == 0) {
            return false;
        }
        Set<String> ids = getLockedChats();
        boolean changed = ids.remove(chatKey(account, dialogId));
        changed |= ids.remove(dialogKey(dialogId));
        if (changed) {
            setLockedChats(ids);
        }
        return changed;
    }

    public static boolean toggleLockedChat(int account, long dialogId) {
        if (isLockedChat(account, dialogId)) {
            removeLockedChat(account, dialogId);
            return false;
        }
        addLockedChat(account, dialogId);
        return true;
    }

    public static boolean toggleHiddenChat(long dialogId) {
        return HihigramPrefs.toggleCsvMember(HihigramFeatureKeys.HIDDEN_CHATS, String.valueOf(dialogId));
    }

    public static boolean toggleLockedChat(long dialogId) {
        return HihigramPrefs.toggleCsvMember(HihigramFeatureKeys.LOCKED_CHATS, String.valueOf(dialogId));
    }

    /**
     * Removes hidden chats and optionally the archive folder from a dialog list.
     * Pickers ({@code onlySelect}) are never filtered so hidden chats can still be
     * re-selected in the Privacy Center or forwarded to.
     */
    public static ArrayList<TLRPC.Dialog> filterDialogs(int account, ArrayList<TLRPC.Dialog> source,
                                                        boolean onlySelect, int dialogsType, int folderId) {
        if (source == null || source.isEmpty() || onlySelect) {
            return source;
        }
        if (dialogsType == DialogsActivity.DIALOGS_TYPE_SHADOW_BAN
                || dialogsType == DialogsActivity.DIALOGS_TYPE_REGEX_FILTER) {
            return source;
        }
        boolean hideFolder = hideArchiveFromChats()
                && dialogsType == DialogsActivity.DIALOGS_TYPE_DEFAULT && folderId == 0;
        boolean hideCommunities = HihigramDeclutter.shouldHideCommunityAll();
        Set<String> hidden = getHiddenChats();
        if (hidden.isEmpty() && !hideFolder && !hideCommunities) {
            return source;
        }
        ArrayList<TLRPC.Dialog> filtered = new ArrayList<>(source.size());
        for (int i = 0, size = source.size(); i < size; i++) {
            TLRPC.Dialog dialog = source.get(i);
            if (dialog == null) {
                continue;
            }
            if (hideCommunities && dialog instanceof TLRPC.TL_dialogCommunity) {
                continue;
            }
            if (dialog instanceof TLRPC.TL_dialogFolder || DialogObject.isFolderDialogId(dialog.id)) {
                if (!hideFolder) {
                    filtered.add(dialog);
                }
                continue;
            }
            if (hidden.contains(chatKey(account, dialog.id)) || hidden.contains(dialogKey(dialog.id))) {
                continue;
            }
            filtered.add(dialog);
        }
        return filtered;
    }

    public static boolean isScreenPrivacyEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SCREEN_PRIVACY_ENABLED, false);
    }

    public static boolean screenPrivacyAll() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SCREEN_PRIVACY_ALL, false);
    }

    public static boolean screenPrivacyChats() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SCREEN_PRIVACY_CHATS, false);
    }

    public static boolean screenPrivacySettings() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SCREEN_PRIVACY_SETTINGS, false);
    }

    public static boolean screenPrivacyMedia() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.SCREEN_PRIVACY_MEDIA, false);
    }

    public static boolean hideArchiveFromChats() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.HIDE_ARCHIVE_FROM_CHATS, false);
    }

    public static boolean biometricEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.BIOMETRIC_GATE_ENABLED, false);
    }

    public static boolean biometricSettings() {
        return biometricEnabled() && HihigramPrefs.getBool(HihigramFeatureKeys.BIOMETRIC_FOR_SETTINGS, false);
    }

    public static boolean biometricArchive() {
        return biometricEnabled() && HihigramPrefs.getBool(HihigramFeatureKeys.BIOMETRIC_FOR_ARCHIVE, false);
    }

    public static boolean biometricSecretChats() {
        return biometricEnabled() && HihigramPrefs.getBool(HihigramFeatureKeys.BIOMETRIC_FOR_SECRET_CHATS, false);
    }

    public static boolean biometricCallsLog() {
        return biometricEnabled() && HihigramPrefs.getBool(HihigramFeatureKeys.BIOMETRIC_FOR_CALLS_LOG, false);
    }

    public static boolean forceHideLockScreenPopup() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.FORCE_HIDE_LOCK_SCREEN_POPUP, false);
    }

    public static boolean askPinBeforeDelete() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.ASK_PIN_BEFORE_DELETE, false);
    }
}
