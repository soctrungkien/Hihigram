package org.telegram.messenger;
import org.telegram.tgnet.TLRPC;
public class MessageObject {
public int currentAccount; public TLRPC.Document document; public TLRPC.Message messageOwner = new TLRPC.Message();
public boolean encrypt;
public boolean shouldEncryptPhotoOrVideo() { return encrypt; }
public TLRPC.Document getDocument() { return document; }
public static boolean isVoiceDocument(TLRPC.Document d) { return d.voice; }
public static boolean isVideoDocument(TLRPC.Document d) { return d.video; }
public static boolean isRoundVideoDocument(TLRPC.Document d) { return d.round; }
}
