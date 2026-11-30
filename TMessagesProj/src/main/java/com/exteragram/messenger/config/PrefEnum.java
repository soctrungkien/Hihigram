/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.config;

/**
 * Minimal contract used by preference-backed enums (for example
 * {@code com.exteragram.messenger.export.ExportSettings.Format}).
 *
 * <p>Not present in the upstream exteraGram tree; defined here because the
 * ported export code implements it.
 */
public interface PrefEnum {
    int getPrefId();
}
