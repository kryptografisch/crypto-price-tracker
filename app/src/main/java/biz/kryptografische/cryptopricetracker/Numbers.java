package biz.kryptografische.cryptopricetracker;

import java.text.DecimalFormatSymbols;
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

    /** All decimals the user entered, without trailing zeros. */
    static String formatExact(double value, Locale locale) {
        NumberFormat format = NumberFormat.getNumberInstance(locale);
        format.setMaximumFractionDigits(15);
        return format.format(value);
    }

    /**
     * Reads a number typed with a point or comma, because number keyboards do not
     * always offer the separator of the phone's language. NaN if it is not a number.
     */
    static double parse(String text, Locale locale) {
        String number = text.trim();
        int last = Math.max(number.lastIndexOf('.'), number.lastIndexOf(','));
        String whole = number;
        String decimals = "";
        if (last >= 0 && !isGrouping(number, last, locale)) {
            whole = number.substring(0, last);
            decimals = number.substring(last + 1);
        }
        try {
            return Double.parseDouble(whole.replaceAll("[.,]", "") + "." + decimals);
        } catch (NumberFormatException error) {
            return Double.NaN;
        }
    }

    /** Whether the last separator splits thousands, as in 1,234,567 or 50,000. */
    private static boolean isGrouping(String number, int last, Locale locale) {
        char separator = number.charAt(last);
        if (number.indexOf(separator) != last) return true;
        return separator == DecimalFormatSymbols.getInstance(locale).getGroupingSeparator()
                && number.matches("[1-9]\\d{0,2}[.,]\\d{3}");
    }

    /** Whole numbers from 1000, two decimals from 1, below that four significant digits. */
    private static int fractionDigits(double value) {
        double size = Math.abs(value);
        if (size >= 1000) return 0;
        if (size >= 1 || size == 0) return 2;
        return Math.min(12, 3 - (int) Math.floor(Math.log10(size)));
    }
}
