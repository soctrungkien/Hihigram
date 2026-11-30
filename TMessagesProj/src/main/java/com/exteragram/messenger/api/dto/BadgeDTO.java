/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.api.dto;

/**
 * Minimal stand-in for the upstream BadgeDTO data class.
 *
 * <p>Only {@link #documentId} and {@link #text} are needed by the ported
 * badge/catalog code.
 */
public final class BadgeDTO {
    public final long documentId;
    public String text;

    public BadgeDTO(long documentId, String text) {
        this.documentId = documentId;
        this.text = text;
    }
}
