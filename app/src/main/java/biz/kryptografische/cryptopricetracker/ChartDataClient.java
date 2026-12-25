package biz.kryptografische.cryptopricetracker;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URLEncoder;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

/**
 * Loads price history. All sources deliver USD; EUR is converted with the
 * exchange rate of each day, so both currencies share the same downloads.
 */
final class ChartDataClient {
    private static final String COINBASE_CANDLES =
            "https://api.exchange.coinbase.com/products/%s-USD/candles?granularity=%d";
    private static final String BLOCKCHAIN_ALL =
            "https://api.blockchain.info/charts/market-price?timespan=all&format=json";
    private static final String KRAKEN_WEEKLY =
            "https://api.kraken.com/0/public/OHLC?interval=10080&pair=%sUSD";
    private static final String COINGECKO_CHART =
            "https://api.coingecko.com/api/v3/coins/%s/market_chart?vs_currency=usd&days=%d";
    private static final String EXCHANGE_HISTORY =
            "https://api.frankfurter.dev/v1/%s..?base=USD&symbols=EUR";
    private static final long MINUTE_MS = 60_000L;
    private static final long DAY_MS = 24L * 60L * MINUTE_MS;
    private static final int MAX_POINTS = 260;

    private final ResponseCache cache;

    ChartDataClient(ResponseCache cache) {
        this.cache = cache;
    }

    /** @param known last known price of the coin, or null */
    ChartSeries fetch(ChartRange range, Coin coin, Quote known, ChartCurrency currency,
                      long now) throws Exception {
        ChartSeries usd = fetchUsd(range, coin, known, now);
        if (currency == ChartCurrency.USD) return usd;
        // Starting at a new year keeps the address, and with it the cache, stable.
        int year = Instant.ofEpochMilli(now).atZone(ZoneOffset.UTC).getYear();
        String start = range == ChartRange.ALL ? "2009-01-01" : (year - 1) + "-01-01";
        return toEur(usd, cache.get(String.format(Locale.US, EXCHANGE_HISTORY, start),
                DAY_MS, now));
    }

    private ChartSeries fetchUsd(ChartRange range, Coin coin, Quote known, long now)
            throws Exception {
        long maxAge = maxAgeMillis(range);
        String symbol = URLEncoder.encode(coin.symbol.toUpperCase(Locale.ROOT), "UTF-8");
        try {
            ChartSeries series;
            if (range != ChartRange.ALL) {
                series = parseCandles(cache.get(String.format(Locale.US, COINBASE_CANDLES,
                        symbol, range.granularitySeconds), maxAge, now), range, now);
            } else if (coin.isBitcoin()) {
                series = parseBlockchain(cache.get(BLOCKCHAIN_ALL, maxAge, now));
            } else {
                series = parseKraken(cache.get(
                        String.format(Locale.US, KRAKEN_WEEKLY, symbol), maxAge, now));
            }
            double last = series.points.get(series.points.size() - 1).price;
            if (coin.matchesExchangePrice(last, known)) return series;
        } catch (Exception ignored) {
            // Not traded there or not reachable: CoinGecko knows every coin.
        }
        String id = URLEncoder.encode(coin.id, "UTF-8");
        return parseCoinGecko(cache.get(String.format(Locale.US, COINGECKO_CHART,
                id, coinGeckoDays(range)), maxAge, now), range, now);
    }

    private static long maxAgeMillis(ChartRange range) {
        switch (range) {
            case HOUR: return 2 * MINUTE_MS;
            case DAY: return 5 * MINUTE_MS;
            case FOUR_DAYS: return 30 * MINUTE_MS;
            case FOURTEEN_DAYS:
            case FOUR_WEEKS: return 120 * MINUTE_MS;
            default: return DAY_MS;
        }
    }

    /** Few different values, so that several ranges share one download. */
    private static int coinGeckoDays(ChartRange range) {
        switch (range) {
            case HOUR:
            case DAY: return 1;
            case FOUR_DAYS:
            case FOURTEEN_DAYS:
            case FOUR_WEEKS: return 28;
            default: return 365;
        }
    }

