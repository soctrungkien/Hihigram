package org.telegram.messenger;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.text.TextUtils;
import android.util.Pair;
import android.util.SparseArray;

import com.google.android.gms.vision.Frame;
import com.google.android.gms.vision.text.TextBlock;
import com.google.android.gms.vision.text.TextRecognizer;

import java.io.File;

/** On-device OCR for a local still photo. This helper never downloads or uploads the photo. */
public final class PhotoTextRecognizer {

    private static final int MAX_IMAGE_DIMENSION = 2048;
    private static final DispatchQueue queue = new DispatchQueue("hihigramPhotoOcrQueue");

    public enum Status {
        SUCCESS,
        NO_TEXT,
        UNAVAILABLE,
        ERROR
    }

    public static final class Result {
        public final Status status;
        public final String text;

        private Result(Status status, String text) {
            this.status = status;
            this.text = text;
        }
    }

    public interface Callback {
        void onResult(Request request, Result result);
    }

    private PhotoTextRecognizer() {
    }

    /** Call on the UI thread. The callback also runs on the UI thread, unless cancelled. */
    public static Request recognize(File file, Callback callback) {
        Request request = new Request(file, callback);
        queue.postRunnable(request);
        return request;
    }

    public static final class Request implements Runnable {
        private final File file;
        private volatile boolean cancelled;
        private volatile Callback callback;

        private Request(File file, Callback callback) {
            this.file = file;
            this.callback = callback;
        }

        /** Native detection cannot be interrupted; cancellation discards its result instead. */
        public void cancel() {
            cancelled = true;
            callback = null;
            queue.cancelRunnable(this);
        }

        @Override
        public void run() {
            if (cancelled) {
                return;
            }
            Bitmap bitmap = null;
            TextRecognizer recognizer = null;
            Result result;
            try {
                recognizer = new TextRecognizer.Builder(ApplicationLoader.applicationContext).build();
                if (cancelled) {
                    return;
                }
                if (!recognizer.isOperational()) {
                    // Mobile Vision may not have its device-side OCR module yet. Never use a server fallback.
                    result = new Result(Status.UNAVAILABLE, null);
                } else {
                    if (file == null || !file.isFile() || !file.canRead() || file.length() == 0) {
                        throw new IllegalArgumentException("OCR photo is not accessible");
                    }
                    BitmapFactory.Options options = new BitmapFactory.Options();
                    options.inJustDecodeBounds = true;
                    BitmapFactory.decodeFile(file.getAbsolutePath(), options);
                    if (options.outWidth <= 0 || options.outHeight <= 0) {
                        throw new IllegalArgumentException("OCR photo cannot be decoded");
                    }
                    options.inSampleSize = 1;
                    final int dimension = Math.max(options.outWidth, options.outHeight);
                    while (Math.ceil((double) dimension / options.inSampleSize) > MAX_IMAGE_DIMENSION) {
                        options.inSampleSize *= 2;
                    }
                    if (cancelled) {
                        return;
                    }
                    options.inJustDecodeBounds = false;
                    options.inPreferredConfig = Bitmap.Config.ARGB_8888;
                    bitmap = BitmapFactory.decodeFile(file.getAbsolutePath(), options);
                    if (bitmap == null) {
                        throw new IllegalArgumentException("OCR photo cannot be decoded");
                    }
                    if (cancelled) {
                        return;
                    }
                    Pair<Integer, Integer> orientation = AndroidUtilities.getImageOrientation(file.getAbsolutePath());
                    if (orientation.first != 0 || orientation.second != 0) {
                        Matrix matrix = new Matrix();
                        if (orientation.second != 0) {
                            matrix.postScale(orientation.second == 1 ? -1 : 1, orientation.second == 2 ? -1 : 1);
                        }
                        matrix.postRotate(orientation.first);
                        Bitmap orientedBitmap = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
                        if (orientedBitmap != bitmap) {
                            bitmap.recycle();
                            bitmap = orientedBitmap;
                        }
                    }
                    if (cancelled) {
                        return;
                    }
                    SparseArray<TextBlock> blocks = recognizer.detect(new Frame.Builder().setBitmap(bitmap).build());
                    if (cancelled) {
                        return;
                    }
                    StringBuilder text = new StringBuilder();
                    for (int i = 0; i < blocks.size(); i++) {
                        TextBlock block = blocks.valueAt(i);
                        String value = block == null ? null : block.getValue();
                        if (!TextUtils.isEmpty(value)) {
                            value = value.trim();
                            if (!value.isEmpty()) {
                                if (text.length() > 0) {
                                    text.append('\n');
                                }
                                // Block values already preserve the recognizer's line breaks.
                                text.append(value);
                            }
                        }
                    }
                    result = text.length() == 0
                            ? new Result(Status.NO_TEXT, null)
                            : new Result(Status.SUCCESS, text.toString());
                }
            } catch (Throwable e) {
                // Do not log recognized text or retain it outside this request.
                result = new Result(Status.ERROR, null);
            } finally {
                if (recognizer != null) {
                    try {
                        recognizer.release();
                    } catch (Throwable ignore) {
                    }
                }
                // Only our decoded/transformed bitmaps are owned here, never ImageReceiver bitmaps.
                if (bitmap != null && !bitmap.isRecycled()) {
                    bitmap.recycle();
                }
            }
            if (cancelled) {
                return;
            }
            final Result finalResult = result;
            AndroidUtilities.runOnUIThread(() -> {
                Callback resultCallback = callback;
                callback = null;
                if (!cancelled && resultCallback != null) {
                    resultCallback.onResult(this, finalResult);
                }
            });
        }
    }
}
