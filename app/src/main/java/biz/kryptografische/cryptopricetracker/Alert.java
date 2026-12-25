package biz.kryptografische.cryptopricetracker;

import org.json.JSONException;
import org.json.JSONObject;

/** Limit for the USD price of a coin or for its price in BTC. */
final class Alert {
    final String coinId;
    final String symbol;
    /** Compares the ratio to BTC instead of the USD price. */
    final boolean inBtc;
    /** Notifies when the value rises to the limit, otherwise when it falls to it. */
    final boolean above;
    final double limit;
    /** Whether the limit was reached at the last check. Null before the first one. */
    final Boolean reached;

    Alert(String coinId, String symbol, boolean inBtc, boolean above, double limit,
          Boolean reached) {
        this.coinId = coinId;
        this.symbol = symbol;
        this.inBtc = inBtc;
        this.above = above;
        this.limit = limit;
        this.reached = reached;
    }

    /** Identifies the alert. Two alerts with the same key would do the same. */
    String key() {
        return coinId + (inBtc ? "/btc" : "/usd") + (above ? "/above/" : "/below/") + limit;
    }

    /** For example "LTC/BTC". */
    String pair() {
        return symbol + (inBtc ? "/BTC" : "/USD");
    }

    /** The value to compare with the limit, or NaN if it is not known. */
    double value(PriceSnapshot snapshot) {
        Quote coin = snapshot.quote(coinId);
        if (coin == null) return Double.NaN;
        if (!inBtc) return coin.usd;
        Quote bitcoin = snapshot.quote(Coin.BITCOIN.id);
        // Prices from different updates would give a ratio that never existed.
        if (bitcoin == null || bitcoin.updatedAt != coin.updatedAt) return Double.NaN;
        return coin.usd / bitcoin.usd;
    }

    /** Null if the value is not known. */
    private Boolean isReached(PriceSnapshot snapshot) {
        double value = value(snapshot);
        if (Double.isNaN(value)) return null;
        return above ? value >= limit : value <= limit;
    }

    /** Whether the limit has been crossed since the last check. */
    boolean isCrossed(PriceSnapshot snapshot) {
        return Boolean.FALSE.equals(reached) && Boolean.TRUE.equals(isReached(snapshot));
    }

    /** Remembers the current state, so that each crossing is reported only once. */
    Alert checked(PriceSnapshot snapshot) {
        Boolean now = isReached(snapshot);
        return now == null ? this : new Alert(coinId, symbol, inBtc, above, limit, now);
    }

    static Alert fromJson(JSONObject item) throws JSONException {
        return new Alert(item.getString("coin"), item.getString("symbol"),
                item.getBoolean("inBtc"), item.getBoolean("above"),
                item.getDouble("limit"),
                item.has("reached") ? item.getBoolean("reached") : null);
    }

    JSONObject toJson() throws JSONException {
        JSONObject item = new JSONObject()
                .put("coin", coinId)
                .put("symbol", symbol)
                .put("inBtc", inBtc)
                .put("above", above)
                .put("limit", limit);
        if (reached != null) item.put("reached", reached.booleanValue());
        return item;
    }
}
