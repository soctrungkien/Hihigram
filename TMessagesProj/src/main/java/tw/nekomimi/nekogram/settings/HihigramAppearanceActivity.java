package tw.nekomimi.nekogram.settings;

import static org.telegram.messenger.LocaleController.getString;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;

import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.EmojiThemes;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.TextDetailSettingsCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.ThemeActivity;
import org.telegram.ui.WallpapersListActivity;

/** Shortcuts to built-in themes and the existing wallpaper/icon controls; no bundled art. */
public class HihigramAppearanceActivity extends BaseNekoSettingsActivity implements NotificationCenter.NotificationCenterDelegate {
    private static final String[] THEMES = {"Blue", "Day", "Arctic Blue", "Dark Blue", "Night"};
    private static final int[] THEME_NAMES = {
            R.string.HihigramThemeBlue, R.string.HihigramThemeDay, R.string.HihigramThemeArctic,
            R.string.HihigramThemeDarkBlue, R.string.HihigramThemeNight
    };
    private static final int INFO = 0;
    private static final int THEMES_START = 1;
    private static final int THEME_INFO = THEMES_START + THEMES.length;
    private static final int WALLPAPERS = THEME_INFO + 1;
    private static final int APP_ICON = WALLPAPERS + 1;
    private static final int ALL_APPEARANCE = APP_ICON + 1;
    private static final int FOOTER = ALL_APPEARANCE + 1;

    private final long ownerId;

    public HihigramAppearanceActivity() {
        this(UserConfig.selectedAccount);
    }

    public HihigramAppearanceActivity(int account) {
        super();
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT) {
            throw new IllegalArgumentException("Invalid account");
        }
        setCurrentAccount(account);
        ownerId = getUserConfig().getClientUserId();
    }

    private boolean isOwnerActive() {
        return !isFinished && ownerId != 0 && getUserConfig().isClientActivated()
                && getUserConfig().getClientUserId() == ownerId;
    }

    @Override
    public boolean onFragmentCreate() {
        if (!isOwnerActive() || !super.onFragmentCreate()) {
            return false;
        }
        NotificationCenter.getGlobalInstance().addWeakObserver(this, NotificationCenter.didSetNewTheme);
        return true;
    }

    @Override
    public void onFragmentDestroy() {
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.didSetNewTheme);
        super.onFragmentDestroy();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!isOwnerActive()) {
            finishFragment();
        }
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        // The app-wide reveal can apply the theme asynchronously after the click returns.
        if (id == NotificationCenter.didSetNewTheme && isOwnerActive() && listAdapter != null) {
            listAdapter.notifyDataSetChanged();
        }
    }

    @Override
    protected String getActionBarTitle() {
        return getString(R.string.HihigramAppearanceTitle);
    }

    @Override
    protected void updateRows() {
        super.updateRows();
        rowCount = FOOTER + 1;
    }

    @Override
    protected BaseListAdapter createAdapter(Context context) {
        return new ListAdapter(context);
    }

    @Override
    protected void onItemClick(View view, int position, float x, float y) {
        if (!isOwnerActive() || getParentActivity() == null) {
            return;
        }
        if (position >= THEMES_START && position < THEME_INFO) {
            Theme.ThemeInfo theme = Theme.getTheme(THEMES[position - THEMES_START]);
            if (theme != null) {
                // Follow the built-in theme carousel's persisted selection + app-wide reveal flow.
                SharedPreferences.Editor editor = ApplicationLoader.applicationContext
                        .getSharedPreferences("themeconfig", Activity.MODE_PRIVATE).edit();
                editor.putString(theme.isDark() ? "lastDarkTheme" : "lastDayTheme", theme.getKey()).apply();
                Theme.switchThemeWithReveal(theme, false, -1, view);
                EmojiThemes.saveCustomTheme(theme, theme.currentAccentId);
                Theme.turnOffAutoNight(this);
                if (listAdapter != null) {
                    listAdapter.notifyDataSetChanged();
                }
            }
        } else if (position == WALLPAPERS) {
            BaseFragment wallpapers = new WallpapersListActivity(WallpapersListActivity.TYPE_ALL);
            wallpapers.setCurrentAccount(currentAccount);
            presentFragment(wallpapers);
        } else if (position == APP_ICON || position == ALL_APPEARANCE) {
            ThemeActivity appearance = new ThemeActivity(ThemeActivity.THEME_TYPE_BASIC);
            appearance.setCurrentAccount(currentAccount);
            if (presentFragment(appearance) && position == APP_ICON) {
                AndroidUtilities.scrollToFragmentRow(getParentLayout(), "appIconSelectorRow");
            }
        }
    }

    private class ListAdapter extends BaseListAdapter {
        ListAdapter(Context context) {
            super(context);
        }

        @Override
        public int getItemViewType(int position) {
            return position == INFO || position == THEME_INFO || position == FOOTER ? TYPE_INFO_PRIVACY : TYPE_DETAIL_SETTINGS;
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position, boolean partial) {
            if (position == INFO || position == THEME_INFO || position == FOOTER) {
                int text = position == INFO ? R.string.HihigramAppearanceInfo
                        : position == THEME_INFO ? R.string.HihigramAppearanceThemeInfo : R.string.HihigramAppearanceFooter;
                ((TextInfoPrivacyCell) holder.itemView).setText(getString(text));
                return;
            }
            TextDetailSettingsCell cell = (TextDetailSettingsCell) holder.itemView;
            cell.setMultilineDetail(true);
            if (position >= THEMES_START && position < THEME_INFO) {
                int index = position - THEMES_START;
                boolean selected = Theme.getActiveTheme() != null && THEMES[index].equals(Theme.getActiveTheme().getKey());
                cell.setTextAndValue(getString(THEME_NAMES[index]), getString(selected
                                ? R.string.HihigramAppearanceCurrent : R.string.HihigramAppearanceApply), position < THEME_INFO - 1);
            } else if (position == WALLPAPERS) {
                cell.setTextAndValue(getString(R.string.ChatBackground), getString(R.string.HihigramAppearanceWallpaperDetail), true);
            } else if (position == APP_ICON) {
                cell.setTextAndValue(getString(R.string.AppIcon), getString(R.string.HihigramAppearanceIconDetail), true);
            } else if (position == ALL_APPEARANCE) {
                cell.setTextAndValue(getString(R.string.HihigramAppearanceAll), getString(R.string.HihigramAppearanceAllDetail), false);
            }
        }
    }
}
