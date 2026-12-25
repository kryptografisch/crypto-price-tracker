package biz.kryptografische.cryptopricetracker;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public final class ChartDataClientTest {
    private static final long NOW = 1_800_000_000_000L;
    private static final long HOUR = 3_600_000L;
    private static final Coin USER_COIN = new Coin("abc-token", "ABC", "ABC Token", true);

    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    private final List<String> urls = new ArrayList<>();
    private boolean offline;
    private ChartDataClient client;

    @Before
    public void createClient() {
        client = new ChartDataClient(new ResponseCache(folder.getRoot(), this::get));
    }

    private String get(String url) throws Exception {
        urls.add(url);
        if (offline) throw new IOException("offline");
        long seconds = NOW / 1000L;
        if (url.contains("coinbase")) {
            return "[[" + seconds + ",1,1,1,100,1],[" + (seconds - 900) + ",1,1,1,90,1]]";
        }
        if (url.contains("kraken")) return kraken(seconds, 100);
        if (url.contains("coingecko")) {
            return "{\"prices\":[[" + (NOW - HOUR / 2) + ",0.01],[" + NOW + ",0.02]]}";
        }
        if (url.contains("frankfurter")) return "{\"rates\":{\"2027-01-04\":{\"EUR\":0.5}}}";
        throw new IOException("HTTP 404");
    }

    private static String kraken(long seconds, double price) {
        return "{\"error\":[],\"result\":{\"last\":" + seconds + ",\"XLTCZUSD\":["
                + "[" + (seconds - 604800) + ",\"1\",\"1\",\"1\",\"3.00\",\"1\",\"1\",1],"
                + "[" + seconds + ",\"1\",\"1\",\"1\",\"" + price + "\",\"1\",\"1\",1]]}}";
    }

    private static Quote quote(double usd) {
        return new Quote(usd, 0, usd, usd, NOW);
    }

    private static double lastPrice(ChartSeries series) {
        return series.points.get(series.points.size() - 1).price;
    }

    @Test
    public void bothCurrenciesShareTheDownloadedPrices() throws Exception {
        ChartSeries usd = client.fetch(ChartRange.DAY, Coin.LITECOIN, null,
                ChartCurrency.USD, NOW);
        ChartSeries eur = client.fetch(ChartRange.DAY, Coin.LITECOIN, null,
                ChartCurrency.EUR, NOW + 60_000L);

        assertEquals(100.0, lastPrice(usd), 1e-9);
        assertEquals(50.0, lastPrice(eur), 1e-9);
        assertEquals(2, urls.size());
        assertTrue(urls.get(0).contains("/LTC-USD/"));
        assertTrue(urls.get(1).contains("/2026-01-01.."));
    }

    @Test
    public void downloadsAgainAfterTheCacheExpiredAndSurvivesBeingOffline() throws Exception {
        client.fetch(ChartRange.DAY, Coin.LITECOIN, null, ChartCurrency.USD, NOW);
        client.fetch(ChartRange.DAY, Coin.LITECOIN, null, ChartCurrency.USD, NOW + 299_000L);
        assertEquals(1, urls.size());

        offline = true;
        ChartSeries stale = client.fetch(ChartRange.DAY, Coin.LITECOIN, null,
                ChartCurrency.USD, NOW + 301_000L);
        assertEquals(2, urls.size());
        assertEquals(100.0, lastPrice(stale), 1e-9);
    }

    @Test
    public void userCoinIgnoresAnotherCoinWithTheSameSymbol() throws Exception {
        assertEquals(0.02, lastPrice(client.fetch(ChartRange.DAY, USER_COIN, quote(0.02),
                ChartCurrency.USD, NOW)), 1e-9);
        assertEquals(0.02, lastPrice(client.fetch(ChartRange.ALL, USER_COIN, null,
                ChartCurrency.USD, NOW)), 1e-9);
        assertTrue(urls.get(1).contains("/coins/abc-token/"));
        assertEquals(100.0, lastPrice(client.fetch(ChartRange.DAY, USER_COIN, quote(95),
                ChartCurrency.USD, NOW)), 1e-9);
    }

    @Test
    public void litecoinUsesKrakenForAllTime() throws Exception {
        ChartSeries result = client.fetch(ChartRange.ALL, Coin.LITECOIN, null,
                ChartCurrency.USD, NOW);

        assertEquals(3.0, result.points.get(0).price, 1e-9);
        assertEquals(1, urls.size());
        assertTrue(urls.get(0).contains("pair=LTCUSD"));
    }

    @Test
    public void krakenErrorIsReported() throws Exception {
        try {
            ChartDataClient.parseKraken("{\"error\":[\"EQuery:Unknown asset pair\"]}");
            fail();
        } catch (IllegalStateException expected) {
            assertEquals("EQuery:Unknown asset pair", expected.getMessage());
        }
    }

    @Test
    public void coinGeckoPricesAreLimitedToTheRange() throws Exception {
        String json = "{\"prices\":[[" + (NOW - 2 * HOUR) + ",1],[" + (NOW - HOUR / 2)
                + ",2],[" + NOW + ",3]]}";

        assertEquals(2, ChartDataClient.parseCoinGecko(json, ChartRange.HOUR, NOW)
                .points.size());
        assertEquals(3, ChartDataClient.parseCoinGecko(json, ChartRange.ALL, NOW)
                .points.size());
    }

    @Test
    public void longHistoryIsThinnedOutButKeepsTheLatestPrice() throws Exception {
        StringBuilder json = new StringBuilder("{\"values\":[");
        for (int day = 1; day <= 1001; day++) {
            if (day > 1) json.append(',');
            json.append("{\"x\":").append(day * 86400L).append(",\"y\":").append(day).append('}');
        }

        ChartSeries result = ChartDataClient.parseBlockchain(json.append("]}").toString());

        assertTrue(result.points.size() < 400);
        assertEquals(1001.0, lastPrice(result), 1e-9);
    }

    @Test
    public void tenMonthRangeUsesDailyCandles() {
        assertEquals(300L * 24 * 60 * 60, ChartRange.TEN_MONTHS.durationSeconds);
        assertEquals(24 * 60 * 60, ChartRange.TEN_MONTHS.granularitySeconds);
    }

    @Test
    public void fourteenDayRangeUsesSixHourCandles() {
        assertEquals(14L * 24 * 60 * 60, ChartRange.FOURTEEN_DAYS.durationSeconds);
        assertEquals(6 * 60 * 60, ChartRange.FOURTEEN_DAYS.granularitySeconds);
    }

    @Test
    public void candlesAreFilteredAndSorted() throws Exception {
        long nowSeconds = NOW / 1000L;
        String json = "[[" + nowSeconds + ",1,2,1,120,3],"
                + "[" + (nowSeconds - 300) + ",1,2,1,110,3],"
                + "[" + (nowSeconds - 7200) + ",1,2,1,90,3]]";

        ChartSeries result = ChartDataClient.parseCandles(json, ChartRange.HOUR, NOW);

        assertEquals(2, result.points.size());
        assertEquals(110.0, result.points.get(0).price, 0.001);
        assertEquals(120.0, result.points.get(1).price, 0.001);
    }

    @Test
    public void eurUsesRateFromSameOrPreviousBusinessDay() throws Exception {
        ChartSeries usd = ChartDataClient.parseBlockchain("{\"values\":["
                + "{\"x\":1609459200,\"y\":100},{\"x\":1609545600,\"y\":200}]}");

        ChartSeries result = ChartDataClient.toEur(usd,
                "{\"rates\":{\"2021-01-01\":{\"EUR\":0.8}}}");

        assertEquals(80.0, result.points.get(0).price, 0.001);
        assertEquals(160.0, result.points.get(1).price, 0.001);
    }

    @Test(expected = IllegalStateException.class)
    public void missingExchangeRatesAreAnError() throws Exception {
        ChartDataClient.toEur(new ChartSeries(Collections.emptyList()), "{\"rates\":{}}");
    }
}
