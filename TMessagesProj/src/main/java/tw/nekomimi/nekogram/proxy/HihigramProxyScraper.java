package tw.nekomimi.nekogram.proxy;

import android.net.Uri;
import android.text.TextUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.utils.proxy.ProxySettings;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads recent posts from the public {@code @ProxyMTProto} channel and turns
 * shared proxy links into {@link ProxySettings} objects.
 *
 * <p>No proxy secret is ever written to logs.</p>
 */
public final class HihigramProxyScraper {

    private static final String CHANNEL_USERNAME = "ProxyMTProto";
    private static final int MAX_FETCH_LIMIT = 100;

    private static final Pattern PROXY_LINK = Pattern.compile(
            "(?:tg://proxy\\?|https?://(?:www\\.)?(?:t\\.me|telegram\\.me)/proxy\\?)[^\\s<>\"'()\\[\\]]+",
            Pattern.CASE_INSENSITIVE);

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
                    collectLinks(message.message, message.entities, unique, proxies);
                    if (message.media != null && message.media.captionLegacy != null) {
                        collectLinks(message.media.captionLegacy, message.entities, unique, proxies);
                    }
                }
                final int scannedCount = scanned;
                AndroidUtilities.runOnUIThread(() -> callback.onSuccess(proxies, scannedCount));
            });
        });
    }

    private static void collectLinks(String text, ArrayList<TLRPC.MessageEntity> entities,
                                     HashSet<ProxySettings> unique, ArrayList<ProxySettings> out) {
        if (!TextUtils.isEmpty(text)) {
            Matcher matcher = PROXY_LINK.matcher(text.replace("&amp;", "&"));
            while (matcher.find()) {
                addLink(stripTrailingPunctuation(matcher.group()), unique, out);
            }
        }
        if (entities != null) {
            for (int i = 0; i < entities.size(); i++) {
                TLRPC.MessageEntity entity = entities.get(i);
                if (entity instanceof TLRPC.TL_messageEntityTextUrl && !TextUtils.isEmpty(entity.url)) {
                    addLink(entity.url.replace("&amp;", "&"), unique, out);
                }
            }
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
        final Uri uri = Uri.parse(link);
        final String server = uri.getQueryParameter("server");
        final String secret = uri.getQueryParameter("secret");
        if (TextUtils.isEmpty(server) || TextUtils.isEmpty(secret)) {
            return;
        }
        final int port;
        try {
            port = Integer.parseInt(uri.getQueryParameter("port"));
        } catch (Exception ignored) {
            return;
        }
        if (port <= 0 || port > 65535) {
            return;
        }
        final ProxySettings settings = ProxySettings.builder()
                .setType(ProxySettings.Type.MTPROTO)
                .setAddress(server.trim())
                .setPort(port)
                .setSecret(secret.trim())
                .build();
        if (!settings.isValid()) {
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
