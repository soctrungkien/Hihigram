package tw.nekomimi.nekogram.stickers;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.telegram.messenger.AndroidUtilities;

/**
 * Normalizes drawable resources used as row icons: every icon is scaled to fit the same
 * dp box and centered, so icons whose source bitmap has a different size or transparent
 * padding (for example emoji/reaction artwork) line up with the standard 24dp icons.
 */
public final class StickerIconUtils {

    private StickerIconUtils() {
    }

    @Nullable
    public static Drawable normalized(Context context, int resId, float sizeDp) {
        if (context == null || resId == 0) {
            return null;
        }
        Drawable icon;
        try {
            icon = context.getResources().getDrawable(resId, context.getTheme());
        } catch (Throwable e) {
            icon = context.getResources().getDrawable(resId);
        }
        if (icon == null) {
            return null;
        }
        return new NormalizedDrawable(icon.mutate(), AndroidUtilities.dp(sizeDp));
    }

    private static final class NormalizedDrawable extends Drawable {

        private final Drawable delegate;
        private final int size;

        NormalizedDrawable(Drawable delegate, int size) {
            this.delegate = delegate;
            this.size = Math.max(1, size);
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            int intrinsicWidth = delegate.getIntrinsicWidth();
            int intrinsicHeight = delegate.getIntrinsicHeight();
            if (intrinsicWidth <= 0 || intrinsicHeight <= 0) {
                intrinsicWidth = size;
                intrinsicHeight = size;
            }
            final float scale = Math.min(size / (float) intrinsicWidth, size / (float) intrinsicHeight);
            final int drawWidth = Math.max(1, Math.round(intrinsicWidth * scale));
            final int drawHeight = Math.max(1, Math.round(intrinsicHeight * scale));
            final Rect bounds = getBounds();
            final int left = bounds.left + (bounds.width() - drawWidth) / 2;
            final int top = bounds.top + (bounds.height() - drawHeight) / 2;
            final int save = canvas.save();
            canvas.translate(left, top);
            canvas.scale(scale, scale);
            delegate.setBounds(0, 0, intrinsicWidth, intrinsicHeight);
            delegate.draw(canvas);
            canvas.restoreToCount(save);
        }

        @Override
        public void setAlpha(int alpha) {
            delegate.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(@Nullable ColorFilter colorFilter) {
            delegate.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return delegate.getOpacity();
        }

        @Override
        public int getIntrinsicWidth() {
            return size;
        }

        @Override
        public int getIntrinsicHeight() {
            return size;
        }

        @Override
        public boolean isStateful() {
            return delegate.isStateful();
        }

        @Override
        public boolean setState(@NonNull int[] stateSet) {
            return delegate.setState(stateSet);
        }

        @Override
        public void jumpToCurrentState() {
            delegate.jumpToCurrentState();
        }

        @NonNull
        @Override
        public Drawable mutate() {
            delegate.mutate();
            return this;
        }
    }
}
