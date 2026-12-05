package org.telegram.messenger;
import org.telegram.tgnet.TLRPC;
public class MessageObject {
    public TLRPC.Message messageOwner=new TLRPC.Message(); public int currentAccount,localType;
    public boolean scheduled,scheduledSent,isReactionPush,isStoryReactionPush,isStoryPush,isStoryPushHidden,isLiveStoryPush,isStoryMentionPush,isOauthPush,localEdit,imported;
    public String localUserName, localName; public CharSequence messageText;
    public int getId() { return messageOwner.id; }
    public long getDialogId() { return messageOwner.dialog_id; }
    public long getFromChatId() { return messageOwner.from; }
    public boolean isOutOwner() { return messageOwner.out; }
    public boolean isImportedForward() { return imported; }
    public boolean isFcmMessage() { return localType!=0; }
}
