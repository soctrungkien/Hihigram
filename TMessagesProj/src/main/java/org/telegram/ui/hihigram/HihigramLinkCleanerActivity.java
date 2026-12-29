package org.telegram.ui.hihigram;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.widget.Toast;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.hihigram.HihigramLinkCleaner;
import org.telegram.messenger.hihigram.HihigramLinkShield;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** P0-4 Link cleaner / tracking strip / ad rules. */
public class HihigramLinkCleanerActivity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramLinkCleanerTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramLinkCleanerInfo));
        page.toggle(HihigramFeatureKeys.LINK_CLEANER_ENABLED,
                LocaleController.getString(R.string.HihigramLinkCleanerEnabled), false);
        page.toggle(HihigramFeatureKeys.LINK_CLEANER_ON_OPEN,
                LocaleController.getString(R.string.HihigramLinkCleanerOnOpen), true);
        page.toggle(HihigramFeatureKeys.LINK_CLEANER_ON_PASTE,
                LocaleController.getString(R.string.HihigramLinkCleanerOnPaste), false);
        page.toggle(HihigramFeatureKeys.LINK_CLEANER_RESOLVE_SHORT,
                LocaleController.getString(R.string.HihigramLinkCleanerResolveShort), false);
        page.toggle(HihigramFeatureKeys.LINK_CLEANER_BLOCK_ADS,
                LocaleController.getString(R.string.HihigramLinkCleanerBlockAds), false);
        page.toggle(HihigramFeatureKeys.LINK_CLEANER_LOG,
                LocaleController.getString(R.string.HihigramLinkCleanerLog), false);
        page.multiline(HihigramFeatureKeys.LINK_CLEANER_CUSTOM_RULES,
                LocaleController.getString(R.string.HihigramLinkCleanerRules),
                LocaleController.getString(R.string.HihigramLinkCleanerRulesHint), "");
        page.header(LocaleController.getString(R.string.HihigramLinkShieldHeader));
        page.info(LocaleController.getString(R.string.HihigramLinkShieldInfo));
        page.toggle(HihigramFeatureKeys.LINK_SHIELD_PROXY_GUARD,
                LocaleController.getString(R.string.HihigramLinkShieldProxyGuard),
                LocaleController.getString(R.string.HihigramLinkShieldProxyGuardAbout), false);
        page.toggle(HihigramFeatureKeys.LINK_SHIELD_VPN_GUARD,
                LocaleController.getString(R.string.HihigramLinkShieldVpnGuard),
                LocaleController.getString(R.string.HihigramLinkShieldVpnGuardAbout), false);
        page.toggle(HihigramFeatureKeys.LINK_SHIELD_LOG_UI,
                LocaleController.getString(R.string.HihigramLinkShieldLogUi),
                LocaleController.getString(R.string.HihigramLinkShieldLogUiAbout), true);
        page.toggle(HihigramFeatureKeys.LINK_SHIELD_STRICT,
                LocaleController.getString(R.string.HihigramLinkShieldStrict),
                LocaleController.getString(R.string.HihigramLinkShieldStrictAbout), false);
        page.text(HihigramFeatureKeys.LINK_SHIELD_ALLOWLIST,
                LocaleController.getString(R.string.HihigramLinkShieldAllowlist),
                LocaleController.getString(R.string.HihigramLinkShieldAllowlistAbout), "");
        String lastResolved = HihigramPrefs.getString(HihigramFeatureKeys.LINK_SHIELD_LAST_RESOLVED, "");
        page.info(LocaleController.formatString(R.string.HihigramLinkShieldLastResolvedStatus,
                lastResolved.isEmpty() ? "-" : lastResolved));
        page.action(LocaleController.getString(R.string.HihigramLinkShieldResolveClipboard),
                LocaleController.getString(R.string.HihigramLinkShieldResolveClipboardAbout),
                R.drawable.msg_link, a -> resolveClipboard());
        page.action(LocaleController.getString(R.string.HihigramLinkShieldShowLog),
                LocaleController.getString(R.string.HihigramLinkShieldShowLogAbout),
                R.drawable.msg_info, a -> showMessage(
                        LocaleController.getString(R.string.HihigramLinkShieldShowLog),
                        HihigramLinkShield.logUi() && !HihigramLinkCleaner.recentLog().isEmpty()
                                ? HihigramLinkCleaner.recentLog()
                                : LocaleController.getString(R.string.HihigramLinkCleanerLogEmpty)));

        page.header(LocaleController.getString(R.string.HihigramLinkCleanerActionsHeader));
        page.action(LocaleController.getString(R.string.HihigramLinkCleanerCleanClipboard),
                LocaleController.getString(R.string.HihigramLinkCleanerCleanClipboardAbout), R.drawable.msg_link, a -> {
                    if (a.getParentActivity() == null) {
                        return;
                    }
                    ClipboardManager clipboard = (ClipboardManager) a.getParentActivity().getSystemService(Context.CLIPBOARD_SERVICE);
                    if (clipboard == null || !clipboard.hasPrimaryClip() || clipboard.getPrimaryClip() == null || clipboard.getPrimaryClip().getItemCount() == 0) {
                        toast(a, R.string.HihigramLinkCleanerClipboardEmpty);
                        return;
                    }
                    CharSequence raw = clipboard.getPrimaryClip().getItemAt(0).coerceToText(a.getParentActivity());
                    String cleaned = HihigramLinkCleaner.cleanForPaste(raw == null ? "" : raw.toString());
                    if (cleaned == null) {
                        toast(a, R.string.HihigramLinkCleanerBlocked);
                        return;
                    }
                    clipboard.setPrimaryClip(ClipData.newPlainText("url", cleaned));
                    toast(a, R.string.HihigramLinkCleanerClipboardDone);
                });
        page.action(LocaleController.getString(R.string.HihigramLinkCleanerShowLog),
                LocaleController.getString(R.string.HihigramLinkCleanerShowLogAbout), R.drawable.msg_info, a -> {
                    String log = HihigramLinkCleaner.recentLog();
                    if (log == null || log.trim().isEmpty()) {
                        toast(a, R.string.HihigramLinkCleanerLogEmpty);
                    } else {
                        toast(a, R.string.HihigramLinkCleanerLogHeader);
                    }
                });
    }

    private void resolveClipboard() {
        if (getParentActivity() == null) {
            return;
        }
        ClipboardManager clipboard = (ClipboardManager) getParentActivity()
                .getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null || !clipboard.hasPrimaryClip() || clipboard.getPrimaryClip() == null
                || clipboard.getPrimaryClip().getItemCount() == 0) {
            toast(this, R.string.HihigramLinkCleanerClipboardEmpty);
            return;
        }
        CharSequence raw = clipboard.getPrimaryClip().getItemAt(0).coerceToText(getParentActivity());
        final String input = raw == null ? "" : raw.toString().trim();
        if (input.isEmpty()) {
            toast(this, R.string.HihigramLinkCleanerClipboardEmpty);
            return;
        }
        if (!HihigramLinkShield.isNetworkAllowed(getParentActivity())) {
            showMessage(LocaleController.getString(R.string.HihigramLinkShieldResolveClipboard),
                    LocaleController.getString(R.string.HihigramLinkShieldNetworkBlocked));
            return;
        }
        Utilities.globalQueue.postRunnable(() -> {
            final String[] result = new String[2];
            HihigramLinkShield.process(input, (finalUrl, error) -> {
                result[0] = finalUrl;
                result[1] = error;
            });
            AndroidUtilities.runOnUIThread(() -> {
                if (getParentActivity() == null) {
                    return;
                }
                rebuild();
                if (result[1] != null || result[0] == null) {
                    showMessage(LocaleController.getString(R.string.HihigramLinkShieldResolveClipboard),
                            LocaleController.getString(R.string.HihigramLinkShieldResolveBlocked));
                } else if (result[0].equals(input)) {
                    showMessage(LocaleController.getString(R.string.HihigramLinkShieldResolveClipboard),
                            LocaleController.formatString(R.string.HihigramLinkShieldResolveUnchanged,
                                    result[0]));
                } else {
                    ClipboardManager cm = (ClipboardManager) getParentActivity()
                            .getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("url", result[0]));
                    }
                    showMessage(LocaleController.getString(R.string.HihigramLinkShieldResolveClipboard),
                            LocaleController.formatString(R.string.HihigramLinkShieldResolveDone,
                                    result[0]));
                }
            });
        });
    }

    private void toast(HihigramSettingsPageActivity activity, int res) {
        if (activity.getParentActivity() != null) {
            Toast.makeText(activity.getParentActivity(), activity.getString(res), Toast.LENGTH_SHORT).show();
        }
    }
}
