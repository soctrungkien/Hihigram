package org.telegram.tgnet;
public class TLRPC {
public static class Document { public long size, id; public int dc_id; public byte[] key; public String localPath, mime_type; public boolean voice, video, round; }
public static class Message { public String attachPath; }
}
