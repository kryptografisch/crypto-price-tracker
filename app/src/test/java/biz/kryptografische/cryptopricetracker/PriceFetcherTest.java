package biz.kryptografische.cryptopricetracker;

import org.junit.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class PriceFetcherTest {
    private static final long HOUR = 3_600_000L;
    private static final long NOW = 1_000L * HOUR;
    private static final List<Coin> COINS = CoinList.DEFAULT.coinsToFetch();
    private static final String MARKETS = "[{\"id\":\"bitcoin\",\"current_price\":50000},"
            + "{\"id\":\"litecoin\",\"current_price\":50}]";
    private static final String RATE = "{\"rates\":{\"EUR\":0.9}}";

    private final List<String> urls = new ArrayList<>();
    private boolean coinGeckoDown;
    private boolean ratesDown;

    private String get(String url) throws Exception {
        urls.add(url);
        if (url.contains("coingecko")) {
            if (coinGeckoDown) throw new IOException("down");
            return MARKETS;
        }
        if (url.contains("frankfurter")) {
            if (ratesDown) throw new IOException("down");
            return RATE;
        }
        if (url.contains("/BTC-USD/")) return stats(60000);
        if (url.contains("/ABC-USD/")) return stats(100);
        throw new IOException("HTTP 404");
    }

    private static String stats(double last) {
        return "{\"last\":\"" + last + "\",\"open\":\"1\",\"high\":\"1\",\"low\":\"1\"}";
    }

    private PriceSnapshot fetch(List<Coin> coins, PriceSnapshot previous, long now)
            throws Exception {
        return new PriceFetcher(this::get).fetch(coins, previous, now);
    }

    @Test
    public void usesOneRequestForAllCoinsAndFetchesTheRateOncePerDay() throws Exception {
        PriceSnapshot first = fetch(COINS, PriceSnapshot.EMPTY, NOW);
        assertEquals(2, urls.size());
        assertTrue(urls.get(0).endsWith("&ids=bitcoin,litecoin"));
        assertEquals(0.001, first.btcRatio("litecoin"), 1e-9);
        assertEquals(0.9, first.eurPerUsd, 1e-9);

        PriceSnapshot second = fetch(COINS, first, NOW + 23 * HOUR);
        assertEquals(3, urls.size());

        fetch(COINS, second, NOW + 25 * HOUR);
        assertEquals(5, urls.size());
    }

    @Test
    public void failedRateRequestDoesNotFailTheUpdate() throws Exception {
        ratesDown = true;

        PriceSnapshot result = fetch(COINS, PriceSnapshot.EMPTY, NOW);

        assertEquals(50.0, result.quote("litecoin").usd, 1e-9);
        assertTrue(Double.isNaN(result.eurPerUsd));
    }

    @Test
    public void fallbackKeepsTheOldQuoteOfCoinsItCannotUpdate() throws Exception {
        PriceSnapshot previous = fetch(COINS, PriceSnapshot.EMPTY, NOW);
        coinGeckoDown = true;

        PriceSnapshot result = fetch(COINS, previous, NOW + HOUR);

        assertEquals(60000.0, result.quote("bitcoin").usd, 1e-9);
        assertEquals(NOW + HOUR, result.quote("bitcoin").updatedAt);
        assertEquals(NOW, result.quote("litecoin").updatedAt);
        assertFalse(result.isFresh(COINS, NOW + HOUR, 60_000L));
    }

    @Test
    public void fallbackRejectsAnotherCoinWithTheSameSymbol() throws Exception {
        coinGeckoDown = true;
        Coin coin = new Coin("abc-token", "ABC", "ABC Token", true);
        List<Coin> coins = Arrays.asList(Coin.BITCOIN, coin);

        assertNull(fetch(coins, PriceSnapshot.EMPTY, NOW).quote("abc-token"));

        PriceSnapshot different = withQuote("abc-token", 0.01);
        assertEquals(0.01, fetch(coins, different, NOW).quote("abc-token").usd, 1e-9);

        PriceSnapshot similar = withQuote("abc-token", 90);
        assertEquals(100.0, fetch(coins, similar, NOW).quote("abc-token").usd, 1e-9);
    }

    @Test
    public void failsIfNoSourceHasAPrice() throws Exception {
        coinGeckoDown = true;
        try {
            fetch(Collections.singletonList(Coin.LITECOIN), PriceSnapshot.EMPTY, NOW);
            fail();
        } catch (IOException expected) {
            assertEquals("HTTP 404", expected.getMessage());
        }
    }

    @Test
    public void snapshotSurvivesJsonRoundTrip() throws Exception {
        PriceSnapshot restored = PriceSnapshot.fromJson(
                fetch(COINS, PriceSnapshot.EMPTY, NOW).toJson());

        assertEquals(50000.0, restored.quote("bitcoin").usd, 1e-9);
        assertTrue(Double.isNaN(restored.quote("bitcoin").changePercent));
        assertEquals(0.9, restored.eurPerUsd, 1e-9);
        assertTrue(restored.isFresh(COINS, NOW + 59_000L, 60_000L));
        assertFalse(restored.isFresh(COINS, NOW + 60_000L, 60_000L));
        assertTrue(PriceSnapshot.fromJson("broken").quotes.isEmpty());
        assertTrue(PriceSnapshot.fromJson(PriceSnapshot.EMPTY.toJson()).quotes.isEmpty());
    }

    private static PriceSnapshot withQuote(String id, double usd) {
        return new PriceSnapshot(Collections.singletonMap(id,
                new Quote(usd, 0, usd, usd, NOW - HOUR)), 0.9, NOW);
    }
}
