package org.telegram.ui.hihigram;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.hihigram.HihigramAutomation;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;
import tw.nekomimi.nekogram.hihigram.HihigramSettingsPageActivity;

/** New idea 4: Automation Studio settings and rule testing. */
public class HihigramAutomationActivity extends HihigramSettingsPageActivity {

    @Override
    protected CharSequence getPageTitle() {
        return LocaleController.getString(R.string.HihigramAutomationTitle);
    }

    @Override
    protected void configure(PageBuilder page) {
        page.info(LocaleController.getString(R.string.HihigramAutomationInfo));
        page.info(LocaleController.formatString(R.string.HihigramAutomationRuleCount,
                HihigramAutomation.parseRules().size()));
        long lastRun = HihigramPrefs.getLong(HihigramFeatureKeys.AUTOMATION_LAST_RUN, 0);
        String lastRunText = lastRun <= 0
                ? LocaleController.getString(R.string.HihigramAutomationNever)
                : new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
                        .format(new java.util.Date(lastRun));
        page.info(LocaleController.formatString(R.string.HihigramAutomationLastRun, lastRunText));
        page.toggle(HihigramFeatureKeys.AUTOMATION_ENABLED,
                LocaleController.getString(R.string.HihigramAutomationEnabled),
                LocaleController.getString(R.string.HihigramAutomationEnabledAbout), false);
        page.toggle(HihigramFeatureKeys.AUTOMATION_DRY_RUN,
                LocaleController.getString(R.string.HihigramAutomationDryRun),
                LocaleController.getString(R.string.HihigramAutomationDryRunAbout), true);
        page.multiline(HihigramFeatureKeys.AUTOMATION_RULES,
                LocaleController.getString(R.string.HihigramAutomationRules),
                LocaleController.getString(R.string.HihigramAutomationRulesAbout), "[]");
        page.multiline(HihigramFeatureKeys.AUTOMATION_TEMPLATES,
                LocaleController.getString(R.string.HihigramAutomationTemplates),
                LocaleController.getString(R.string.HihigramAutomationTemplatesAbout), "");
        page.action(LocaleController.getString(R.string.HihigramAutomationLoadSample), LocaleController.getString(R.string.HihigramAutomationLoadSampleAbout), a -> {
                    HihigramPrefs.setString(HihigramFeatureKeys.AUTOMATION_RULES,
                            HihigramAutomation.defaultRulesJson());
                    rebuild();
                    toast(R.string.HihigramAutomationSampleLoaded);
                });

        page.header(LocaleController.getString(R.string.HihigramAutomationLimitsHeader));
        page.numeric(HihigramFeatureKeys.AUTOMATION_MAX_PER_CHAT,
                LocaleController.getString(R.string.HihigramAutomationMaxPerChat),
                LocaleController.getString(R.string.HihigramAutomationMaxPerChatAbout), "20");
        page.numeric(HihigramFeatureKeys.AUTOMATION_COOLDOWN,
                LocaleController.getString(R.string.HihigramAutomationCooldown),
                LocaleController.getString(R.string.HihigramAutomationCooldownAbout), "60");
        page.numeric(HihigramFeatureKeys.AUTOMATION_QUIET_START,
                LocaleController.getString(R.string.HihigramAutomationQuietStart),
                LocaleController.getString(R.string.HihigramAutomationQuietStartAbout), "0");
        page.numeric(HihigramFeatureKeys.AUTOMATION_QUIET_END,
                LocaleController.getString(R.string.HihigramAutomationQuietEnd),
                LocaleController.getString(R.string.HihigramAutomationQuietEndAbout), "24");

        page.header(LocaleController.getString(R.string.HihigramAutomationTestHeader));
        page.action(LocaleController.getString(R.string.HihigramAutomationTest), LocaleController.getString(R.string.HihigramAutomationTestAbout), a -> promptText(getString(R.string.HihigramAutomationTestHint), "", false, text -> {
                    if (text == null || text.trim().isEmpty()) {
                        toast(R.string.HihigramAutomationTestHint);
                        return;
                    }
                    String result = HihigramAutomation.testIncoming(
                            UserConfig.selectedAccount, text, "private");
                    showMessage(LocaleController.getString(R.string.HihigramAutomationTestResult), result);
                }));
        page.action(LocaleController.getString(R.string.HihigramAutomationLog), LocaleController.getString(R.string.HihigramAutomationLogAbout), a -> {
                    String log = HihigramPrefs.getString(HihigramFeatureKeys.AUTOMATION_LOG, "");
                    showMessage(LocaleController.getString(R.string.HihigramAutomationLog),
                            log.trim().isEmpty()
                                    ? LocaleController.getString(R.string.HihigramAutomationLogEmpty) : log);
                });
        page.action(LocaleController.getString(R.string.HihigramAutomationClearLog), LocaleController.getString(R.string.HihigramAutomationClearLogAbout), a -> {
                    HihigramAutomation.clearLog();
                    toast(R.string.HihigramAutomationLogCleared);
                });
    }
}
