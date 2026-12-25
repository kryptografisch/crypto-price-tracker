package biz.kryptografische.cryptopricetracker;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** All stored quotes by coin ID, plus the EUR value of one US dollar. */
final class PriceSnapshot {
    static final PriceSnapshot EMPTY =
            new PriceSnapshot(Collections.emptyMap(), Double.NaN, 0L);

    final Map<String, Quote> quotes;
    /** NaN until the first exchange rate has been fetched. */
    final double eurPerUsd;
    final long eurRateFetchedAt;

    PriceSnapshot(Map<String, Quote> quotes, double eurPerUsd, long eurRateFetchedAt) {
        this.quotes = Collections.unmodifiableMap(new HashMap<>(quotes));
        this.eurPerUsd = eurPerUsd;
        this.eurRateFetchedAt = eurRateFetchedAt;
    }

    /** Null if there is no price for this coin yet. */
    Quote quote(String coinId) {
        return quotes.get(coinId);
    }

    /** Price of the coin in BTC, or NaN if one of the two prices is missing. */
    double btcRatio(String coinId) {
        Quote coin = quotes.get(coinId);
        Quote bitcoin = quotes.get(Coin.BITCOIN.id);
        return coin == null || bitcoin == null ? Double.NaN : coin.usd / bitcoin.usd;
    }

    boolean isFresh(List<Coin> coins, long now, long maxAgeMillis) {
        for (Coin coin : coins) {
            Quote quote = quotes.get(coin.id);
            if (quote == null) return false;
            long age = now - quote.updatedAt;
            if (age < 0 || age >= maxAgeMillis) return false;
        }
        return true;
    }

    /**
     * Adds new quotes, keeps the previous one for any coin that was not updated
     * and drops coins that are no longer followed.
     */
    PriceSnapshot merge(Map<String, Quote> updates, List<Coin> coins) {
        Map<String, Quote> merged = new HashMap<>();
        for (Coin coin : coins) {
            Quote quote = updates.containsKey(coin.id)
                    ? updates.get(coin.id) : quotes.get(coin.id);
            if (quote != null) merged.put(coin.id, quote);
        }
        return new PriceSnapshot(merged, eurPerUsd, eurRateFetchedAt);
    }

    PriceSnapshot withEurRate(double rate, long fetchedAt) {
        return new PriceSnapshot(quotes, rate, fetchedAt);
    }

    static PriceSnapshot fromJson(String json) {
        if (json == null) return EMPTY;
        try {
            JSONObject root = new JSONObject(json);
            JSONObject items = root.getJSONObject("quotes");
            Map<String, Quote> quotes = new HashMap<>();
            Iterator<String> ids = items.keys();
            while (ids.hasNext()) {
                String id = ids.next();
                JSONObject item = items.getJSONObject(id);
                quotes.put(id, new Quote(
                        item.getDouble("usd"),
                        item.optDouble("change", Double.NaN),
                        item.optDouble("high", Double.NaN),
                        item.optDouble("low", Double.NaN),
                        item.getLong("updatedAt")));
            }
            return new PriceSnapshot(quotes, root.optDouble("eurPerUsd", Double.NaN),
                    root.optLong("eurRateFetchedAt", 0L));
        } catch (JSONException error) {
            return EMPTY;
        }
    }

    String toJson() {
        try {
            JSONObject items = new JSONObject();
            for (Map.Entry<String, Quote> entry : quotes.entrySet()) {
                Quote quote = entry.getValue();
                JSONObject item = new JSONObject()
                        .put("usd", quote.usd)
                        .put("updatedAt", quote.updatedAt);
                putIfFinite(item, "change", quote.changePercent);
                putIfFinite(item, "high", quote.highUsd);
                putIfFinite(item, "low", quote.lowUsd);
                items.put(entry.getKey(), item);
            }
            JSONObject root = new JSONObject()
                    .put("quotes", items)
                    .put("eurRateFetchedAt", eurRateFetchedAt);
            putIfFinite(root, "eurPerUsd", eurPerUsd);
            return root.toString();
        } catch (JSONException error) {
            throw new IllegalStateException(error);
        }
    }

    /** JSON has no NaN, so missing values are left out. */
    private static void putIfFinite(JSONObject target, String key, double value)
            throws JSONException {
        if (Double.isFinite(value)) target.put(key, value);
    }
}
