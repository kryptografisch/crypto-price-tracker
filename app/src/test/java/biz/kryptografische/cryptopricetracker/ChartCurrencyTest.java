package biz.kryptografische.cryptopricetracker;

import static org.junit.Assert.assertEquals;

import java.util.Locale;

import org.junit.Test;

public final class ChartCurrencyTest {
    @Test
    public void germanPlacesBothCurrencySymbolsAfterThePrice() {
        assertEquals("68.093 €", ChartCurrency.EUR.format(68093, Locale.GERMANY));
        assertEquals("79.282 $", ChartCurrency.USD.format(79282, Locale.GERMANY));
    }

    @Test
    public void englishPlacesBothCurrencySymbolsBeforeThePrice() {
        assertEquals("€68,093", ChartCurrency.EUR.format(68093, Locale.US));
        assertEquals("$79,282", ChartCurrency.USD.format(79282, Locale.US));
    }

    @Test
    public void decimalsFollowTheSizeOfThePrice() {
        assertEquals("$41.88", ChartCurrency.USD.format(41.88, Locale.US));
        assertEquals("$0.1235", ChartCurrency.USD.format(0.12345, Locale.US));
        assertEquals("$0.00001234", ChartCurrency.USD.format(0.00001234, Locale.US));
        assertEquals("$—", ChartCurrency.USD.format(Double.NaN, Locale.US));
    }
}
