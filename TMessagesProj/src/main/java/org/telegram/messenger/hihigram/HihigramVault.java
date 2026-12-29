package org.telegram.messenger.hihigram;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.text.TextUtils;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.List;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

import tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys;
import tw.nekomimi.nekogram.hihigram.HihigramPrefs;

/**
 * Encrypted local archive for deleted/edited messages (P1-3).
 * Payload is JSON encrypted with AES-256/GCM using an Android Keystore key.
 */
public final class HihigramVault {
    private static final Object LOCK = new Object();
    private static final String KEY_ALIAS = "HihigramVaultKey";
    private static final String FILE_NAME = "hihigram_vault.dat";
    private static final int IV_LENGTH = 12;
    private static final int MAX_ENTRIES = 3000;

    public static final class Entry {
        public String type = "deleted";
        public int account;
        public long dialogId;
        public int messageId;
        public long date;
        public String from = "";
        public String text = "";
        public String metadata = "";
    }

    private HihigramVault() {
    }

    public static boolean isEnabled() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.VAULT_ENABLED, false);
    }

    public static boolean captureDeleted() {
        return isEnabled() && HihigramPrefs.getBool(HihigramFeatureKeys.VAULT_CAPTURE_DELETED, true);
    }

    public static boolean captureEdited() {
        return isEnabled() && HihigramPrefs.getBool(HihigramFeatureKeys.VAULT_CAPTURE_EDITED, true);
    }

    public static boolean captureMedia() {
        return isEnabled() && HihigramPrefs.getBool(HihigramFeatureKeys.VAULT_CAPTURE_MEDIA, false);
    }

    public static boolean lockOnOpen() {
        return HihigramPrefs.getBool(HihigramFeatureKeys.VAULT_LOCK_ON_OPEN, false);
    }

    public static int autoLockMinutes() {
        return Math.max(0, Math.min(1440, HihigramPrefs.getInt(HihigramFeatureKeys.VAULT_AUTO_LOCK_MINUTES, 5)));
    }

    private static File vaultFile() {
        if (ApplicationLoader.applicationContext == null) {
            return null;
        }
        return new File(ApplicationLoader.applicationContext.getFilesDir(), FILE_NAME);
    }

    private static SecretKey getOrCreateKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);
        if (keyStore.containsAlias(KEY_ALIAS)) {
            return (SecretKey) keyStore.getKey(KEY_ALIAS, null);
        }
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        return generator.generateKey();
    }

    private static byte[] encrypt(String json) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey());
        byte[] iv = cipher.getIV();
        byte[] encrypted = cipher.doFinal(json.getBytes(StandardCharsets.UTF_8));
        byte[] out = new byte[IV_LENGTH + encrypted.length];
        System.arraycopy(iv, 0, out, 0, IV_LENGTH);
        System.arraycopy(encrypted, 0, out, IV_LENGTH, encrypted.length);
        return out;
    }

    private static String decrypt(byte[] data) throws Exception {
        if (data == null || data.length <= IV_LENGTH) {
            return "[]";
        }
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), new GCMParameterSpec(128, data, 0, IV_LENGTH));
        byte[] plain = cipher.doFinal(data, IV_LENGTH, data.length - IV_LENGTH);
        return new String(plain, StandardCharsets.UTF_8);
    }

    private static JSONArray readArray() {
        File file = vaultFile();
        if (file == null || !file.exists() || file.length() == 0) {
            return new JSONArray();
        }
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] data = new byte[(int) file.length()];
            int read = in.read(data);
            if (read <= 0) {
                return new JSONArray();
            }
            String json = decrypt(data);
            return new JSONArray(json);
        } catch (Exception e) {
            FileLog.e(e);
            return new JSONArray();
        }
    }

    private static boolean writeArray(JSONArray array) {
        File file = vaultFile();
        if (file == null) {
            return false;
        }
        try {
            byte[] encrypted = encrypt(array.toString());
            try (FileOutputStream out = new FileOutputStream(file)) {
                out.write(encrypted);
            }
            return true;
        } catch (Exception e) {
            FileLog.e(e);
            return false;
        }
    }

    private static JSONObject toJson(Entry entry) throws Exception {
        JSONObject object = new JSONObject();
        object.put("type", entry.type == null ? "deleted" : entry.type);
        object.put("account", entry.account);
        object.put("dialogId", entry.dialogId);
        object.put("messageId", entry.messageId);
        object.put("date", entry.date);
        object.put("from", entry.from == null ? "" : entry.from);
        object.put("text", entry.text == null ? "" : entry.text);
        object.put("metadata", entry.metadata == null ? "" : entry.metadata);
        return object;
    }

    private static Entry fromJson(JSONObject object) {
        Entry entry = new Entry();
        entry.type = object.optString("type", "deleted");
        entry.account = object.optInt("account", 0);
        entry.dialogId = object.optLong("dialogId", 0);
        entry.messageId = object.optInt("messageId", 0);
        entry.date = object.optLong("date", 0);
        entry.from = object.optString("from", "");
        entry.text = object.optString("text", "");
        entry.metadata = object.optString("metadata", "");
        return entry;
    }

    public static boolean addEntry(String type, int account, long dialogId, int messageId, long date, String from, String text) {
        return addEntry(type, account, dialogId, messageId, date, from, text, "");
    }

    public static boolean addEntry(String type, int account, long dialogId, int messageId, long date, String from, String text, String metadata) {
        synchronized (LOCK) {
            try {
                JSONArray array = readArray();
                Entry entry = new Entry();
                entry.type = type == null ? "deleted" : type;
                entry.account = account;
                entry.dialogId = dialogId;
                entry.messageId = messageId;
                entry.date = date;
                entry.from = from == null ? "" : from;
                entry.text = text == null ? "" : text;
                entry.metadata = metadata == null ? "" : metadata;
                array.put(toJson(entry));
                while (array.length() > MAX_ENTRIES) {
                    array.remove(0);
                }
                return writeArray(array);
            } catch (Exception e) {
                FileLog.e(e);
                return false;
            }
        }
    }

    public static List<Entry> getEntries(int account) {
        synchronized (LOCK) {
            List<Entry> result = new ArrayList<>();
            JSONArray array = readArray();
            for (int i = array.length() - 1; i >= 0; i--) {
                JSONObject object = array.optJSONObject(i);
                if (object == null) {
                    continue;
                }
                if (account >= 0 && object.optInt("account", 0) != account) {
                    continue;
                }
                result.add(fromJson(object));
            }
            return result;
        }
    }

    public static List<Entry> listEntries(int account) {
        return getEntries(account);
    }

    public static List<Entry> listEntries() {
        return getEntries(-1);
    }

    public static int count(int account) {
        return getEntries(account).size();
    }

    public static int count() {
        return getEntries(-1).size();
    }

    public static void clearAll() {
        synchronized (LOCK) {
            File file = vaultFile();
            if (file != null && file.exists()) {
                //noinspection ResultOfMethodCallIgnored
                file.delete();
            }
        }
    }

    public static void clear(int account) {
        synchronized (LOCK) {
            JSONArray array = readArray();
            JSONArray kept = new JSONArray();
            for (int i = 0; i < array.length(); i++) {
                JSONObject object = array.optJSONObject(i);
                if (object == null || object.optInt("account", 0) == account) {
                    continue;
                }
                kept.put(object);
            }
            if (kept.length() == 0) {
                File file = vaultFile();
                if (file != null && file.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    file.delete();
                }
            } else {
                writeArray(kept);
            }
        }
    }

    /** Exports the encrypted payload as Base64 for the encrypted backup codec. */
    public static String exportBackup() {
        synchronized (LOCK) {
            File file = vaultFile();
            if (file == null || !file.exists()) {
                return "";
            }
            try (FileInputStream in = new FileInputStream(file)) {
                byte[] data = new byte[(int) file.length()];
                int read = in.read(data);
                if (read <= 0) {
                    return "";
                }
                return Base64.encodeToString(data, Base64.NO_WRAP);
            } catch (Exception e) {
                FileLog.e(e);
                return "";
            }
        }
    }

    public static String exportEncrypted() {
        return exportBackup();
    }

    public static boolean importBackup(String base64) {
        if (TextUtils.isEmpty(base64)) {
            return false;
        }
        synchronized (LOCK) {
            File file = vaultFile();
            if (file == null) {
                return false;
            }
            try {
                byte[] data = Base64.decode(base64.trim(), Base64.DEFAULT);
                // Throws if the payload cannot be decrypted with this device key.
                new JSONArray(decrypt(data));
                try (FileOutputStream out = new FileOutputStream(file)) {
                    out.write(data);
                }
                return true;
            } catch (Exception e) {
                return false;
            }
        }
    }

    public static boolean restore(String base64) {
        return importBackup(base64);
    }

    public static String exportPlainJson(int account) {
        JSONArray array = new JSONArray();
        for (Entry entry : getEntries(account)) {
            try {
                array.put(toJson(entry));
            } catch (Exception ignored) {
            }
        }
        try {
            return array.toString(2);
        } catch (Exception e) {
            return "[]";
        }
    }

    public static String exportJson(int account) {
        return exportPlainJson(account);
    }
}
