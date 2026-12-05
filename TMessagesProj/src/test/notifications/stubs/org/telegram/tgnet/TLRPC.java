package org.telegram.tgnet;
public class TLRPC {
    public static class Message { public int id,date,edit_date; public long dialog_id,from; public boolean out,from_scheduled,mentioned; public String message=""; public MessageAction action; }
    public static class MessageAction {}
    public static class TL_messageActionEmpty extends MessageAction {}
    public static class TL_messageActionLoginUnknownLocation extends MessageAction {}
}
