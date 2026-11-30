/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.translator.providers;

import com.exteragram.messenger.translator.core.HttpTranslator;

import java.util.Collections;
import java.util.Set;

/**
 * Minimal stand-in for the Google translation provider.
 *
 * <p>The upstream provider needs the full dispatcher/HTTP stack that is not
 * part of this port; translation requests fail through the callback instead.
 */
public final class GoogleTranslator extends HttpTranslator {

    private static final GoogleTranslator INSTANCE = new GoogleTranslator();

    private GoogleTranslator() {
    }

    public static GoogleTranslator getInstance() {
        return INSTANCE;
    }

    @Override
    public Set<String> getSupportedLanguages() {
        return Collections.emptySet();
    }
}
