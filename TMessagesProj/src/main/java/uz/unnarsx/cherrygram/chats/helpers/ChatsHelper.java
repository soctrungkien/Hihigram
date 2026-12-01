/**
 * Minimal stub of Cherrygram ChatsHelper for Hihigram compile.
 * Only addFileToClipboard is provided for QR helpers.
 */
package uz.unnarsx.cherrygram.chats.helpers;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.net.Uri;

import androidx.core.content.FileProvider;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;

import java.io.File;

public class ChatsHelper {

    public static void addFileToClipboard(File file, Runnable callback) {
        try {
            Context context = ApplicationLoader.applicationContext;
            ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            Uri uri = FileProvider.getUriForFile(context, ApplicationLoader.getApplicationId() + ".provider", file);
            ClipData clip = ClipData.newUri(context.getContentResolver(), "label", uri);
            clipboard.setPrimaryClip(clip);
            if (callback != null) {
                callback.run();
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }
}
