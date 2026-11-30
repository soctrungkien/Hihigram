/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.translator.core;

import com.exteragram.messenger.translator.TranslatorUtils;

import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;

/**
 * Minimal stand-in for the HTTP translator base class.
 *
 * <p>The upstream implementation depends on the whole translation dispatcher
 * and on Kotlin-only {@code ExteraHttpClient.client} access, which is not
 * available in this port. It keeps the API used by
 * {@link TranslatorUtils} and fails translations safely instead.
 */
public abstract class HttpTranslator extends BaseTranslator {

    @Override
    public void translate(String text, String fromLang, String toLang, TranslatorUtils.TranslateCallback callback) {
        callback.onFailed();
    }

    /** Translates text with message entities; unsupported in this minimal port. */
    public void translate(String text, String fromLang, String toLang,
                          ArrayList<TLRPC.MessageEntity> entities, TranslatorUtils.TranslateCallback callback) {
        callback.onFailed();
    }
}
