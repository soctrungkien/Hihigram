package tw.nekomimi.nekogram.proxy;

import android.net.Uri;
import android.text.TextUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_keyboard;
import org.telegram.utils.proxy.ProxySettings;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads recent posts from the public {@code @ProxyMTProto} channel and turns
 * shared proxy links into {@link ProxySettings} objects.
 *
 * <p>Posts may contain a proxy link ({@code tg://proxy?...}), a plain-text
 * "Server / Port / Secret" block or a "Connect" inline button, so all three
 * forms are parsed.</p>
 *
 * <p>No proxy secret is ever written to logs.</p>
 */
public final class HihigramProxyScraper {

    private static final String CHANNEL_USERNAME = "ProxyMTProto";
    private static final int MAX_FETCH_LIMIT = 100;

    private static final Pattern PROXY_LINK = Pattern.compile(
            "(?:tg://proxy\\?|(?:https?://)?(?:www\\.)?(?:t\\.me|telegram\\.me|telegram\\.dog)/proxy\\?)[^\\s<>\"'()\\[\\]]+",
            Pattern.CASE_INSENSITIVE);

    /** Plain-text posts look like "Server: gram.blog Port: 443 Secret: ee69...". */
    private static final Pattern TEXT_PROXY = Pattern.compile(
            "server\\s*[:：]\\s*(\\S+?).{0,120}?port\\s*[:：]\\s*(\\d{1,5}).{0,120}?secret\\s*[:：]\\s*([^\\s@]+)",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    private static final Pattern HOST = Pattern.compile("[A-Za-z0-9](?:[A-Za-z0-9.-]*[A-Za-z0-9])?");
    private static final Pattern SECRET = Pattern.compile("[A-Za-z0-9+/=_-]{8,}");

    private HihigramProxyScraper() {
    }

    public interface Callback {
        void onSuccess(ArrayList<ProxySettings> proxies, int scannedMessages);

        void onError(String error);
    }

    public static void fetch(int account, int requestedLimit, Callback callback) {
        final int limit = Math.max(1, Math.min(requestedLimit, MAX_FETCH_LIMIT));
        final TLRPC.TL_contacts_resolveUsername resolve = new TLRPC.TL_contacts_resolveUsername();
        resolve.username = CHANNEL_USERNAME;
        ConnectionsManager.getInstance(account).sendRequest(resolve, (response, error) -> {
            if (error != null) {
                fail(callback, error.text);
                return;
            }
            if (!(response instanceof TLRPC.TL_contacts_resolvedPeer)) {
                fail(callback, null);
                return;
            }

            final TLRPC.TL_contacts_resolvedPeer resolved = (TLRPC.TL_contacts_resolvedPeer) response;
            final MessagesController messagesController = MessagesController.getInstance(account);
            messagesController.putUsers(resolved.users, false);
            messagesController.putChats(resolved.chats, false);
            MessagesStorage.getInstance(account).putUsersAndChats(resolved.users, resolved.chats, false, true);

            TLRPC.Chat channel = null;
            final long channelId = resolved.peer != null ? resolved.peer.channel_id : 0;
            for (int i = 0; i < resolved.chats.size(); i++) {
                TLRPC.Chat chat = resolved.chats.get(i);
                if (chat != null && chat.id == channelId && chat.access_hash != 0) {
                    channel = chat;
                    break;
                }
            }
            if (channel == null) {
                fail(callback, null);
                return;
            }

            final TLRPC.TL_inputPeerChannel peer = new TLRPC.TL_inputPeerChannel();
            peer.channel_id = channel.id;
            peer.access_hash = channel.access_hash;

            final TLRPC.TL_messages_getHistory req = new TLRPC.TL_messages_getHistory();
            req.peer = peer;
            req.offset_id = 0;
            req.offset_date = 0;
            req.add_offset = 0;
            req.limit = limit;
            req.max_id = 0;
            req.min_id = 0;
            req.hash = 0;

            ConnectionsManager.getInstance(account).sendRequest(req, (historyResponse, historyError) -> {
                if (historyError != null) {
                    fail(callback, historyError.text);
                    return;
                }
                if (!(historyResponse instanceof TLRPC.messages_Messages)) {
                    fail(callback, null);
                    return;
                }

                final TLRPC.messages_Messages result = (TLRPC.messages_Messages) historyResponse;
                final ArrayList<ProxySettings> proxies = new ArrayList<>();
                final HashSet<ProxySettings> unique = new HashSet<>();
                int scanned = 0;
                for (int i = 0; i < result.messages.size(); i++) {
                    TLRPC.Message message = result.messages.get(i);
                    scanned++;
                    collectMessage(message, unique, proxies);
                }
                final int scannedCount = scanned;
                AndroidUtilities.runOnUIThread(() -> callback.onSuccess(proxies, scannedCount));
            });
        });
    }

    private static void collectMessage(TLRPC.Message message,
                                       HashSet<ProxySettings> unique, ArrayList<ProxySettings> out) {
        if (message == null) {
            return;
        }
        collectText(message.message, message.entities, unique, out);
        if (message.media != null) {
            collectText(message.media.captionLegacy, message.entities, unique, out);
            if (message.media.webpage != null) {
                addLink(message.media.webpage.url, unique, out);
            }
        }
        collectButtons(message.reply_markup, unique, out);
    }

    private static void collectText(String text, ArrayList<TLRPC.MessageEntity> entities,
                                    HashSet<ProxySettings> unique, ArrayList<ProxySettings> out) {
        if (!TextUtils.isEmpty(text)) {
            final String normalized = text.replace("&amp;", "&");
            final Matcher linkMatcher = PROXY_LINK.matcher(normalized);
            while (linkMatcher.find()) {
                addLink(stripTrailingPunctuation(linkMatcher.group()), unique, out);
            }
            final Matcher textMatcher = TEXT_PROXY.matcher(normalized);
            while (textMatcher.find()) {
                addProxy(textMatcher.group(1), textMatcher.group(2), textMatcher.group(3), unique, out);
            }
        }
        if (entities != null) {
            for (int i = 0; i < entities.size(); i++) {
                TLRPC.MessageEntity entity = entities.get(i);
                if (entity instanceof TLRPC.TL_messageEntityTextUrl && !TextUtils.isEmpty(entity.url)) {
                    addLink(entity.url.replace("&amp;", "&"), unique, out);
                } else if (entity instanceof TLRPC.TL_messageEntityUrl && !TextUtils.isEmpty(text)
                        && entity.offset >= 0 && entity.length > 0
                        && entity.offset + entity.length <= text.length()) {
                    addLink(text.substring(entity.offset, entity.offset + entity.length), unique, out);
                }
            }
        }
    }

    private static void collectButtons(TLRPC.ReplyMarkup markup,
                                       HashSet<ProxySettings> unique, ArrayList<ProxySettings> out) {
        if (markup instanceof TLRPC.TL_replyInlineMarkup) {
            for (TL_keyboard.KeyboardInlineButtonRow row : ((TLRPC.TL_replyInlineMarkup) markup).rows) {
                if (row == null) {
                    continue;
                }
                for (TL_keyboard.KeyboardInlineButton button : row.buttons) {
                    collectButtonType(button == null ? null : button.type, unique, out);
                }
            }
        } else if (markup instanceof TLRPC.TL_replyKeyboardMarkup) {
            for (TL_keyboard.KeyboardButtonRow row : ((TLRPC.TL_replyKeyboardMarkup) markup).rows) {
                if (row == null) {
                    continue;
                }
                for (TL_keyboard.KeyboardButton button : row.buttons) {
                    collectButtonType(button == null ? null : button.type, unique, out);
                }
            }
        }
    }

    private static void collectButtonType(Object type,
                                          HashSet<ProxySettings> unique, ArrayList<ProxySettings> out) {
        String url = null;
        if (type instanceof TL_keyboard.TL_inlineButtonTypeUrl) {
            url = ((TL_keyboard.TL_inlineButtonTypeUrl) type).url;
        } else if (type instanceof TL_keyboard.TL_inlineButtonTypeWebView) {
            url = ((TL_keyboard.TL_inlineButtonTypeWebView) type).url;
        } else if (type instanceof TL_keyboard.TL_inlineButtonTypeUrlAuth) {
            url = ((TL_keyboard.TL_inlineButtonTypeUrlAuth) type).url;
        } else if (type instanceof TL_keyboard.TL_buttonTypeSimpleWebView) {
            url = ((TL_keyboard.TL_buttonTypeSimpleWebView) type).url;
        }
        if (!TextUtils.isEmpty(url)) {
            addLink(url.replace("&amp;", "&"), unique, out);
        }
    }

    private static String stripTrailingPunctuation(String link) {
        int end = link.length();
        while (end > 0 && ".,;:!?\\)]}+".indexOf(link.charAt(end - 1)) >= 0) {
            end--;
        }
        return link.substring(0, end);
    }

    private static void addLink(String link, HashSet<ProxySettings> unique, ArrayList<ProxySettings> out) {
        if (TextUtils.isEmpty(link)) {
            return;
        }
        try {
            add(ProxySettings.fromUri(Uri.parse(stripTrailingPunctuation(link.replace("&amp;", "&")))), unique, out);
        } catch (Exception ignored) {
        }
    }

    private static void addProxy(String server, String portValue, String secret,
                                 HashSet<ProxySettings> unique, ArrayList<ProxySettings> out) {
        final String address = normalizeHost(server);
        if (address == null) {
            return;
        }
        final int port;
        try {
            port = Integer.parseInt(portValue);
        } catch (Exception ignored) {
            return;
        }
        if (port <= 0 || port > 65535) {
            return;
        }
        final String normalizedSecret = normalizeSecret(secret);
        if (normalizedSecret == null) {
            return;
        }
        add(ProxySettings.builder()
                .setType(ProxySettings.Type.MTPROTO)
                .setAddress(address)
                .setPort(port)
                .setSecret(normalizedSecret)
                .build(), unique, out);
    }

    private static String normalizeHost(String server) {
        if (server == null) {
            return null;
        }
        String value = server.trim();
        while (value.endsWith(".")) {
            value = value.substring(0, value.length() - 1);
        }
        if (value.isEmpty() || value.equalsIgnoreCase("unknown") || value.equalsIgnoreCase("none")
                || !HOST.matcher(value).matches()) {
            return null;
        }
        return value;
    }

    private static String normalizeSecret(String secret) {
        if (secret == null) {
            return null;
        }
        int end = secret.length();
        while (end > 0 && ".,;:!?)]}\"'".indexOf(secret.charAt(end - 1)) >= 0) {
            end--;
        }
        final String value = secret.substring(0, end);
        return SECRET.matcher(value).matches() ? value : null;
    }

    private static void add(ProxySettings settings, HashSet<ProxySettings> unique, ArrayList<ProxySettings> out) {
        if (settings == null || !settings.isValid() || TextUtils.isEmpty(settings.getSecret())) {
            return;
        }
        if (unique.add(settings)) {
            out.add(settings);
        }
    }

    private static void fail(Callback callback, String error) {
        final String message = TextUtils.isEmpty(error) ? null : error;
        AndroidUtilities.runOnUIThread(() -> callback.onError(message));
    }
}
