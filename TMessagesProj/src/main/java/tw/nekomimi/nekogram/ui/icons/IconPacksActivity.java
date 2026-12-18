package tw.nekomimi.nekogram.ui.icons;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.DocumentSelectActivity;

import java.io.File;
import java.util.ArrayList;

/** Import and manage .icons packs; built-in packs are left untouched. */
public class IconPacksActivity extends BaseFragment {

    private LinearLayout container;

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle(LocaleController.getString(R.string.HihigramIconPacks));
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });

        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(AndroidUtilities.dp(16), AndroidUtilities.dp(12), AndroidUtilities.dp(16), AndroidUtilities.dp(24));
        scroll.addView(container, LayoutHelper.createScroll(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.LEFT | Gravity.TOP));
        fragmentView = scroll;
        rebuild();
        return fragmentView;
    }

    private void rebuild() {
        if (container == null) {
            return;
        }
        container.removeAllViews();

        TextView importButton = new TextView(getContext());
        importButton.setText(LocaleController.getString(R.string.HihigramIconPackImport));
        importButton.setTextSize(1, 15);
        importButton.setTextColor(Theme.getColor(Theme.key_dialogTextLink, getResourceProvider()));
        importButton.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(10), AndroidUtilities.dp(12), AndroidUtilities.dp(10));
        importButton.setBackground(Theme.createRoundRectDrawable(AndroidUtilities.dp(8), Theme.getColor(Theme.key_windowBackgroundWhite, getResourceProvider())));
        importButton.setOnClickListener(v -> openPicker());
        container.addView(importButton, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 12));

        java.util.List<IconPackManager.Pack> packs = IconPackManager.getInstance().getPacks();
        if (packs.isEmpty()) {
            TextView empty = new TextView(getContext());
            empty.setText(LocaleController.getString(R.string.NoResult));
            empty.setTextSize(1, 14);
            empty.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, getResourceProvider()));
            container.addView(empty, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 12));
            return;
        }
        for (IconPackManager.Pack pack : packs) {
            LinearLayout row = new LinearLayout(getContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(AndroidUtilities.dp(12), AndroidUtilities.dp(10), AndroidUtilities.dp(12), AndroidUtilities.dp(10));
            row.setBackground(Theme.getSelectorDrawable(Theme.getColor(Theme.key_listSelector, getResourceProvider()), false));

            TextView text = new TextView(getContext());
            text.setText(pack.name + (pack.author.isEmpty() ? "" : " · " + pack.author));
            text.setTextSize(1, 15);
            text.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, getResourceProvider()));
            row.addView(text, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));

            TextView toggle = new TextView(getContext());
            toggle.setText(IconPackManager.getInstance().isActive(pack.id)
                    ? LocaleController.getString(R.string.Enable) : LocaleController.getString(R.string.Disable));
            toggle.setTextSize(1, 13);
            toggle.setTextColor(Theme.getColor(Theme.key_dialogTextLink, getResourceProvider()));
            toggle.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(4), AndroidUtilities.dp(8), AndroidUtilities.dp(4));
            toggle.setOnClickListener(v -> {
                IconPackManager.getInstance().toggle(pack.id);
                rebuild();
                org.telegram.messenger.NotificationCenter.getGlobalInstance().postNotificationName(
                        org.telegram.messenger.NotificationCenter.reloadInterface);
            });
            row.addView(toggle, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));

            TextView delete = new TextView(getContext());
            delete.setText(LocaleController.getString(R.string.Delete));
            delete.setTextSize(1, 13);
            delete.setTextColor(Theme.getColor(Theme.key_text_RedRegular, getResourceProvider()));
            delete.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(4), AndroidUtilities.dp(4), AndroidUtilities.dp(4));
            delete.setOnClickListener(v -> {
                AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), getResourceProvider());
                builder.setTitle(pack.name);
                builder.setMessage(LocaleController.getString(R.string.PluginDeleteInfo));
                builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
                builder.setPositiveButton(LocaleController.getString(R.string.Delete), (d, w) -> {
                    IconPackManager.getInstance().delete(pack.id);
                    rebuild();
                });
                showDialog(builder.create());
            });
            row.addView(delete, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));
            container.addView(row, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 8));
        }
    }

    private void openPicker() {
        DocumentSelectActivity fragment = new DocumentSelectActivity(false);
        fragment.setMaxSelectedFiles(1);
        fragment.setAllowPhoto(false);
        fragment.setDelegate(new DocumentSelectActivity.DocumentSelectActivityDelegate() {
            @Override
            public void didSelectFiles(DocumentSelectActivity activity, ArrayList<String> files, String caption, boolean notify, int scheduleDate) {
                activity.finishFragment();
                if (files == null || files.isEmpty()) {
                    return;
                }
                File file = new File(files.get(0));
                boolean ok = IconPackManager.getInstance().install(file);
                if (ok) {
                    rebuild();
                    org.telegram.messenger.NotificationCenter.getGlobalInstance().postNotificationName(
                            org.telegram.messenger.NotificationCenter.reloadInterface);
                } else {
                    AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), getResourceProvider());
                    builder.setTitle(LocaleController.getString(R.string.HihigramIconPackImport));
                    builder.setMessage(LocaleController.getString(R.string.HihigramIconPackInvalid));
                    builder.setPositiveButton(LocaleController.getString(R.string.OK), null);
                    showDialog(builder.create());
                }
            }

            @Override
            public void didSelectPhotos(ArrayList<org.telegram.messenger.SendMessagesHelper.SendingMediaInfo> photos, boolean notify, int scheduleDate) {
            }

            @Override
            public void startDocumentSelectActivity() {
            }
        });
        presentFragment(fragment);
    }
}
