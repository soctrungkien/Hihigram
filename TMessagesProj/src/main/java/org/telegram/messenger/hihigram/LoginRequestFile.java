package org.telegram.messenger.hihigram;

import android.util.Base64;

import org.json.JSONObject;
import org.json.JSONTokener;

import java.nio.charset.StandardCharsets;

/** A temporary, server-issued QR login request, never an authorized session. */
public final class LoginRequestFile {
    private static final String TYPE = "hihigram-login-request";
    private static final String LINK_PREFIX = "tg://login?token=";
    private static final int MAX_TEXT_LENGTH = 8192;
    private static final int MAX_TOKEN_LENGTH = 512;
    private static final int BASE64_FLAGS = Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING;

    private LoginRequestFile() {
    }

    /** The caller must supply the server's original expiry and check it before writing. */
    public static String encode(String url, int expires) {
        try {
            tokenFromLink(url);
            if (expires <= 0) {
                throw invalidRequest();
            }
            JSONObject request = new JSONObject();
            request.put("type", TYPE);
            request.put("version", 1);
            request.put("url", url);
            request.put("expires", expires);
            return request.toString();
        } catch (Exception ignored) {
            throw invalidRequest();
        }
    }

    /** Local expiry is a rejection check only; Telegram still authorizes the token. */
    public static byte[] decode(String text, int nowSeconds) throws Exception {
        try {
            if (text == null || text.length() > MAX_TEXT_LENGTH || nowSeconds <= 0
                    || text.getBytes(StandardCharsets.UTF_8).length > MAX_TEXT_LENGTH) {
                throw invalidRequest();
            }
            JSONTokener tokener = new JSONTokener(text);
            Object value = tokener.nextValue();
            if (!(value instanceof JSONObject) || tokener.nextClean() != 0) {
                throw invalidRequest();
            }
            JSONObject request = (JSONObject) value;
            if (request.length() != 4 || !TYPE.equals(request.get("type"))) {
                throw invalidRequest();
            }
            Object version = request.get("version");
            Object expires = request.get("expires");
            Object url = request.get("url");
            if (!(version instanceof Integer || version instanceof Long) || ((Number) version).longValue() != 1
                    || !(expires instanceof Integer || expires instanceof Long)
                    || ((Number) expires).longValue() <= nowSeconds
                    || ((Number) expires).longValue() > Integer.MAX_VALUE
                    || !(url instanceof String)) {
                throw invalidRequest();
            }
            return tokenFromLink((String) url);
        } catch (Exception ignored) {
            // Do not retain a parser exception: it may contain the request or token.
            throw invalidRequest();
        }
    }

    /** Accept only the exact Telegram login URI and canonical, unpadded base64url. */
    public static byte[] tokenFromLink(String link) throws Exception {
        try {
            if (link == null || !link.startsWith(LINK_PREFIX)) {
                throw invalidRequest();
            }
            int length = link.length() - LINK_PREFIX.length();
            if (length == 0 || length > (MAX_TOKEN_LENGTH * 8 + 5) / 6 || length % 4 == 1) {
                throw invalidRequest();
            }
            for (int i = LINK_PREFIX.length(); i < link.length(); i++) {
                char c = link.charAt(i);
                if (!(c >= 'A' && c <= 'Z') && !(c >= 'a' && c <= 'z')
                        && !(c >= '0' && c <= '9') && c != '-' && c != '_') {
                    throw invalidRequest();
                }
            }
            String encoded = link.substring(LINK_PREFIX.length());
            byte[] token = Base64.decode(encoded, BASE64_FLAGS);
            if (token.length == 0 || token.length > MAX_TOKEN_LENGTH
                    || !encoded.equals(Base64.encodeToString(token, BASE64_FLAGS))) {
                throw invalidRequest();
            }
            return token;
        } catch (Exception ignored) {
            throw invalidRequest();
        }
    }

    private static IllegalArgumentException invalidRequest() {
        return new IllegalArgumentException("Invalid login request.");
    }
}
