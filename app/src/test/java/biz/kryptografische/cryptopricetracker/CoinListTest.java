package biz.kryptografische.cryptopricetracker;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

public class CoinListTest {
    private static final Coin DOGECOIN = new Coin("dogecoin", "DOGE", "Dogecoin");

    @Test
    public void nextCyclesInOrder() {
        CoinList list = new CoinList(Arrays.asList(Coin.BITCOIN, DOGECOIN, Coin.LITECOIN));

        assertSame(DOGECOIN, list.next("bitcoin"));
        assertSame(Coin.LITECOIN, list.next("dogecoin"));
        assertSame(Coin.BITCOIN, list.next("litecoin"));
    }

    @Test
    public void nextStaysOnTheOnlyCoin() {
        CoinList list = new CoinList(Collections.singletonList(Coin.LITECOIN));

        assertSame(Coin.LITECOIN, list.next("litecoin"));
    }

    @Test
    public void removedCoinFallsBackToTheFirst() {
        CoinList list = new CoinList(Arrays.asList(Coin.LITECOIN, DOGECOIN));

        assertSame(Coin.LITECOIN, list.resolve("bitcoin"));
        assertSame(Coin.LITECOIN, list.resolve(null));
        // The first coin is shown for a removed one, so the next is the second.
        assertSame(DOGECOIN, list.next("bitcoin"));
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
        CoinList list = CoinList.DEFAULT.withAdded(DOGECOIN).withAdded(DOGECOIN);
        assertEquals("bitcoin litecoin dogecoin", ids(list));

        assertEquals("bitcoin dogecoin litecoin", ids(list.withMoved("dogecoin", -1)));
        assertEquals("litecoin bitcoin dogecoin", ids(list.withMoved("bitcoin", 1)));
        assertEquals(ids(list), ids(list.withMoved("bitcoin", -1)));
        assertEquals(ids(list), ids(list.withMoved("dogecoin", 1)));
        assertEquals(ids(list), ids(list.withMoved("unknown", 1)));
    }

    @Test
    public void lastCoinCannotBeRemoved() {
        CoinList list = CoinList.DEFAULT.withRemoved("bitcoin");

        assertEquals("litecoin", ids(list));
        assertEquals("litecoin", ids(list.withRemoved("litecoin")));
    }

    @Test
    public void survivesJsonRoundTripAndBadData() {
        CoinList list = new CoinList(Arrays.asList(Coin.LITECOIN, DOGECOIN));

        CoinList restored = CoinList.fromJson(list.toJson());

        assertEquals("litecoin dogecoin", ids(restored));
        assertEquals("DOGE", restored.coins.get(1).symbol);
        assertSame(CoinList.DEFAULT, CoinList.fromJson("broken"));
        assertSame(CoinList.DEFAULT, CoinList.fromJson("[]"));
        assertSame(CoinList.DEFAULT, CoinList.fromJson(null));
    }

    @Test
    public void readsListsSavedWithTheFormerVisibilitySwitch() {
        assertEquals("dogecoin", ids(CoinList.fromJson("[{\"id\":\"dogecoin\","
                + "\"symbol\":\"DOGE\",\"name\":\"Dogecoin\",\"rotation\":false}]")));
    }

    @Test
    public void coinsWithoutAKnownSignShowTheirSymbol() {
        assertEquals("Ð", DOGECOIN.sign());
        assertEquals("ABC", new Coin("abc-token", "ABC", "ABC Token").sign());
    }
}
