package xyz.nextalone.nagram.transfer;

import java.text.NumberFormat;

/** Explicit IEC byte units. The download-guard preference instead uses decimal MB (1,000,000 B). */
public final class TransferFormat {
    private static final String[] UNITS = {"B", "KiB", "MiB", "GiB", "TiB"};

    private TransferFormat() {
    }

    public static String bytes(double bytes) {
        double value = Math.max(0, bytes);
        int unit = 0;
        while (value >= 1024 && unit < UNITS.length - 1) {
            value /= 1024;
            unit++;
        }
        NumberFormat number = NumberFormat.getNumberInstance();
        number.setMaximumFractionDigits(unit == 0 ? 0 : 1);
        return number.format(value) + " " + UNITS[unit];
    }

    public static String rate(double bytesPerSecond) {
        return bytes(bytesPerSecond) + "/s";
    }

    public static String percent(double percent) {
        NumberFormat number = NumberFormat.getNumberInstance();
        number.setMaximumFractionDigits(1);
        return number.format(percent) + "%";
    }
}