    static ChartSeries parseCandles(String json, ChartRange range, long nowMillis)
            throws Exception {
        JSONArray candles = new JSONArray(json);
        List<ChartPoint> points = new ArrayList<>();
        long cutoffMillis = nowMillis - range.durationSeconds * 1000L
                - range.granularitySeconds * 1000L;
        for (int index = 0; index < candles.length(); index++) {
            JSONArray candle = candles.getJSONArray(index);
            long timestamp = candle.getLong(0) * 1000L;
            if (timestamp >= cutoffMillis) addPoint(points, timestamp, candle.getDouble(4));
        }
        return toSeries(points);
    }

    static ChartSeries parseBlockchain(String json) throws Exception {
        JSONArray values = new JSONObject(json).getJSONArray("values");
        List<ChartPoint> points = new ArrayList<>();
        for (int index = 0; index < values.length(); index++) {
            JSONObject item = values.getJSONObject(index);
            addPoint(points, item.getLong("x") * 1000L, item.getDouble("y"));
        }
        return toSeries(points);
    }

    static ChartSeries parseKraken(String json) throws Exception {
        JSONObject root = new JSONObject(json);
        JSONArray errors = root.optJSONArray("error");
        if (errors != null && errors.length() > 0) {
            throw new IllegalStateException(errors.getString(0));
        }
        JSONObject result = root.getJSONObject("result");
        List<ChartPoint> points = new ArrayList<>();
        Iterator<String> keys = result.keys();
        while (keys.hasNext()) {
            // The pair has Kraken's internal name; the only other entry is "last".
            JSONArray candles = result.optJSONArray(keys.next());
            if (candles == null) continue;
            for (int index = 0; index < candles.length(); index++) {
                JSONArray candle = candles.getJSONArray(index);
                addPoint(points, candle.getLong(0) * 1000L, candle.getDouble(4));
            }
        }
        return toSeries(points);
    }

    static ChartSeries parseCoinGecko(String json, ChartRange range, long nowMillis)
            throws Exception {
        JSONArray prices = new JSONObject(json).getJSONArray("prices");
        long cutoffMillis = range == ChartRange.ALL
                ? Long.MIN_VALUE : nowMillis - range.durationSeconds * 1000L;
        List<ChartPoint> points = new ArrayList<>();
        for (int index = 0; index < prices.length(); index++) {
            JSONArray item = prices.getJSONArray(index);
            long timestamp = item.getLong(0);
            if (timestamp >= cutoffMillis && !item.isNull(1)) {
                addPoint(points, timestamp, item.getDouble(1));
            }
        }
        return toSeries(points);
    }

    /** Weekends and holidays have no rate and use the one before. */
    static ChartSeries toEur(ChartSeries usd, String exchangeJson) throws Exception {
        JSONObject rateValues = new JSONObject(exchangeJson).getJSONObject("rates");
        NavigableMap<LocalDate, Double> rates = new TreeMap<>();
        Iterator<String> dates = rateValues.keys();
        while (dates.hasNext()) {
            String date = dates.next();
            rates.put(LocalDate.parse(date), rateValues.getJSONObject(date).getDouble("EUR"));
        }
        if (rates.isEmpty()) throw new IllegalStateException("No exchange rates");
        List<ChartPoint> points = new ArrayList<>();
        for (ChartPoint point : usd.points) {
            LocalDate date = Instant.ofEpochMilli(point.timestampMillis)
                    .atZone(ZoneOffset.UTC).toLocalDate();
            Map.Entry<LocalDate, Double> rate = rates.floorEntry(date);
            if (rate == null) rate = rates.firstEntry();
            points.add(new ChartPoint(point.timestampMillis, point.price * rate.getValue()));
        }
        return new ChartSeries(points);
    }

    private static void addPoint(List<ChartPoint> points, long timestamp, double price) {
        if (price > 0 && Double.isFinite(price)) points.add(new ChartPoint(timestamp, price));
    }

    /** Sorts the points and thins them out, always keeping the latest one. */
    private static ChartSeries toSeries(List<ChartPoint> points) {
        if (points.size() < 2) throw new IllegalStateException("Not enough chart data");
        points.sort(Comparator.comparingLong(point -> point.timestampMillis));
        int stride = Math.max(1, points.size() / MAX_POINTS);
        List<ChartPoint> result = new ArrayList<>();
        for (int index = (points.size() - 1) % stride; index < points.size(); index += stride) {
            result.add(points.get(index));
        }
        return new ChartSeries(result);
    }
}
