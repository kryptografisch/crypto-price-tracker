package biz.kryptografische.cryptopricetracker;

import java.util.Locale;

enum ChartCurrency {
    EUR("EUR", "€"),
    USD("USD", "$");

    final String code;
    final String symbol;

    ChartCurrency(String code, String symbol) {
        this.code = code;
        this.symbol = symbol;
    }

    /** Device-locale-aware number formatting with consistent symbol placement. */
    String format(double value) {
        return format(value, Locale.getDefault());
    }

    String format(double value, Locale locale) {
        String number = "—";
        if (Double.isFinite(value)) {
            java.text.NumberFormat format = java.text.NumberFormat.getNumberInstance(locale);
            int digits = fractionDigits(value);
            format.setMaximumFractionDigits(digits);
            format.setMinimumFractionDigits(digits);
            number = format.format(value);
        }
        boolean symbolAfterNumber = Locale.GERMAN.getLanguage().equals(locale.getLanguage());
        return symbolAfterNumber ? number + " " + symbol : symbol + number;
    }

    /** Whole numbers from 1000, two decimals from 1, below that four significant digits. */
    private static int fractionDigits(double value) {
        double size = Math.abs(value);
        if (size >= 1000) return 0;
        if (size >= 1 || size == 0) return 2;
        return Math.min(12, 3 - (int) Math.floor(Math.log10(size)));
    }
}
