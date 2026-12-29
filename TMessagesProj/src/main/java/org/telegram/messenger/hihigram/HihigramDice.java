package org.telegram.messenger.hihigram;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Dice outcome descriptions shared by the chat overlay. Mirrors the classic
 * describeDice helper: the six Telegram dice emojis have different ranges and
 * the slot machine encodes three reels in a value from 1 to 64.
 */
public final class HihigramDice {
    public static final String EMOJI_DICE = "\uD83C\uDFB2";
    public static final String EMOJI_DARTS = "\uD83C\uDFAF";
    public static final String EMOJI_BOWLING = "\uD83C\uDFB3";
    public static final String EMOJI_BASKETBALL = "\uD83C\uDFC0";
    public static final String EMOJI_FOOTBALL = "\u26BD";
    public static final String EMOJI_SLOTS = "\uD83C\uDFB0";

    /** Maximum value for every supported dice emoji. */
    public static final Map<String, Integer> DICE_MAX;

    static {
        Map<String, Integer> map = new LinkedHashMap<>();
        map.put(EMOJI_DICE, 6);
        map.put(EMOJI_DARTS, 6);
        map.put(EMOJI_BOWLING, 6);
        map.put(EMOJI_BASKETBALL, 5);
        map.put(EMOJI_FOOTBALL, 5);
        map.put(EMOJI_SLOTS, 64);
        DICE_MAX = Collections.unmodifiableMap(map);
    }

    private HihigramDice() {
    }

    public static int maxValue(String emoji) {
        Integer max = emoji == null ? null : DICE_MAX.get(emoji);
        return max == null ? 0 : max;
    }

    public static boolean isSupported(String emoji) {
        return maxValue(emoji) > 0;
    }

    /**
     * Returns the overlay text for a rolled value (first line: emoji and
     * value/max, second line: contextual note), or null when invalid.
     */
    public static String describeDice(String emoji, int value) {
        int max = maxValue(emoji);
        if (max == 0 || value < 1 || value > max) {
            return null;
        }
        if (EMOJI_SLOTS.equals(emoji)) {
            int n = value - 1;
            String[] sym = {
                    LocaleController.getString(R.string.HihigramDiceSlotBar),
                    LocaleController.getString(R.string.HihigramDiceSlotGrape),
                    LocaleController.getString(R.string.HihigramDiceSlotLemon),
                    LocaleController.getString(R.string.HihigramDiceSlotSeven)
            };
            String reels = sym[n % 4] + " | " + sym[(n / 4) % 4] + " | " + sym[(n / 16) % 4];
            boolean win = value == 1 || value == 22 || value == 43 || value == 64;
            String result;
            if (value == 64) {
                result = LocaleController.getString(R.string.HihigramDiceJackpot);
            } else if (win) {
                result = LocaleController.getString(R.string.HihigramDiceWin3);
            } else {
                result = LocaleController.getString(R.string.HihigramDiceNoWin);
            }
            String notePart = ": " + reels + " (" + result + ")";
            return LocaleController.formatString(R.string.HihigramDiceFormat, emoji, value, max, notePart);
        }
        String note = "";
        if (EMOJI_DARTS.equals(emoji)) {
            if (value == 6) {
                note = LocaleController.getString(R.string.HihigramDiceBullseye);
            } else if (value == 1) {
                note = LocaleController.getString(R.string.HihigramDiceMissedBoard);
            }
        } else if (EMOJI_BASKETBALL.equals(emoji)) {
            note = LocaleController.getString(value >= 4
                    ? R.string.HihigramDiceScored : R.string.HihigramDiceMissedShot);
        } else if (EMOJI_FOOTBALL.equals(emoji)) {
            note = LocaleController.getString(value >= 3
                    ? R.string.HihigramDiceGoal : R.string.HihigramDiceNoGoal);
        } else if (EMOJI_BOWLING.equals(emoji)) {
            if (value == 6) {
                note = LocaleController.getString(R.string.HihigramDiceStrike);
            } else if (value == 1) {
                note = LocaleController.getString(R.string.HihigramDiceGutter);
            }
        }
        String notePart = note.isEmpty() ? "" : " (" + note + ")";
        return LocaleController.formatString(R.string.HihigramDiceFormat, emoji, value, max, notePart);
    }
}
