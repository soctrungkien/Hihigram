package tw.nekomimi.nekogram.ui.icons;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.graphics.Bitmap;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.LayoutHelper;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Install sheet for a .icons pack opened from a chat, modelled after exteraless'
 * InstallIconPackBottomSheet: name, author, version, icon count, a preview grid
 * read straight from the archive, and one Install (or Delete) action.
 */
public class IconPackInstallSheet extends BottomSheet {

    /** Two rows of five icons are enough to recognize a pack. */
    public static final int PREVIEW_COUNT = 10;
    private static final int PREVIEW_PER_ROW = 5;

    private final BaseFragment fragment;
    private final File archive;
    private final IconPackManager.Pack pack;

    public IconPackInstallSheet(BaseFragment fragment, File archive, IconPackManager.Pack pack,
                                boolean installed, List<Bitmap> previews) {
        super(fragment.getParentActivity(), false, fragment.getResourceProvider());
        this.fragment = fragment;
        this.archive = archive;
        this.pack = pack;

        final Context context = fragment.getParentActivity();
        setApplyTopPadding(false);
        setApplyBottomPadding(false);
        fixNavigationBar();

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(0, 0, 0, AndroidUtilities.dp(8));

        TextView title = new TextView(context);
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
        title.setTypeface(AndroidUtilities.bold());
        title.setTextColor(getThemedColor(Theme.key_dialogTextBlack));
        title.setGravity(Gravity.CENTER);
        title.setText(pack.name);
        root.addView(title, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT,
                LayoutHelper.WRAP_CONTENT, 22, 18, 22, 0));

        TextView subtitle = new TextView(context);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        subtitle.setTextColor(getThemedColor(Theme.key_dialogTextGray2));
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setText(buildSubtitle(context));
        root.addView(subtitle, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT,
                LayoutHelper.WRAP_CONTENT, 22, 4, 22, 0));

        LinearLayout previewsContainer = new LinearLayout(context);
        previewsContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(previewsContainer, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT,
                LayoutHelper.WRAP_CONTENT, 0, 14, 0, 6));
        fillPreviews(context, previewsContainer, previews, getThemedColor(Theme.key_dialogTextGray2));

        TextCell action = new TextCell(context, 22, true, false, fragment.getResourceProvider());
        action.setBackground(Theme.createSelectorDrawable(getThemedColor(Theme.key_listSelector)));
        if (installed) {
            action.setTextAndIcon(getString(R.string.Delete), R.drawable.msg_delete, false);
            action.setColors(Theme.key_text_RedRegular, Theme.key_text_RedRegular);
            action.setOnClickListener(v -> {
                dismiss();
                deletePack();
            });
        } else {
            action.setTextAndIcon(getString(R.string.HihigramIconPackInstall), R.drawable.msg_add, false);
            action.setOnClickListener(v -> {
                dismiss();
                installPack();
            });
        }
        root.addView(action, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 50));

        setCustomView(root);
    }

    private CharSequence buildSubtitle(Context context) {
        List<String> parts = new ArrayList<>();
        if (!TextUtils.isEmpty(pack.author)) {
            parts.add(pack.author);
        }
        if (!TextUtils.isEmpty(pack.version)) {
            parts.add(pack.version);
        }
        parts.add(IconPackManager.formatIconCount(context, pack.getIconCount()).toString());
        return TextUtils.join(" • ", parts);
    }

    private static void fillPreviews(Context context, LinearLayout container, List<Bitmap> previews, int textColor) {
        if (previews == null || previews.isEmpty()) {
            TextView empty = new TextView(context);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
            empty.setTextColor(textColor);
            empty.setGravity(Gravity.CENTER);
            empty.setText(getString(R.string.NoIconsFound));
            container.addView(empty, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT,
                    LayoutHelper.WRAP_CONTENT, 0, 8, 0, 8));
            return;
        }
        LinearLayout row = null;
        for (int i = 0; i < previews.size(); i++) {
            if (i % PREVIEW_PER_ROW == 0) {
                row = new LinearLayout(context);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER);
                container.addView(row, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT,
                        LayoutHelper.WRAP_CONTENT, 0, 0, 0, 8));
            }
            ImageView image = new ImageView(context);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            image.setImageBitmap(previews.get(i));
            row.addView(image, LayoutHelper.createLinear(40, 40, 6, 0, 6, 0));
        }
    }

    private void installPack() {
        Utilities.globalQueue.postRunnable(() -> {
            final boolean ok = IconPackManager.getInstance().install(archive);
            AndroidUtilities.runOnUIThread(() -> {
                if (fragment.getParentActivity() == null) {
                    return;
                }
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.reloadInterface);
                BulletinFactory.of(fragment)
                        .createSimpleBulletin(ok ? R.raw.contact_check : R.raw.error, pack.name)
                        .show();
            });
        });
    }

    private void deletePack() {
        Utilities.globalQueue.postRunnable(() -> {
            IconPackManager.getInstance().delete(pack.id);
            AndroidUtilities.runOnUIThread(() -> {
                if (fragment.getParentActivity() == null) {
                    return;
                }
                NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.reloadInterface);
                BulletinFactory.of(fragment)
                        .createSimpleBulletin(R.raw.contact_check, pack.name)
                        .show();
            });
        });
    }
}
