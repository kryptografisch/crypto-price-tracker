package biz.kryptografische.cryptopricetracker;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

public class CoinListTest {
    private static final Coin HIDDEN = new Coin("dogecoin", "DOGE", "Dogecoin", false);

    @Test
    public void nextCyclesInOrderAndSkipsCoinsOutsideTheRotation() {
        CoinList list = new CoinList(Arrays.asList(Coin.BITCOIN, HIDDEN, Coin.LITECOIN));

        assertSame(Coin.LITECOIN, list.next("bitcoin"));
        assertSame(Coin.BITCOIN, list.next("litecoin"));
        assertSame(Coin.LITECOIN, list.next("dogecoin"));
    }

    @Test
    public void nextStaysOnTheOnlyCoin() {
        CoinList list = new CoinList(Collections.singletonList(Coin.LITECOIN));

        assertSame(Coin.LITECOIN, list.next("litecoin"));
    }

    @Test
    public void removedCoinFallsBackToTheFirstInRotation() {
        CoinList list = new CoinList(Arrays.asList(HIDDEN, Coin.LITECOIN));

        assertSame(Coin.LITECOIN, list.resolve("bitcoin"));
        assertSame(Coin.LITECOIN, list.resolve(null));
    }

    @Test
    public void ratioCoinIsTheShownCoinOrTheFirstAfterBitcoin() {
        assertSame(Coin.LITECOIN, CoinList.DEFAULT.ratioCoin(Coin.BITCOIN));
        assertSame(Coin.LITECOIN, CoinList.DEFAULT.ratioCoin(Coin.LITECOIN));
        assertNull(new CoinList(Collections.singletonList(Coin.BITCOIN))
                .ratioCoin(Coin.BITCOIN));
    }

    @Test
    public void bitcoinIsAlwaysFetchedOnce() {
        assertEquals(2, CoinList.DEFAULT.coinsToFetch().size());
        assertEquals(2, new CoinList(Collections.singletonList(Coin.LITECOIN))
                .coinsToFetch().size());
    }

    private static String ids(CoinList list) {
        StringBuilder ids = new StringBuilder();
        for (Coin coin : list.coins) ids.append(coin.id).append(' ');
        return ids.toString().trim();
    }

    @Test
    public void coinsCanBeAddedOnceAndMoved() {
        CoinList list = CoinList.DEFAULT.withAdded(HIDDEN).withAdded(HIDDEN);
        assertEquals("bitcoin litecoin dogecoin", ids(list));

        assertEquals("bitcoin dogecoin litecoin", ids(list.withMoved("dogecoin", -1)));
        assertEquals("litecoin bitcoin dogecoin", ids(list.withMoved("bitcoin", 1)));
        assertEquals(ids(list), ids(list.withMoved("bitcoin", -1)));
        assertEquals(ids(list), ids(list.withMoved("dogecoin", 1)));
        assertEquals(ids(list), ids(list.withMoved("unknown", 1)));
    }

    @Test
    public void removingKeepsAtLeastOneVisibleCoin() {
        CoinList list = new CoinList(Arrays.asList(Coin.BITCOIN, HIDDEN));

        CoinList result = list.withRemoved("bitcoin");

        assertEquals("dogecoin", ids(result));
        assertEquals(true, result.coins.get(0).inRotation);
        assertEquals("dogecoin", ids(result.withRemoved("dogecoin")));
    }

    @Test
    public void rotationCanBeChanged() {
        CoinList list = CoinList.DEFAULT.withRotation("bitcoin", false);

        assertEquals("litecoin", list.resolve("bitcoin").id);
        assertEquals("bitcoin",
                list.withRotation("bitcoin", true).resolve("bitcoin").id);
    }

    @Test
    public void survivesJsonRoundTripAndBadData() {
        CoinList list = new CoinList(Arrays.asList(Coin.LITECOIN, HIDDEN));

        CoinList restored = CoinList.fromJson(list.toJson());

        assertEquals(2, restored.coins.size());
        assertEquals("litecoin", restored.coins.get(0).id);
        assertEquals("DOGE", restored.coins.get(1).symbol);
        assertEquals(false, restored.coins.get(1).inRotation);
        assertSame(CoinList.DEFAULT, CoinList.fromJson("broken"));
        assertSame(CoinList.DEFAULT, CoinList.fromJson("[]"));
        assertSame(CoinList.DEFAULT, CoinList.fromJson(null));
    }
}
