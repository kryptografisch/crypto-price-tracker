package biz.kryptografische.cryptopricetracker;

import org.junit.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class AlertListTest {
    private AlertList alerts = AlertList.EMPTY;

    private static Alert usd(boolean above, double limit) {
        return new Alert("litecoin", "LTC", false, above, limit, null);
    }

    private static Alert btc(boolean above, double limit) {
        return new Alert("litecoin", "LTC", true, above, limit, null);
    }

    private static Quote quote(double usd, long updatedAt) {
        return new Quote(usd, Double.NaN, Double.NaN, Double.NaN, updatedAt);
    }

    private static PriceSnapshot prices(Quote bitcoin, Quote litecoin) {
        Map<String, Quote> quotes = new HashMap<>();
        if (bitcoin != null) quotes.put("bitcoin", bitcoin);
        if (litecoin != null) quotes.put("litecoin", litecoin);
        return new PriceSnapshot(quotes, Double.NaN, 0L);
    }

    /** Checks like a background update does and returns the number of notifications. */
    private int check(PriceSnapshot snapshot) {
        int crossed = alerts.crossed(snapshot).size();
        // The state has to survive until the next update.
        alerts = AlertList.fromJson(alerts.checked(snapshot).toJson());
        return crossed;
    }

    private int checkLitecoin(double usd) {
        return check(prices(quote(100_000, 1), quote(usd, 1)));
    }

    @Test
    public void notifiesOncePerCrossingUpwards() {
        alerts = alerts.withAdded(usd(true, 100));

        assertEquals(0, checkLitecoin(99));
        assertEquals(1, checkLitecoin(100));
        assertEquals(0, checkLitecoin(120));
        assertEquals(0, checkLitecoin(99));
        assertEquals(1, checkLitecoin(101));
    }

    @Test
    public void notifiesOncePerCrossingDownwards() {
        alerts = alerts.withAdded(usd(false, 100));

        assertEquals(0, checkLitecoin(101));
        assertEquals(1, checkLitecoin(99));
        assertEquals(0, checkLitecoin(90));
        assertEquals(0, checkLitecoin(101));
        assertEquals(1, checkLitecoin(100));
    }

    @Test
    public void limitAlreadyReachedWaitsForTheNextCrossing() {
        alerts = alerts.withAdded(usd(true, 100));

        assertEquals(0, checkLitecoin(150));
        assertEquals(0, checkLitecoin(90));
        assertEquals(1, checkLitecoin(150));
    }

    @Test
    public void ratioIsComparedInBitcoin() {
        alerts = alerts.withAdded(btc(true, 0.00094));

        assertEquals(0, checkLitecoin(93.9));
        assertEquals(1, checkLitecoin(94.1));
    }

    @Test
    public void ratioIgnoresPricesFromDifferentUpdates() {
        alerts = alerts.withAdded(btc(true, 0.001));
        assertEquals(0, check(prices(quote(100_000, 1), quote(90, 1))));

        // Only Bitcoin could be updated.
        assertEquals(0, check(prices(quote(80_000, 2), quote(90, 1))));
        assertEquals(1, check(prices(quote(80_000, 3), quote(90, 3))));
    }

    @Test
    public void missingPriceKeepsTheState() {
        alerts = alerts.withAdded(usd(true, 100));
        assertEquals(0, check(prices(null, null)));
        assertNull(alerts.alerts.get(0).reached);

        assertEquals(0, checkLitecoin(90));
        assertEquals(0, check(prices(quote(100_000, 2), null)));
        assertEquals(1, checkLitecoin(110));
    }

    @Test
    public void findsTheClosestReachedAlertOfTheSameValue() {
        PriceSnapshot snapshot = prices(quote(100_000, 1), quote(95, 1));
        alerts = alerts.withAdded(usd(true, 50)).withAdded(usd(false, 100))
                .withAdded(usd(true, 96)).withAdded(btc(false, 0.0001));

        assertEquals(100, alerts.reached("litecoin", false, snapshot).limit, 0);
        assertNull(alerts.reached("litecoin", true, snapshot));
        assertNull(alerts.reached("bitcoin", false, snapshot));
        assertNull(alerts.reached("litecoin", false, PriceSnapshot.EMPTY));
    }

    @Test
    public void addsEachAlertOnceAndRemovesIt() {
        alerts = alerts.withAdded(usd(true, 100)).withAdded(usd(true, 100))
                .withAdded(usd(false, 100)).withAdded(btc(true, 100));
        assertEquals(3, alerts.alerts.size());

        alerts = alerts.withRemoved(usd(true, 100).key());
        assertEquals(2, alerts.alerts.size());
    }

    @Test
    public void alertsOfRemovedCoinsAreDropped() {
        alerts = alerts.withAdded(usd(true, 100));

        assertEquals(1, alerts.withOnly(CoinList.DEFAULT).alerts.size());
        assertTrue(alerts.withOnly(new CoinList(Collections.singletonList(Coin.BITCOIN)))
                .alerts.isEmpty());
    }

    @Test
    public void badDataGivesNoAlerts() {
        assertTrue(AlertList.fromJson(null).alerts.isEmpty());
        assertTrue(AlertList.fromJson("broken").alerts.isEmpty());
    }
}
