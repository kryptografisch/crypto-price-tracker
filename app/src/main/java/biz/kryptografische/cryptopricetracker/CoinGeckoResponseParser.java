package biz.kryptografische.cryptopricetracker;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.Map;

final class CoinGeckoResponseParser {
    private CoinGeckoResponseParser() {}

    /** Quotes by coin ID. Coins without a usable price are left out. */
    static Map<String, Quote> parseMarkets(String json, long updatedAt) throws Exception {
        JSONArray markets = new JSONArray(json);
        Map<String, Quote> quotes = new HashMap<>();
        for (int index = 0; index < markets.length(); index++) {
            JSONObject market = markets.getJSONObject(index);
            double price = market.optDouble("current_price", Double.NaN);
            if (!Double.isFinite(price) || price <= 0) continue;
            quotes.put(market.getString("id"), new Quote(
                    price,
                    market.optDouble("price_change_percentage_24h", Double.NaN),
                    market.optDouble("high_24h", Double.NaN),
                    market.optDouble("low_24h", Double.NaN),
                    updatedAt));
        }
        if (quotes.isEmpty()) throw new IllegalStateException("No prices");
        return quotes;
    }
}
