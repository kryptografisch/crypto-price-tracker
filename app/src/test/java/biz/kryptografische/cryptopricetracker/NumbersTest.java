package biz.kryptografische.cryptopricetracker;

import org.junit.Test;

import java.util.Locale;

import static org.junit.Assert.assertEquals;

public class NumbersTest {
    private static void assertParsed(double expected, String text, Locale locale) {
        assertEquals(text, expected, Numbers.parse(text, locale), 0.0);
    }

    @Test
    public void readsPointAndCommaAsDecimalSeparator() {
        for (Locale locale : new Locale[]{Locale.US, Locale.GERMANY}) {
            assertParsed(0.00094, "0.00094", locale);
            assertParsed(0.00094, "0,00094", locale);
            assertParsed(0.123, "0.123", locale);
            assertParsed(0.123, "0,123", locale);
            assertParsed(65000, "65000", locale);
            assertParsed(0.5, ".5", locale);
        }
    }

    @Test
    public void readsThousandsSeparators() {
        assertParsed(50000, "50,000", Locale.US);
        assertParsed(50000, "50.000", Locale.GERMANY);
        assertParsed(1234.5, "1,234.5", Locale.US);
        assertParsed(1234.5, "1.234,5", Locale.GERMANY);
        assertParsed(1234567, "1,234,567", Locale.US);
        assertParsed(1.234, "1.234", Locale.US);
    }

    @Test
    public void rejectsTextWithoutANumber() {
        assertParsed(Double.NaN, "", Locale.US);
        assertParsed(Double.NaN, ".", Locale.US);
        assertParsed(Double.NaN, "abc", Locale.US);
    }

    @Test
    public void exactFormatKeepsEnteredDecimals() {
        assertEquals("0.00094", Numbers.formatExact(0.00094, Locale.US));
        assertEquals("1.234,56", Numbers.formatExact(1234.56, Locale.GERMANY));
        assertEquals("65,000", Numbers.formatExact(65000, Locale.US));
    }
}
