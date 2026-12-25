package biz.kryptografische.cryptopricetracker;

import java.text.NumberFormat;
import java.util.Locale;

final class Numbers {
    private Numbers() {}

    /** Number with as many decimals as its size calls for, or a dash if unknown. */
    static String format(double value, Locale locale) {
        if (!Double.isFinite(value)) return "—";
        NumberFormat format = NumberFormat.getNumberInstance(locale);
        int digits = fractionDigits(value);
        format.setMaximumFractionDigits(digits);
        format.setMinimumFractionDigits(digits);
        return format.format(value);
    }

    /** Whole numbers from 1000, two decimals from 1, below that four significant digits. */
    private static int fractionDigits(double value) {
        double size = Math.abs(value);
        if (size >= 1000) return 0;
        if (size >= 1 || size == 0) return 2;
        return Math.min(12, 3 - (int) Math.floor(Math.log10(size)));
    }
}
