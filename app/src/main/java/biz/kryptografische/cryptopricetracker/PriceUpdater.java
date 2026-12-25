package biz.kryptografische.cryptopricetracker;

import android.content.Context;
import android.util.Log;

import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;

final class PriceUpdater {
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
                WidgetRenderer.renderAll(context);
                return true;
            }
            PriceFetcher fetcher = new PriceFetcher(PriceUpdater::get);
            request = new FutureTask<>(() -> fetcher.fetch(coins, previous, now));
            new Thread(request, "price-http").start();
            PriceSnapshot updated = request.get(TOTAL_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            store.saveSnapshot(updated);
            WidgetRenderer.renderAll(context);
            AlertNotifier.check(context, updated);
            // Last, so that prices and alerts never wait for images.
            if (CoinLogos.downloadMissing(context, coins, fetcher.logoUrls())) {
                store.saveLogosChanged(now);
                WidgetRenderer.renderAll(context);
            }
            return true;
        } catch (TimeoutException error) {
            request.cancel(true);
            handleFailure(context, error);
            return false;
        } catch (InterruptedException error) {
            request.cancel(true);
            Thread.currentThread().interrupt();
            handleFailure(context, error);
            return false;
        } catch (ExecutionException error) {
            handleFailure(context, error);
            return false;
        } finally {
            UPDATE_IN_PROGRESS.set(false);
        }
    }

    /** Keeps the previous prices and ends the dimming that shows a refresh. */
    static void handleFailure(Context context, Throwable error) {
        Log.w("PriceUpdater", "Update failed", error);
        WidgetRenderer.renderAll(context);
    }

    private static String get(String url) throws Exception {
        return HttpClient.get(url, 2_500, 2_500);
    }
}
