package org.telegram.messenger;
public class DialogObject { public static boolean isEncryptedDialog(long id) { return id>0 && (id&0xffffffffL)==0; } }
