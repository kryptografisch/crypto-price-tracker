package biz.kryptografische.cryptopricetracker;

import android.content.Context;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;

final class PriceUpdater {
    private static final String USER_AGENT = "CryptoPriceTracker";
    private static final long MIN_REFRESH_AGE_MS = 60_000L;
    private static final long TOTAL_TIMEOUT_SECONDS = 25L;
    private static final AtomicBoolean UPDATE_IN_PROGRESS = new AtomicBoolean(false);

    private PriceUpdater() {}

    /**
     * Fetches prices unless the stored ones are less than a minute old.
     *
     * @param force fetch in any case, for a refresh requested by the user
     */
    static boolean update(Context context, boolean force) {
        if (!UPDATE_IN_PROGRESS.compareAndSet(false, true)) {
            // Another entry point is already fetching the same data.
            return true;
        }
        FutureTask<PriceSnapshot> request = null;
        PriceStore store = new PriceStore(context);
        try {
            List<Coin> coins = store.coins().coinsToFetch();
            PriceSnapshot previous = store.snapshot();
            long now = System.currentTimeMillis();
            if (!force && previous.isFresh(coins, now, MIN_REFRESH_AGE_MS)) {
                renderSafely(context);
                return true;
            }
            request = new FutureTask<>(
                    () -> new PriceFetcher(PriceUpdater::get).fetch(coins, previous, now));
            new Thread(request, "price-http").start();
            store.saveSnapshot(request.get(TOTAL_TIMEOUT_SECONDS, TimeUnit.SECONDS));
            renderSafely(context);
            return true;
        } catch (TimeoutException error) {
            request.cancel(true);
            saveError(context, "Timeout");
            return false;
        } catch (InterruptedException error) {
            request.cancel(true);
            Thread.currentThread().interrupt();
            saveError(context, "Interrupted");
            return false;
        } catch (ExecutionException error) {
            Throwable cause = error.getCause();
            saveError(context, cause == null ? "Network" : cause.getClass().getSimpleName());
            return false;
        } finally {
            UPDATE_IN_PROGRESS.set(false);
        }
    }

    static void recordUnexpectedError(Context context, Throwable error) {
        String name = error == null ? "Unexpected" : error.getClass().getSimpleName();
        saveError(context, name);
    }

    private static void saveError(Context context, String errorName) {
        new PriceStore(context).saveError(errorName);
        renderSafely(context);
    }

    private static void renderSafely(Context context) {
        try {
            WidgetRenderer.renderAll(context, false);
        } catch (RuntimeException ignored) {
            // The fetched data remains cached even if a launcher rejects one render.
        }
    }

    private static String get(String endpoint) throws Exception {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(endpoint).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(2_500);
            connection.setReadTimeout(2_500);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("User-Agent", USER_AGENT);

            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                throw new IllegalStateException("HTTP " + status);
            }
            return readFully(connection.getInputStream());
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static String readFully(InputStream stream) throws Exception {
        StringBuilder result = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                result.append(line);
            }
        }
        return result.toString();
    }
}
