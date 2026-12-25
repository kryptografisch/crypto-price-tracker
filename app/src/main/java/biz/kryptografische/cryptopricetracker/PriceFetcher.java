package biz.kryptografische.cryptopricetracker;

import org.json.JSONObject;

import java.net.URLEncoder;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Fetches prices for all coins, with as few requests as possible. */
final class PriceFetcher {
    interface Http {
        String get(String url) throws Exception;
    }

    private static final String COINGECKO_MARKETS =
            "https://api.coingecko.com/api/v3/coins/markets"
                    + "?vs_currency=usd&price_change_percentage=24h&ids=";
    private static final String COINBASE_STATS =
            "https://api.exchange.coinbase.com/products/%s-USD/stats";
    private static final String EUR_RATE =
            "https://api.frankfurter.dev/v1/latest?base=USD&symbols=EUR";
    private static final long EUR_RATE_MAX_AGE_MS = 24L * 60L * 60L * 1000L;

    private final Http http;

    PriceFetcher(Http http) {
        this.http = http;
    }

    PriceSnapshot fetch(List<Coin> coins, PriceSnapshot previous, long now) throws Exception {
        Map<String, Quote> quotes;
        try {
            quotes = CoinGeckoResponseParser.parseMarkets(
                    http.get(COINGECKO_MARKETS + joinIds(coins)), now);
        } catch (Exception primaryError) {
            quotes = fetchFromCoinbase(coins, previous, now, primaryError);
        }
        return updateEurRate(previous.merge(quotes, coins), now);
    }

    private Map<String, Quote> fetchFromCoinbase(List<Coin> coins, PriceSnapshot previous,
                                                 long now, Exception primaryError)
            throws Exception {
        Map<String, Quote> quotes = new HashMap<>();
        Exception lastError = primaryError;
        for (Coin coin : coins) {
            try {
                String symbol = URLEncoder.encode(coin.symbol.toUpperCase(Locale.ROOT), "UTF-8");
                Quote quote = CoinbaseResponseParser.parseStats(
                        http.get(String.format(Locale.US, COINBASE_STATS, symbol)), now);
                if (isSameCoin(coin, quote, previous.quote(coin.id))) quotes.put(coin.id, quote);
            } catch (Exception error) {
                // Not every coin is traded on Coinbase; the others may still work.
                if (error != primaryError) error.addSuppressed(primaryError);
                lastError = error;
            }
        }
        if (quotes.isEmpty()) throw lastError;
        return quotes;
    }

    /**
     * Coinbase only knows ticker symbols, which different coins can share. For
     * coins added by the user the price must be close to the last known one.
     */
    private static boolean isSameCoin(Coin coin, Quote quote, Quote previous) {
        if (coin.id.equals(Coin.BITCOIN.id) || coin.id.equals(Coin.LITECOIN.id)) return true;
        if (previous == null) return false;
        double factor = quote.usd / previous.usd;
        return factor > 0.5 && factor < 2.0;
    }

    private PriceSnapshot updateEurRate(PriceSnapshot snapshot, long now) {
        long age = now - snapshot.eurRateFetchedAt;
        if (Double.isFinite(snapshot.eurPerUsd) && age >= 0 && age < EUR_RATE_MAX_AGE_MS) {
            return snapshot;
        }
        try {
            double rate = new JSONObject(http.get(EUR_RATE))
                    .getJSONObject("rates").getDouble("EUR");
            return rate > 0 ? snapshot.withEurRate(rate, now) : snapshot;
        } catch (Exception error) {
            // The previous rate stays in use and the next refresh tries again.
            return snapshot;
        }
    }

    private static String joinIds(List<Coin> coins) throws Exception {
        StringBuilder ids = new StringBuilder();
        for (Coin coin : coins) {
            if (ids.length() > 0) ids.append(',');
            ids.append(URLEncoder.encode(coin.id, "UTF-8"));
        }
        return ids.toString();
    }
}
