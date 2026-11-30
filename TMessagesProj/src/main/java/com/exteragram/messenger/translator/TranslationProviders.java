/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.translator;

import com.exteragram.messenger.translator.core.BaseTranslator;
import com.exteragram.messenger.translator.providers.TelegramTranslator;

/**
 * Minimal stand-in for the translation-provider registry.
 *
 * <p>Upstream reads the {@code translationProvider} preference from
 * ExteraConfig; that preference is not available in this port, so the
 * default Telegram provider is always used.
 */
public final class TranslationProviders {

    private TranslationProviders() {
    }

    public static BaseTranslator current() {
        return TelegramTranslator.getInstance();
    }

    public static boolean isAlternative() {
        return false;
    }

    public static int getLastIndex() {
        return 0;
    }
}
