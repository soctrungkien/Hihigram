package org.telegram.messenger.hihigram;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.text.TextUtils;

import androidx.collection.LongSparseArray;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

/**
 * P2-10 local cache chat exporter. Exports the messages already loaded in the
 * in-memory dialog cache to TXT or PDF under app external files/exports.
 * Nothing is uploaded anywhere.
 */
public final class HihigramChatExporter {
    public static final String FORMAT_TXT = "txt";
    public static final String FORMAT_PDF = "pdf";

    private HihigramChatExporter() {
    }

    public static String format() {
        String value = HihigramPrefsCompat.getString(
                tw.nekomimi.nekogram.hihigram.HihigramFeatureKeys.BACKUP_CHAT_EXPORT_FORMAT, FORMAT_TXT);
        return FORMAT_PDF.equals(value) ? FORMAT_PDF : FORMAT_TXT;
    }

    public static File exportDir() {
        File base = null;
        try {
            base = ApplicationLoader.applicationContext.getExternalFilesDir("exports");
        } catch (Throwable ignored) {
        }
        if (base == null && ApplicationLoader.applicationContext != null) {
            base = new File(ApplicationLoader.applicationContext.getFilesDir(), "exports");
        }
        if (base != null && !base.exists()) {
            //noinspection ResultOfMethodCallIgnored
            base.mkdirs();
        }
        return base;
    }

    /** Exports all messages currently present in the dialogue in-memory cache. */
    public static String exportLoadedCache(int account, String format) {
        MessagesController controller = MessagesController.getInstance(account);
        StringBuilder builder = new StringBuilder();
        builder.append("Hihigram local cache export\nGenerated: ")
                .append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date()))
                .append("\n\n");
        int dialogs = 0;
        int messages = 0;
        LongSparseArray<ArrayList<MessageObject>> cache = controller.dialogMessage;
        for (int i = 0; i < cache.size(); i++) {
            long dialogId = cache.keyAt(i);
            ArrayList<MessageObject> list = cache.valueAt(i);
            if (list == null || list.isEmpty()) {
                continue;
            }
            dialogs++;
            builder.append("=== Dialog ").append(dialogId).append(" ===\n");
            for (MessageObject message : list) {
                if (message == null) {
                    continue;
                }
                messages++;
                builder.append('[').append(formatDate(message)).append("] ");
                CharSequence text = message.messageText;
                if (TextUtils.isEmpty(text)) {
                    text = message.caption;
                }
                builder.append(text == null ? "" : text.toString().replace('\n', ' ')).append('\n');
            }
            builder.append('\n');
        }
        if (messages == 0) {
            return "";
        }
        return writeFile(builder.toString(), format, "cache");
    }

    /** Exports one dialog's in-memory cached messages. */
    public static String exportDialog(int account, long dialogId, String format) {
        MessagesController controller = MessagesController.getInstance(account);
        ArrayList<MessageObject> list = controller.dialogMessage.get(dialogId);
        if (list == null || list.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        builder.append("Hihigram chat export · dialog ").append(dialogId).append("\n\n");
        for (MessageObject message : list) {
            if (message == null) {
                continue;
            }
            builder.append('[').append(formatDate(message)).append("] ");
            CharSequence text = message.messageText;
            if (TextUtils.isEmpty(text)) {
                text = message.caption;
            }
            builder.append(text == null ? "" : text.toString().replace('\n', ' ')).append('\n');
        }
        return writeFile(builder.toString(), format, "dialog_" + dialogId);
    }

    private static String formatDate(MessageObject message) {
        long millis = message.messageOwner == null ? 0 : message.messageOwner.date * 1000L;
        return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date(millis));
    }

    public static String writeFile(String content, String format, String prefix) {
        if (TextUtils.isEmpty(content)) {
            return "";
        }
        File dir = exportDir();
        if (dir == null) {
            return "";
        }
        String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        boolean pdf = FORMAT_PDF.equals(format);
        File file = new File(dir, "hihigram_" + prefix + "_" + stamp + (pdf ? ".pdf" : ".txt"));
        try {
            if (pdf) {
                writePdf(file, content);
            } else {
                try (FileOutputStream out = new FileOutputStream(file)) {
                    out.write(content.getBytes(StandardCharsets.UTF_8));
                }
            }
            return file.getAbsolutePath();
        } catch (Throwable t) {
            return "";
        }
    }

    private static void writePdf(File file, String content) throws Exception {
        PdfDocument document = new PdfDocument();
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextSize(11f);
        paint.setColor(0xFF111111);
        int pageWidth = 595;
        int pageHeight = 842;
        int margin = 36;
        int lineHeight = 15;
        int linesPerPage = (pageHeight - margin * 2) / lineHeight;
        String[] rawLines = content.split("\n");
        ArrayList<String> lines = new ArrayList<>();
        for (String raw : rawLines) {
            String line = raw;
            while (line.length() > 90) {
                lines.add(line.substring(0, 90));
                line = line.substring(90);
            }
            lines.add(line);
        }
        int pageNumber = 1;
        for (int offset = 0; offset < lines.size(); offset += linesPerPage) {
            PdfDocument.PageInfo info = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber++).create();
            PdfDocument.Page page = document.startPage(info);
            Canvas canvas = page.getCanvas();
            float y = margin + 12;
            for (int i = offset; i < Math.min(lines.size(), offset + linesPerPage); i++) {
                canvas.drawText(lines.get(i), margin, y, paint);
                y += lineHeight;
            }
            document.finishPage(page);
        }
        try (FileOutputStream out = new FileOutputStream(file)) {
            document.writeTo(out);
        } finally {
            document.close();
        }
    }

    private static final class HihigramPrefsCompat {
        static String getString(String key, String def) {
            return tw.nekomimi.nekogram.hihigram.HihigramPrefs.getString(key, def);
        }
    }
}
