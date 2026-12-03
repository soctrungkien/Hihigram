/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.updater;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.app.NotificationChannelCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.IntentCompat;

import com.exteragram.messenger.badges.BadgesController;
import com.exteragram.messenger.icons.IconManager;
import com.exteragram.messenger.utils.AppUtils;

import org.json.JSONException;
import org.json.JSONObject;
import org.telegram.messenger.BuildConfig;
import org.telegram.messenger.MessagesController;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.XiaomiUtilities;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.StickerImageView;
import org.telegram.ui.LaunchActivity;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public class UpdaterUtils {

    @SuppressLint("StaticFieldLeak")
    private static AlertDialog dialog;

    // ID и @username канала с метаданными обновлений.
    // ВАЖНО: должны совпадать с tw.nekomimi.nekogram.helpers.remote.BaseRemoteHelper
    // (CHANNEL_METADATA_ID / CHANNEL_METADATA_NAME).
    private static final long UPDATE_CHANNEL_ID = 5824701028L;
    private static final String UPDATE_CHANNEL_USERNAME = "hihigramupdate";

    private static final String TAG_RELEASE = "#updateRelease";
    private static final String TAG_BETA = "#updateBeta";

    public static void getAppUpdate(Utilities.Callback2<TLRPC.TL_help_appUpdate, TLRPC.TL_error> callback) {
        requestUpdateMessages((res, err) -> {
            if (err != null || res == null) {
                callback.run(null, err);
                return;
            }
            TLRPC.TL_help_appUpdate update = null;
            try {
                update = parseUpdateResponse(res);
            } catch (Throwable t) {
                FileLog.e(t);
            }
            // Записи об обновлении нет — это НЕ ошибка, просто обновляться некуда.
            // Раньше здесь отдавалась ошибка "NO_UPDATE_METADATA", из-за чего
            // "Проверить обновления" всегда показывал диалог с ошибкой, хотя
            // в канале всё есть: сообщения там в JSON (#updateRelease/#updateBeta),
            // а парсер ждал старый формат key=value от exteraGram/Cherrygram.
            callback.run(update, null);
        });
    }

    private static void requestUpdateMessages(Utilities.Callback2<TLRPC.messages_Messages, TLRPC.TL_error> callback) {
        final int accountNum = UserConfig.selectedAccount;
        final MessagesController messagesController = MessagesController.getInstance(accountNum);
        final ConnectionsManager connectionsManager = ConnectionsManager.getInstance(accountNum);

        final TLRPC.TL_messages_getHistory request = new TLRPC.TL_messages_getHistory();
        request.peer = messagesController.getInputPeer(-UPDATE_CHANNEL_ID);
        request.offset_id = 0;
        request.limit = 20;

        final Runnable send = () -> connectionsManager.sendRequest(request, (response, error) -> {
            if (error != null || !(response instanceof TLRPC.messages_Messages)) {
                callback.run(null, error);
            } else {
                callback.run((TLRPC.messages_Messages) response, null);
            }
        });

        if (request.peer != null && request.peer.access_hash != 0) {
            AndroidUtilities.runOnUIThread(send);
            return;
        }

        final TLRPC.TL_contacts_resolveUsername resolve = new TLRPC.TL_contacts_resolveUsername();
        resolve.username = UPDATE_CHANNEL_USERNAME;
        connectionsManager.sendRequest(resolve, (response, error) -> {
            if (error == null && response instanceof TLRPC.TL_contacts_resolvedPeer) {
                final TLRPC.TL_contacts_resolvedPeer resolved = (TLRPC.TL_contacts_resolvedPeer) response;
                messagesController.putUsers(resolved.users, false);
                messagesController.putChats(resolved.chats, false);
                if (resolved.chats != null && !resolved.chats.isEmpty()) {
                    final TLRPC.TL_inputPeerChannel inputPeer = new TLRPC.TL_inputPeerChannel();
                    inputPeer.channel_id = resolved.chats.get(0).id;
                    inputPeer.access_hash = resolved.chats.get(0).access_hash;
                    request.peer = inputPeer;
                    AndroidUtilities.runOnUIThread(send);
                    return;
                }
            }
            if (error != null) {
                callback.run(null, error);
            } else {
                final TLRPC.TL_error channelError = new TLRPC.TL_error();
                channelError.code = 400;
                channelError.text = "CHANNEL_RESOLVE_FAILED";
                callback.run(null, channelError);
            }
        });
    }

    private static TLRPC.TL_help_appUpdate parseUpdateResponse(TLRPC.messages_Messages res) {
        final TLRPC.TL_help_appUpdate update = parseJsonUpdate(res);
        if (update != null) {
            return update;
        }
        return parseLegacyUpdate(res);
    }

    private static TLRPC.TL_help_appUpdate parseJsonUpdate(TLRPC.messages_Messages res) {
        final String[] tags = BuildVars.isBetaApp()
                ? new String[]{TAG_BETA, TAG_RELEASE}
                : new String[]{TAG_RELEASE, TAG_BETA};

        for (String tag : tags) {
            for (TLRPC.Message msg : res.messages) {
                if (!(msg instanceof TLRPC.TL_message) || msg.message == null || !msg.message.startsWith(tag)) {
                    continue;
                }
                try {
                    final JSONObject json = new JSONObject(msg.message.substring(tag.length()).trim());
                    final int remoteCode = json.optInt("version_code", 0);
                    final long remoteTimestamp = json.optLong("build_timestamp", 0L);
                    // Не предлагаем "обновление", которое не новее установленного.
                    final boolean newer = remoteCode > BuildConfig.VERSION_CODE
                            || (remoteCode == BuildConfig.VERSION_CODE && remoteTimestamp > BuildConfig.BUILD_TIMESTAMP);
                    if (!newer) {
                        return null;
                    }

                    final TLRPC.TL_help_appUpdate update = new TLRPC.TL_help_appUpdate();
                    update.id = msg.id;
                    update.can_not_skip = json.optBoolean("can_not_skip", false);
                    update.version = json.optString("version", null);
                    final String url = json.optString("url", "");
                    if (!TextUtils.isEmpty(url)) {
                        update.url = url;
                        update.flags |= 4;
                    }

                    final int textId = json.optInt("message", 0);
                    final int stickerId = json.optInt("sticker", 0);
                    final int documentId = getPreferredDocumentId(json.optJSONObject("document"));

                    for (TLRPC.Message item : res.messages) {
                        if (!(item instanceof TLRPC.TL_message) || item.media == null) {
                            continue;
                        }
                        final TLRPC.Document document = item.media.getDocument();
                        if (document == null) {
                            continue;
                        }
                        if (item.id == stickerId && update.sticker == null) {
                            if (MessageObject.isStickerDocument(document) || MessageObject.isAnimatedStickerDocument(document, true)) {
                                update.sticker = document;
                                update.flags |= 8;
                            }
                        } else if (item.id == documentId && update.document == null && isApk(document)) {
                            update.document = document;
                            update.flags |= 2;
                        }
                    }

                    if (textId > 0) {
                        for (TLRPC.Message item : res.messages) {
                            if (item instanceof TLRPC.TL_message && item.id == textId) {
                                update.text = item.message;
                                update.entities = item.entities;
                                break;
                            }
                        }
                    }
                    if (update.text == null) {
                        update.text = "";
                    }
                    return update;
                } catch (JSONException e) {
                    FileLog.e(e);
                }
            }
        }
        return null;
    }

    private static int getPreferredDocumentId(JSONObject documents) {
        if (documents == null) {
            return 0;
        }
        for (String abi : Build.SUPPORTED_ABIS) {
            final int id = documents.optInt(abi, 0);
            if (id > 0) {
                return id;
            }
        }
        return documents.optInt("universal", 0);
    }

    private static boolean isApk(TLRPC.Document document) {
        if (document == null || document.attributes == null) {
            return false;
        }
        boolean hasFileName = false;
        for (TLRPC.DocumentAttribute attribute : document.attributes) {
            if (attribute instanceof TLRPC.TL_documentAttributeFilename && attribute.file_name != null) {
                hasFileName = true;
                if (attribute.file_name.endsWith(".apk")) {
                    return true;
                }
            }
        }
        // У документа нет имени файла — считаем, что это тот самый apk из метаданных.
        return !hasFileName;
    }

    private static TLRPC.TL_help_appUpdate parseLegacyUpdate(TLRPC.messages_Messages res) {
        TLRPC.TL_help_appUpdate update = new TLRPC.TL_help_appUpdate();
        int documentId = -1, stickerId = -1, textId = -1;
        boolean found = false;

        for (TLRPC.Message msg : res.messages) {
            if (!(msg instanceof TLRPC.TL_message) || msg.message == null) {
                continue;
            }
            if (msg.message.startsWith("update_test") && BadgesController.INSTANCE.isDeveloper()
                    || msg.message.startsWith("update_lite_beta") && BuildVars.isBetaApp() && BuildVars.IS_LITE_VERSION
                    || msg.message.startsWith("update_lite_stable") && !BuildVars.isBetaApp() && BuildVars.IS_LITE_VERSION
                    || msg.message.startsWith("update_beta") && BuildVars.isBetaApp() && !BuildVars.IS_LITE_VERSION
                    || msg.message.startsWith("update_stable") && !BuildVars.isBetaApp() && !BuildVars.IS_LITE_VERSION) {
                String[] split = msg.message.split("\n");

                if (split.length < 6) {
                    continue;
                }

                for (String line : split) {
                    String[] keyValue = line.split("=", 2);
                    if (keyValue.length == 2) {
                        String key = keyValue[0].trim();
                        String value = keyValue[1].trim();

                        try {
                            switch (key) {
                                case "can_not_skip" -> update.can_not_skip = Boolean.parseBoolean(value);
                                case "version" -> update.version = value;
                                case "document" -> documentId = Integer.parseInt(value);
                                case "sticker" -> stickerId = Integer.parseInt(value);
                                case "text" -> textId = Integer.parseInt(value);
                            }
                        } catch (NumberFormatException e) {
                            FileLog.e(e);
                        }
                    }
                }
                update.id = msg.id;
                found = true;
                break;
            }
        }

        if (!found) {
            return null;
        }

        for (TLRPC.Message msg : res.messages) {
            if (!(msg instanceof TLRPC.TL_message)) {
                continue;
            }
            if (msg.id == textId) {
                update.entities = msg.entities;
                update.text = msg.message;
                continue;
            }
            if (msg.media == null) {
                continue;
            }
            TLRPC.Document document = msg.media.getDocument();
            if (document == null) {
                continue;
            }
            if (msg.id == documentId && isApk(document)) {
                update.document = document;
                update.flags |= 2;
                continue;
            }
            if (msg.id == stickerId && MessageObject.isStickerDocument(document)) {
                update.sticker = document;
                update.flags |= 8;
            }
        }
        if (update.text == null) {
            update.text = "";
        }
        return update;
    }

    public static void installUpdate(Activity context, TLRPC.Document document) {
        if (context == null || document == null) {
            return;
        }
        if (XiaomiUtilities.isMIUI()) {
            AndroidUtilities.openForView(document, context);
            return;
        }
        var apk = FileLoader.getInstance(UserConfig.selectedAccount).getPathToAttach(document, true);
        if (apk == null) {
            return;
        }
        if (dialog != null && dialog.isShowing()) {
            return;
        }
        showInstallDialog(context);
        Utilities.globalQueue.postRunnable(() -> {
            var receiver = register(context, () -> {
                if (dialog != null) {
                    dialog.dismiss();
                    dialog = null;
                }
            });
            installApk(context, apk);
            Intent intent = receiver.waitIntent();
            if (intent != null) {
                context.startActivity(intent);
            }
        });
    }

    private static void showInstallDialog(Activity context) {
        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(LinearLayout.VERTICAL);
        linearLayout.setLayoutParams(LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP | Gravity.LEFT, 4, 4, 4, 4));

        StickerImageView imageView = new StickerImageView(context, UserConfig.selectedAccount);
        imageView.setStickerPackName("UtyaDuckFull");
        imageView.setStickerNum(0);
        imageView.getImageReceiver().setAutoRepeat(1);
        linearLayout.addView(imageView, LayoutHelper.createLinear(160, 160, Gravity.CENTER_HORIZONTAL | Gravity.TOP, 17, 24, 17, 0));

        TextView textView = new TextView(context);
        textView.setTypeface(AndroidUtilities.getTypeface("fonts/rmedium.ttf"));
        textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        textView.setTextColor(Theme.getColor(Theme.key_dialogTextBlack));
        textView.setSingleLine(true);
        textView.setEllipsize(TextUtils.TruncateAt.END);
        textView.setText(LocaleController.getString(R.string.UpdateInstalling));
        linearLayout.addView(textView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL | Gravity.TOP, 17, 20, 17, 0));

        TextView textView2 = new TextView(context);
        textView2.setGravity(Gravity.CENTER);
        textView2.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        textView2.setTextColor(Theme.getColor(Theme.key_dialogTextGray));
        textView2.setText(Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || Settings.canDrawOverlays(context) ?
                LocaleController.getString(R.string.UpdateInstallingRelaunch) :
                LocaleController.getString(R.string.UpdateInstallingNotification));
        linearLayout.addView(textView2, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL | Gravity.TOP, 17, 4, 17, 24));

        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setView(linearLayout);
        dialog = builder.create();
        dialog.setCanceledOnTouchOutside(false);
        dialog.setCancelable(false);
        dialog.show();
    }

    private static void installApk(Activity context, File apk) {
        var flag = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE;
        var action = UpdaterUtils.class.getName();
        var intent = new Intent(action).setPackage(context.getPackageName());
        var pending = PendingIntent.getBroadcast(context, 0, intent, flag);

        var installer = context.getPackageManager().getPackageInstaller();
        var params = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
        }
        try (PackageInstaller.Session session = installer.openSession(installer.createSession(params))) {
            try (OutputStream out = session.openWrite(apk.getName(), 0, apk.length());
                 FileInputStream in = new FileInputStream(apk)) {
                transfer(in, out);
            }
            session.commit(pending.getIntentSender());
        } catch (IOException e) {
            FileLog.e(e);
            handleInstallError(context, apk, e);
        }
    }

    private static void handleInstallError(Activity context, File apk, IOException e) {
        AndroidUtilities.runOnUIThread(() -> {
            if (dialog != null) {
                dialog.dismiss();
                dialog = null;
            }
        });
        AlertsCreator.createSimpleAlert(context, LocaleController.getString(R.string.ErrorOccurred) + "\n" + e.getLocalizedMessage()).show();
        AndroidUtilities.openForView(apk, "install.apk", "application/vnd.android.package-archive", context, null, false);
    }

    private static void transfer(InputStream in, OutputStream out) throws IOException {
        int size = 8192;
        var buffer = new byte[size];
        int read;
        while ((read = in.read(buffer, 0, size)) >= 0) {
            out.write(buffer, 0, read);
        }
    }

    private static InstallReceiver register(Context context, Runnable onSuccess) {
        var receiver = new InstallReceiver(context, ApplicationLoader.getApplicationId(), onSuccess);
        ContextCompat.registerReceiver(context, receiver, new IntentFilter(UpdaterUtils.class.getName()), ContextCompat.RECEIVER_NOT_EXPORTED);
        return receiver;
    }

    private static class InstallReceiver extends BroadcastReceiver {
        private final Context context;
        private final String packageName;
        private final Runnable onSuccess;
        private final CountDownLatch latch = new CountDownLatch(1);
        private Intent intent = null;

        private InstallReceiver(Context context, String packageName, Runnable onSuccess) {
            this.context = context;
            this.packageName = packageName;
            this.onSuccess = onSuccess;
        }

        @Override
        public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_PACKAGE_ADDED.equals(i.getAction())) {
                Uri data = i.getData();
                if (data == null || onSuccess == null) return;
                String pkg = data.getSchemeSpecificPart();
                if (pkg.equals(packageName)) {
                    onSuccess.run();
                    context.unregisterReceiver(this);
                }
                return;
            }
            handlePackageInstallerResult(i);
        }

        @SuppressWarnings("fallthrough")
        private void handlePackageInstallerResult(Intent i) {
            int status = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE_INVALID);
            switch (status) {
                case PackageInstaller.STATUS_PENDING_USER_ACTION:
                    intent = IntentCompat.getParcelableExtra(i, Intent.EXTRA_INTENT, Intent.class);
                    break;
                case PackageInstaller.STATUS_FAILURE:
                case PackageInstaller.STATUS_FAILURE_BLOCKED:
                case PackageInstaller.STATUS_FAILURE_CONFLICT:
                case PackageInstaller.STATUS_FAILURE_INCOMPATIBLE:
                case PackageInstaller.STATUS_FAILURE_INVALID:
                case PackageInstaller.STATUS_FAILURE_STORAGE:
                    handleFailure(i);
                case PackageInstaller.STATUS_FAILURE_ABORTED:
                case PackageInstaller.STATUS_SUCCESS:
                default:
                    if (onSuccess != null) onSuccess.run();
                    context.unregisterReceiver(this);
            }
            latch.countDown();
        }

        private void handleFailure(Intent i) {
            int id = i.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, 0);
            if (id > 0) {
                var installer = context.getPackageManager().getPackageInstaller();
                var info = installer.getSessionInfo(id);
                if (info != null) {
                    installer.abandonSession(info.getSessionId());
                }
            }
            if (context instanceof LaunchActivity) {
                ((LaunchActivity) context).showBulletin(factory -> factory.createErrorBulletin(LocaleController.formatString(R.string.UpdateFailedToInstall, i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE))));
            }
        }

        public Intent waitIntent() {
            try {
                latch.await(5, TimeUnit.SECONDS);
            } catch (Exception ignored) {
            }
            return intent;
        }
    }

    public static class UpdateReceiver extends BroadcastReceiver {
        @SuppressWarnings("deprecation")
        @Override
        public void onReceive(Context context, Intent intent) {
            if (!Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())) return;

            var packageName = context.getPackageName();
            var installer = context.getPackageManager().getInstallerPackageName(packageName);
            if (!packageName.equals(installer)) return;

            launchApp(context);
        }

        private void launchApp(Context context) {
            var startIntent = new Intent(context, LaunchActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || Settings.canDrawOverlays(context)) {
                context.startActivity(startIntent);
            } else {
                showNotification(context, startIntent);
            }
        }

        private void showNotification(Context context, Intent startIntent) {
            var channel = new NotificationChannelCompat.Builder("updated", NotificationManagerCompat.IMPORTANCE_HIGH)
                    .setName(LocaleController.getString(R.string.UpdateApp))
                    .setLightsEnabled(false)
                    .setVibrationEnabled(false)
                    .setSound(null, null)
                    .build();
            var notificationManager = NotificationManagerCompat.from(context);
            notificationManager.createNotificationChannel(channel);
            var pendingIntent = PendingIntent.getActivity(context, 0, startIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            notificationManager.notify(8732833,
                    new NotificationCompat.Builder(context, "updated")
                            .setSmallIcon(IconManager.getNotificationIcon())
                            .setColor(AppUtils.getNotificationColor())
                            .setShowWhen(false)
                            .setContentText(LocaleController.getString(R.string.UpdateInstalledNotification))
                            .setCategory(NotificationCompat.CATEGORY_STATUS)
                            .setContentIntent(pendingIntent)
                            .build());
        }
    }
}
