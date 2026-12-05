package org.telegram.tgnet;

/** Minimal state carriers; no serialization, networking, or Telegram model behavior. */
public class TLRPC {
    public static class User {
        public long id;
        public boolean min, deleted, botForum, reply, anonymous;
    }

    public static class Chat {
        public long id;
        public long access_hash = 1;
        public boolean min, left, kicked, deactivated, forum, mono, community, channel;
        public Object migrated_to;
    }

    public static class Peer {
        public long user_id, chat_id, channel_id;
    }

    public static abstract class Dialog {
        public long id;
        public Peer peer;
        public int top_message, last_message_date, unread_count;
        public boolean unread_mark;
    }

    public static class TL_dialog extends Dialog {
    }

    public static class TL_dialogFolder extends Dialog {
    }
}
