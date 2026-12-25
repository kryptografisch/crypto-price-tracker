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
        return withSymbol(Numbers.format(value, locale), locale);
    }

    String withSymbol(String number, Locale locale) {
        boolean symbolAfterNumber = Locale.GERMAN.getLanguage().equals(locale.getLanguage());
        return symbolAfterNumber ? number + " " + symbol : symbol + number;
    }
}
