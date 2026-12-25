package biz.kryptografische.cryptopricetracker;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** The user's coins in display order. Never empty. */
final class CoinList {
    static final CoinList DEFAULT =
            new CoinList(Arrays.asList(Coin.BITCOIN, Coin.LITECOIN));

    final List<Coin> coins;

    CoinList(List<Coin> coins) {
        if (coins.isEmpty()) throw new IllegalArgumentException("No coins");
        this.coins = Collections.unmodifiableList(new ArrayList<>(coins));
    }

    static CoinList fromJson(String json) {
        if (json == null) return DEFAULT;
        try {
            JSONArray array = new JSONArray(json);
            List<Coin> coins = new ArrayList<>();
            for (int index = 0; index < array.length(); index++) {
                JSONObject item = array.getJSONObject(index);
                coins.add(new Coin(item.getString("id"), item.getString("symbol"),
                        item.getString("name"), item.getBoolean("rotation")));
            }
            return coins.isEmpty() ? DEFAULT : new CoinList(coins);
        } catch (JSONException error) {
            return DEFAULT;
        }
    }

    String toJson() {
        JSONArray array = new JSONArray();
        try {
            for (Coin coin : coins) {
                array.put(new JSONObject()
                        .put("id", coin.id)
                        .put("symbol", coin.symbol)
                        .put("name", coin.name)
                        .put("rotation", coin.inRotation));
            }
        } catch (JSONException error) {
            throw new IllegalStateException(error);
        }
        return array.toString();
    }

    /** The coin to show for a remembered ID, which may have been removed since. */
    Coin resolve(String id) {
        for (Coin coin : coins) {
            if (coin.id.equals(id)) return coin;
        }
        for (Coin coin : coins) {
            if (coin.inRotation) return coin;
        }
        return coins.get(0);
    }

    /** The next coin in the rotation, or the current one if there is no other. */
    Coin next(String currentId) {
        Coin current = resolve(currentId);
        int start = coins.indexOf(current);
        for (int step = 1; step < coins.size(); step++) {
            Coin candidate = coins.get((start + step) % coins.size());
            if (candidate.inRotation) return candidate;
        }
        return current;
    }

    /**
     * The coin whose BTC ratio is shown next to the given one: the coin itself,
     * or for Bitcoin the first other coin. Null if there is no other coin.
     */
    Coin ratioCoin(Coin shown) {
        if (!shown.id.equals(Coin.BITCOIN.id)) return shown;
        for (Coin coin : coins) {
            if (!coin.id.equals(Coin.BITCOIN.id)) return coin;
        }
        return null;
    }

    /** Coins to fetch. Bitcoin is always included because ratios need it. */
    List<Coin> coinsToFetch() {
        List<Coin> result = new ArrayList<>(coins);
        for (Coin coin : coins) {
            if (coin.id.equals(Coin.BITCOIN.id)) return result;
        }
        result.add(Coin.BITCOIN);
        return result;
    }
}
