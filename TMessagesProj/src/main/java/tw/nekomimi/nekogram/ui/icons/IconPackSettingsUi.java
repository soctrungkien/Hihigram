package tw.nekomimi.nekogram.ui.icons;

import static org.telegram.messenger.LocaleController.getString;

import android.Manifest;
import android.app.Activity;
import android.content.DialogInterface;
import android.content.pm.PackageManager;
import android.os.Build;
import android.text.TextUtils;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.BasePermissionsActivity;
import org.telegram.ui.DocumentSelectActivity;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Settings-side UI for imported .icons packs: the management dialog (enable/disable,
 * delete, import) and the document picker entry point. Built-in icon packs are not
 * listed here on purpose - they stay untouched.
 */
public final class IconPackSettingsUi {

    private IconPackSettingsUi() {
    }

    /** Lists imported packs with their state; tapping one offers enable/disable and delete. */
    public static void showManageDialog(BaseFragment fragment) {
        if (fragment == null || fragment.getParentActivity() == null) {
            return;
        }
        final IconPackManager manager = IconPackManager.getInstance();
        final List<IconPackManager.Pack> packs = manager.getPacks();

        final List<CharSequence> items = new ArrayList<>();
        items.add(getString(R.string.HihigramIconPackImport));
        for (IconPackManager.Pack pack : packs) {
            items.add((manager.isActive(pack.id) ? "✓ " : "") + pack.name);
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(fragment.getParentActivity(), fragment.getResourceProvider());
        builder.setTitle(getString(R.string.HihigramIconPacks));
        builder.setItems(items.toArray(new CharSequence[0]), (dialog, which) -> {
            if (which == 0) {
                openImportPicker(fragment);
            } else if (which > 0 && which <= packs.size()) {
                showPackOptions(fragment, packs.get(which - 1));
            }
        });
        builder.setNegativeButton(getString(R.string.Close), null);
        fragment.showDialog(builder.create());
    }

    private static void showPackOptions(BaseFragment fragment, IconPackManager.Pack pack) {
        if (fragment == null || fragment.getParentActivity() == null) {
            return;
        }
        final IconPackManager manager = IconPackManager.getInstance();
        final boolean active = manager.isActive(pack.id);

        AlertDialog.Builder builder = new AlertDialog.Builder(fragment.getParentActivity(), fragment.getResourceProvider());
        builder.setTitle(pack.name);
        builder.setMessage(buildDetails(pack));
        builder.setPositiveButton(getString(R.string.Delete), (dialog, which) -> deletePack(fragment, pack));
        builder.setNeutralButton(getString(active ? R.string.Disable : R.string.Enable),
                (dialog, which) -> togglePack(fragment, pack));
        builder.setNegativeButton(getString(R.string.Cancel), null);
        AlertDialog dialog = builder.create();
        fragment.showDialog(dialog);

        TextView positive = (TextView) dialog.getButton(DialogInterface.BUTTON_POSITIVE);
        if (positive != null) {
            positive.setTextColor(Theme.getColor(Theme.key_text_RedBold, fragment.getResourceProvider()));
        }
    }

    private static CharSequence buildDetails(IconPackManager.Pack pack) {
        List<String> parts = new ArrayList<>();
        if (!TextUtils.isEmpty(pack.author)) {
            parts.add(pack.author);
        }
        if (!TextUtils.isEmpty(pack.version)) {
            parts.add(pack.version);
        }
        parts.add(IconPackManager.formatIconCount(ApplicationLoader.applicationContext, pack.getIconCount()).toString());
        return TextUtils.join(" • ", parts);
    }

    private static void togglePack(BaseFragment fragment, IconPackManager.Pack pack) {
        Utilities.globalQueue.postRunnable(() -> {
            IconPackManager.getInstance().toggle(pack.id);
            AndroidUtilities.runOnUIThread(() -> refresh(fragment));
        });
    }

    private static void deletePack(BaseFragment fragment, IconPackManager.Pack pack) {
        Utilities.globalQueue.postRunnable(() -> {
            IconPackManager.getInstance().delete(pack.id);
            AndroidUtilities.runOnUIThread(() -> refresh(fragment));
        });
    }

    private static void refresh(BaseFragment fragment) {
        if (fragment == null || fragment.getParentActivity() == null) {
            return;
        }
        NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.reloadInterface);
        showManageDialog(fragment);
    }

    /** Opens the in-app file picker and hands the picked .icons archive to the install sheet. */
    public static void openImportPicker(BaseFragment fragment) {
        if (fragment == null || fragment.getParentActivity() == null) {
            return;
        }
        final Activity activity = fragment.getParentActivity();
        try {
            if (Build.VERSION.SDK_INT <= 28
                    && activity.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                activity.requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE},
                        BasePermissionsActivity.REQUEST_CODE_EXTERNAL_STORAGE);
                return;
            }
        } catch (Throwable ignore) {
            // The picker still works for app-private folders without the permission.
        }

        DocumentSelectActivity picker = new DocumentSelectActivity(false);
        picker.setMaxSelectedFiles(1);
        picker.setAllowPhoto(false);
        picker.setDelegate(new DocumentSelectActivity.DocumentSelectActivityDelegate() {
            @Override
            public void didSelectFiles(DocumentSelectActivity picker, ArrayList<String> files,
                                       String caption, boolean notify, int scheduleDate) {
                picker.finishFragment();
                if (files == null || files.isEmpty()) {
                    return;
                }
                File file = new File(files.get(0));
                if (!file.isFile()) {
                    return;
                }
                IconPackManager.getInstance().handleIconPack(fragment, file);
            }

            @Override
            public void didSelectPhotos(ArrayList<SendMessagesHelper.SendingMediaInfo> photos,
                                        boolean notify, int scheduleDate) {
            }

            @Override
            public void startDocumentSelectActivity() {
            }
        });
        fragment.presentFragment(picker);
    }
}
