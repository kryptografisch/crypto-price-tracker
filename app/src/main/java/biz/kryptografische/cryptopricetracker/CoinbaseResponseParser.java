package biz.kryptografische.cryptopricetracker;

import org.json.JSONObject;

final class CoinbaseResponseParser {
    private CoinbaseResponseParser() {}

    static Quote parseStats(String json, long updatedAt) throws Exception {
        JSONObject stats = new JSONObject(json);
        double last = stats.getDouble("last");
        double open = stats.getDouble("open");
        if (!Double.isFinite(last) || last <= 0) throw new IllegalStateException("No price");
        return new Quote(
                last,
                open > 0 ? (last - open) / open * 100.0 : Double.NaN,
                stats.getDouble("high"),
                stats.getDouble("low"),
                updatedAt);
    }
}
