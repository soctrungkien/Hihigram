package app.exteraless.chats;

import android.content.Context;
import android.text.TextUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.hihigram.HihigramUid;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * User id lookup used by sticker/emoji pack popups. Resolution is direct
 * (in-memory, local database, users.getUsers, then resolvePhone fallback) and
 * never depends on @usinfobot or any other helper bot.
 */
public final class UserLookup {

    private static final Pattern ID_LINE = Pattern.compile("^[^\\p{L}\\d-]*(-?\\d{1,19})$");
    private static final Pattern USERNAME_LINE = Pattern.compile("^[^\\p{L}\\d@]*@([A-Za-z\\d_]{4,32})");

    public interface Callback {
        void run(TLRPC.User user, boolean needsStart);
    }

    public static final class Info {
        public final String username;
        public final TLRPC.User user;
        public final boolean needsStart;

        private Info(String username, TLRPC.User user, boolean needsStart) {
            this.username = username;
            this.user = user;
            this.needsStart = needsStart;
        }
    }

    private UserLookup() {
    }

    /** Kept for compatibility with old inline bot responses; new lookups do not call it. */
    public static Info parse(TLRPC.messages_BotResults results, long userId) {
        if (results == null) {
            return null;
        }
        boolean found = false;
        String username = null;
        for (TLRPC.BotInlineResult result : results.results) {
            if (result == null || result.send_message == null || TextUtils.isEmpty(result.send_message.message)) {
                continue;
            }
            long id = 0;
            String name = null;
            for (String raw : result.send_message.message.split("\n")) {
                String line = raw.replaceAll("\\p{C}", "").trim();
                Matcher matcher = ID_LINE.matcher(line);
                if (id == 0 && matcher.matches()) {
                    id = toLong(matcher.group(1));
                    continue;
                }
                matcher = USERNAME_LINE.matcher(line);
                if (name == null && matcher.find()) {
                    name = matcher.group(1);
                }
            }
            if (id == userId) {
                found = true;
                username = name;
                break;
            }
        }
        TLRPC.User user = null;
        for (TLRPC.User candidate : results.users) {
            if (candidate != null && candidate.id == userId && !candidate.min && candidate.access_hash != 0) {
                user = candidate;
            }
        }
        if (found || user != null) {
            return new Info(username, user, false);
        }
        if (results.switch_pm != null) {
            return new Info(null, null, true);
        }
        return null;
    }

    private static long toLong(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static Runnable find(int account, long userId, Callback callback) {
        final boolean[] cancelled = {false};
        HihigramUid.resolve(account, userId, user -> {
            if (!cancelled[0] && callback != null) {
                callback.run(user, false);
            }
        });
        return () -> cancelled[0] = true;
    }

    public static void show(Context context, int account, Theme.ResourcesProvider resourcesProvider,
                            long userId, Utilities.Callback<TLRPC.User> onResult) {
        if (context == null) {
            return;
        }
        TLRPC.User known = userId > 0 ? MessagesController.getInstance(account).getUser(userId) : null;
        if (known != null && !known.min) {
            onResult.run(known);
            return;
        }
        new Session(context, account, resourcesProvider, userId, onResult).run();
    }

    private static final class Session {
        private final Context context;
        private final int account;
        private final Theme.ResourcesProvider resourcesProvider;
        private final long userId;
        private final Utilities.Callback<TLRPC.User> onResult;
        private AlertDialog progress;
        private Runnable cancel;
        private boolean cancelled;

        Session(Context context, int account, Theme.ResourcesProvider resourcesProvider,
                long userId, Utilities.Callback<TLRPC.User> onResult) {
            this.context = context;
            this.account = account;
            this.resourcesProvider = resourcesProvider;
            this.userId = userId;
            this.onResult = onResult;
        }

        void run() {
            if (cancelled) {
                return;
            }
            showProgress(300);
            cancel = find(account, userId, (user, needsStart) -> {
                if (cancelled) {
                    return;
                }
                dismissProgress();
                onResult.run(user);
            });
        }

        private void showProgress(long delay) {
            if (progress != null) {
                return;
            }
            progress = new AlertDialog(context, AlertDialog.ALERT_TYPE_SPINNER, resourcesProvider);
            progress.setOnCancelListener(dialog -> {
                cancelled = true;
                if (cancel != null) {
                    cancel.run();
                }
            });
            if (delay > 0) {
                progress.showDelayed(delay);
            } else {
                progress.show();
            }
        }

        private void dismissProgress() {
            if (progress != null) {
                progress.dismiss();
                progress = null;
            }
        }
    }
}
