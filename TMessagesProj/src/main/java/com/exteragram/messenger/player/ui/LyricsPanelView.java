/*
 * Lyrics panel for Hihigram, using the exteraGram lyrics repository (GPLv3+).
 *
 * This is the source code of exteraGram for Android.
 * We do not and cannot prevent the use of our code,
 * but be respectful and credit the original author.
 *
 * Copyright @exteraGram, 2022-2026
 */

package com.exteragram.messenger.player.ui;

import android.content.Context;
import android.graphics.Color;
import android.text.SpannableStringBuilder;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.exteragram.messenger.player.TrackQuery;
import com.exteragram.messenger.player.lyrics.Lyrics;
import com.exteragram.messenger.player.lyrics.LyricsRepository;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;

import java.util.ArrayList;

/**
 * A simple self-contained lyrics panel shown inside the existing music player sheet.
 * It reads embedded tags first, then falls back to the online providers already ported.
 */
public class LyricsPanelView extends FrameLayout {

    private final TextView textView;
    private final ScrollView scrollView;
    private final Theme.ResourcesProvider resourcesProvider;
    private final ArrayList<Integer> lineStarts = new ArrayList<>();
    private Lyrics lyrics;
    private int activeLine = -1;

    public LyricsPanelView(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        setBackgroundColor(Theme.getColor(Theme.key_dialogBackground, resourcesProvider));

        scrollView = new ScrollView(context);
        scrollView.setFillViewport(true);
        addView(scrollView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        textView = new TextView(context);
        textView.setTextSize(15);
        textView.setLineSpacing(AndroidUtilities.dp(6), 1f);
        textView.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        textView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider));
        textView.setPadding(AndroidUtilities.dp(20), AndroidUtilities.dp(16), AndroidUtilities.dp(20), AndroidUtilities.dp(16));
        scrollView.addView(textView, new ScrollView.LayoutParams(
                LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_VERTICAL));
    }

    /** Loads lyrics for the currently playing track. Safe to call from UI thread. */
    public void show(MessageObject messageObject) {
        if (messageObject == null) {
            setText(LocaleController.getString(R.string.NoAudioFound));
            return;
        }
        Lyrics tagged = LyricsRepository.fromTags(messageObject);
        if (tagged != null) {
            setLyrics(tagged);
            return;
        }
        TrackQuery query = TrackQuery.forMessage(messageObject);
        if (query == null) {
            setText(LocaleController.getString(R.string.NoAudioFound));
            return;
        }
        Lyrics cached = LyricsRepository.getCached(query);
        if (cached != null) {
            setLyrics(cached);
            return;
        }
        setText(LocaleController.getString(R.string.Loading));
        LyricsRepository.fetch(query, (found, status) -> AndroidUtilities.runOnUIThread(() -> setLyrics(found)));
    }

    /** Highlights the line matching the current playback position (milliseconds). */
    public void updatePosition(long positionMs) {
        if (lyrics == null || lyrics.lines == null || lineStarts.isEmpty()) {
            return;
        }
        int index = 0;
        for (int i = 0; i < lineStarts.size(); i++) {
            if (lineStarts.get(i) <= positionMs) {
                index = i;
            } else {
                break;
            }
        }
        if (index == activeLine) {
            return;
        }
        activeLine = index;

        SpannableStringBuilder builder = new SpannableStringBuilder();
        int baseColor = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider);
        int activeColor = Theme.getColor(Theme.key_player_actionBarTitle, resourcesProvider);
        if (activeColor == 0 || activeColor == Color.TRANSPARENT) {
            activeColor = baseColor;
        }
        for (int i = 0; i < lyrics.lines.size(); i++) {
            Lyrics.Line line = lyrics.lines.get(i);
            if (line == null || line.isBlank()) {
                continue;
            }
            int start = builder.length();
            builder.append(line.text).append('\n');
            int end = builder.length();
            if (end > start) {
                builder.setSpan(new ForegroundColorSpan(i == index ? activeColor : dim(baseColor)),
                        start, end, SpannableStringBuilder.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        textView.setText(builder);
    }

    private static int dim(int color) {
        int a = Color.alpha(color);
        return Color.argb(Math.max(90, (int) (a * 0.45f)), Color.red(color), Color.green(color), Color.blue(color));
    }

    private void setText(String text) {
        lyrics = null;
        activeLine = -1;
        lineStarts.clear();
        textView.setText(text);
    }

    private void setLyrics(Lyrics found) {
        if (found == null || found.lines == null || found.lines.isEmpty()) {
            setText(LocaleController.getString(R.string.NoAudioFound));
            return;
        }
        lyrics = found;
        activeLine = -1;
        lineStarts.clear();
        SpannableStringBuilder builder = new SpannableStringBuilder();
        int color = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider);
        for (Lyrics.Line line : found.lines) {
            if (line == null || line.isBlank()) {
                continue;
            }
            lineStarts.add((int) line.time);
            int start = builder.length();
            builder.append(line.text).append('\n');
            builder.setSpan(new ForegroundColorSpan(dim(color)), start, builder.length(),
                    SpannableStringBuilder.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if (builder.length() == 0) {
            setText(LocaleController.getString(R.string.NoAudioFound));
            return;
        }
        textView.setText(builder);
        scrollView.post(() -> scrollView.scrollTo(0, 0));
    }
}
