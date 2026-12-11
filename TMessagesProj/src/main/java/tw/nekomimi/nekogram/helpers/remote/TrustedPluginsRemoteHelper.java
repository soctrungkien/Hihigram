package tw.nekomimi.nekogram.helpers.remote;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Recognized publisher lists, NOT file signatures or malware verdicts.
 *
 * Transport/schema references:
 * exteraSquad/exteraGram: RemoteUtils.java (remote_config / trusted_plugins=[ids]).
 * Keeperorowner/NagramXF: BaseRemoteHelper.java / TrustedPluginsRemoteHelper.java
 * (#trusted_plugins followed by JSON). Do not repoint Hihigram's shared metadata helper.
 */
public final class TrustedPluginsRemoteHelper {
    private static final long REFRESH_MS = 60 * 60 * 1000L;
    private static final long CACHE_MS = 24 * 60 * 60 * 1000L;
    private static final int REQUEST_TIMEOUT_MS = 15_000;
    private static final Source EXTERA = new Source("exteraGram", 2227431611L, "XS6GEcz5ZXMu82UvXQc", 2562664432L, false);
    private static final Source NAGRAM = new Source("Hihigram", 3499386246L, "nagram_fork_remote_metadata", 4422962060L, true);
    private static final Source[] SOURCES = {EXTERA, NAGRAM};
    private static final TrustedPluginsRemoteHelper INSTANCE = new TrustedPluginsRemoteHelper();
    private final Set<String> inFlight = ConcurrentHashMap.newKeySet();
    private final ConcurrentHashMap<String, Long> attemptedAt = new ConcurrentHashMap<>();

    private static final class Source {
        final String name;
        final long id;
        final String username;
        final long bundledId;
        final boolean jsonTag;
        volatile Set<Long> cached;
        volatile long cachedAt;

        Source(String name, long id, String username, long bundledId, boolean jsonTag) {
            this.name = name;
            this.id = id;
            this.username = username;
            this.bundledId = bundledId;
            this.jsonTag = jsonTag;
        }
    }

    private TrustedPluginsRemoteHelper() {
    }

    public static TrustedPluginsRemoteHelper getInstance() {
        return INSTANCE;
    }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("hihigram_plugin_source_lists", Context.MODE_PRIVATE);
    }

    public void preload() {
        preload(UserConfig.selectedAccount);
    }

    public void preload(int account) {
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT || !UserConfig.getInstance(account).isClientActivated()) {
            return;
        }
        for (Source source : SOURCES) {
            readCache(source);
            AndroidUtilities.runOnUIThread(() -> refresh(source, account));
        }
    }

    /** Source names only; use recognitionParts for localized cache/fallback disclosure. */
    public String recognition(long channelId, int account) {
        String[] parts = recognitionParts(channelId, account);
        String names = parts[0].isEmpty() ? parts[1] : parts[1].isEmpty() ? parts[0] : parts[0] + ", " + parts[1];
        return names.isEmpty() ? null : names;
    }

    /** [cached upstream lists, bundled fallback IDs]; neither authenticates plugin bytes. */
    public String[] recognitionParts(long channelId, int account) {
        StringBuilder cached = new StringBuilder();
        StringBuilder bundled = new StringBuilder();
        if (channelId > 0 && account >= 0 && account < UserConfig.MAX_ACCOUNT_COUNT
                && UserConfig.getInstance(account).isClientActivated()) {
            preload(account);
            long now = System.currentTimeMillis();
            for (Source source : SOURCES) {
                Set<Long> ids = source.cached;
                boolean current = ids != null && now >= source.cachedAt && now - source.cachedAt < CACHE_MS;
                if (!(current ? ids.contains(channelId) : channelId == source.bundledId)) continue;
                StringBuilder names = current ? cached : bundled;
                if (names.length() > 0) names.append(", ");
                names.append(source.name);
            }
        }
        return new String[]{cached.toString(), bundled.toString()};
    }

    public boolean isTrusted(long channelId, Set<Long> defaults) {
        // Retain the old API; arbitrary caller defaults must not grant recognition.
        return recognition(channelId, UserConfig.selectedAccount) != null;
    }

    private void readCache(Source source) {
        if (source.cached != null) return;
        synchronized (source) {
            if (source.cached != null) return;
            String text = prefs().getString(source.name, null);
            if (text == null) return;
            try {
                Set<Long> parsed = parseIds(new JSONArray(text));
                if (parsed != null) {
                    source.cachedAt = prefs().getLong(source.name + "_time", 0);
                    source.cached = parsed;
                }
            } catch (Exception ignored) {
                // A corrupt cache cannot add recognized publishers.
            }
        }
    }

    private void refresh(Source source, int account) {
        if (!UserConfig.getInstance(account).isClientActivated()) return;
        String key = source.name + "_" + account;
        long now = System.currentTimeMillis();
        Long last = attemptedAt.get(key);
        if (last != null && now >= last && now - last < REFRESH_MS || !inFlight.add(key)) return;
        attemptedAt.put(key, now);
        final long clientId = UserConfig.getInstance(account).getClientUserId();
        final AtomicBoolean finished = new AtomicBoolean();
        final int[] requestId = {0};
        final Runnable timeout = () -> {
            if (finished.compareAndSet(false, true)) {
                inFlight.remove(key);
                ConnectionsManager.getInstance(account).cancelRequest(requestId[0], true);
            }
        };
        AndroidUtilities.runOnUIThread(timeout, REQUEST_TIMEOUT_MS);
        MessagesController controller = MessagesController.getInstance(account);
        java.util.function.Consumer<TLRPC.Chat> search = chat -> {
            if (finished.get()) return;
            if (chat == null || chat.id != source.id || chat.access_hash == 0) {
                finished.set(true);
                inFlight.remove(key);
                AndroidUtilities.cancelRunOnUIThread(timeout);
                return;
            }
            TLRPC.TL_messages_search request = new TLRPC.TL_messages_search();
            request.peer = MessagesController.getInputPeer(chat);
            request.q = source.jsonTag ? "#trusted_plugins" : "remote_config";
            request.filter = new TLRPC.TL_inputMessagesFilterEmpty();
            request.limit = 20;
            requestId[0] = ConnectionsManager.getInstance(account).sendRequest(request, (response, error) -> {
                if (!finished.compareAndSet(false, true)) return;
                inFlight.remove(key);
                AndroidUtilities.cancelRunOnUIThread(timeout);
                if (error != null || !(response instanceof TLRPC.messages_Messages)
                        || clientId != UserConfig.getInstance(account).getClientUserId()
                        || !UserConfig.getInstance(account).isClientActivated()) return;
                TLRPC.messages_Messages messages = (TLRPC.messages_Messages) response;
                // Use only the latest well-formed list. Unioning historic versions resurrects revoked IDs.
                TLRPC.Message latest = null;
                for (TLRPC.Message message : messages.messages) {
                    if (message.peer_id == null || message.peer_id.channel_id != source.id || message.fwd_from != null) continue;
                    String prefix = source.jsonTag ? "#trusted_plugins" : "remote_config";
                    if (message.message == null || !message.message.startsWith(prefix) || message.message.length() > 64 * 1024) continue;
                    if (latest == null || message.id > latest.id) latest = message;
                }
                if (latest == null) return;
                Set<Long> ids = parseMessage(source, latest.message);
                if (ids == null) return;
                source.cachedAt = System.currentTimeMillis();
                source.cached = ids;
                JSONArray array = new JSONArray();
                for (long id : ids) array.put(id);
                prefs().edit().putString(source.name, array.toString()).putLong(source.name + "_time", source.cachedAt).apply();
                AndroidUtilities.runOnUIThread(() -> {
                    for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
                        if (UserConfig.getInstance(a).isClientActivated()) {
                            NotificationCenter.getInstance(a).postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_EMOJI_STATUS);
                        }
                    }
                });
            });
        };
        TLRPC.Chat cached = controller.getChat(source.id);
        if (cached != null && cached.access_hash != 0) {
            search.accept(cached);
        } else if (source == EXTERA) {
            // Upstream supplies an invite hash, not a username. Checking an invite is
            // read-only: it never joins/imports it. Only Already/Peek provide a peer with
            // an access hash; a preview without that peer cannot authorize metadata reads.
            TLRPC.TL_messages_checkChatInvite request = new TLRPC.TL_messages_checkChatInvite();
            request.hash = source.username;
            requestId[0] = ConnectionsManager.getInstance(account).sendRequest(request, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
                TLRPC.Chat match = null;
                if (!finished.get() && clientId == UserConfig.getInstance(account).getClientUserId()
                        && UserConfig.getInstance(account).isClientActivated()
                        && (response instanceof TLRPC.TL_chatInviteAlready || response instanceof TLRPC.TL_chatInvitePeek)) {
                    TLRPC.Chat chat = ((TLRPC.ChatInvite) response).chat;
                    if (chat != null && chat.id == source.id && chat.access_hash != 0) {
                        match = chat;
                        controller.putChat(chat, false);
                        java.util.ArrayList<TLRPC.Chat> chats = new java.util.ArrayList<>();
                        chats.add(chat);
                        MessagesStorage.getInstance(account).putUsersAndChats(null, chats, false, true);
                    }
                }
                search.accept(match);
            }));
        } else {
            // Exact upstream channel identity, pinned by numeric ID; never join a channel
            // or trust a renamed username which resolves to another channel.
            TLRPC.TL_contacts_resolveUsername request = new TLRPC.TL_contacts_resolveUsername();
            request.username = source.username;
            requestId[0] = ConnectionsManager.getInstance(account).sendRequest(request, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
                TLRPC.Chat match = null;
                if (!finished.get() && clientId == UserConfig.getInstance(account).getClientUserId()
                        && response instanceof TLRPC.TL_contacts_resolvedPeer) {
                    TLRPC.TL_contacts_resolvedPeer resolved = (TLRPC.TL_contacts_resolvedPeer) response;
                    for (TLRPC.Chat chat : resolved.chats) if (chat.id == source.id) match = chat;
                    if (match != null) {
                        controller.putChats(resolved.chats, false);
                        MessagesStorage.getInstance(account).putUsersAndChats(resolved.users, resolved.chats, false, true);
                    }
                }
                search.accept(match);
            }));
        }
    }

    private static Set<Long> parseMessage(Source source, String text) {
        try {
            if (source.jsonTag) {
                JSONObject json = new JSONObject(text.substring("#trusted_plugins".length()).trim());
                Object value = json.has("trusted_plugins") ? json.opt("trusted_plugins") : json.opt("ids");
                if (value instanceof JSONArray) return parseIds((JSONArray) value);
                if (value instanceof String) {
                    String list = ((String) value).trim();
                    return parseIds(new JSONArray(list.startsWith("[") ? list : "[" + list + "]"));
                }
            } else {
                for (String line : text.split("\n")) {
                    String[] pair = line.split("=", 2);
                    if (pair.length == 2 && "trusted_plugins".equals(pair[0].trim())) {
                        return parseIds(new JSONArray(pair[1].trim()));
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static Set<Long> parseIds(JSONArray array) {
        if (array.length() > 2000) return null;
        HashSet<Long> ids = new HashSet<>();
        for (int i = 0; i < array.length(); i++) {
            String value = String.valueOf(array.opt(i));
            if (TextUtils.isEmpty(value) || !value.matches("[1-9][0-9]{0,14}")) return null;
            try {
                ids.add(Long.parseLong(value));
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return Collections.unmodifiableSet(ids);
    }
}
