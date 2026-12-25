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

    /**
     * The coin to show for a remembered ID. If it has been removed or taken out
     * of the rotation since, the first coin in the rotation is shown instead.
     */
    Coin resolve(String id) {
        List<Coin> rotation = rotation();
        for (Coin coin : rotation) {
            if (coin.id.equals(id)) return coin;
        }
        return rotation.get(0);
    }

    /** Coins the user can switch between. Never empty. */
    List<Coin> rotation() {
        List<Coin> result = new ArrayList<>();
        for (Coin coin : coins) {
            if (coin.inRotation) result.add(coin);
        }
        return result.isEmpty() ? coins.subList(0, 1) : result;
    }

    /** The next coin in the rotation, or the current one if there is no other. */
    Coin next(String currentId) {
        List<Coin> rotation = rotation();
        int current = rotation.indexOf(resolve(currentId));
        return rotation.get((current + 1) % rotation.size());
    }

    boolean contains(String id) {
        return indexOf(id) >= 0;
    }

    CoinList withAdded(Coin coin) {
        if (contains(coin.id)) return this;
        List<Coin> changed = new ArrayList<>(coins);
        changed.add(coin);
        return new CoinList(changed);
    }

    /** The last remaining coin cannot be removed. */
    CoinList withRemoved(String id) {
        int index = indexOf(id);
        if (index < 0 || coins.size() == 1) return this;
        List<Coin> changed = new ArrayList<>(coins);
        changed.remove(index);
        CoinList result = new CoinList(changed);
        // If only hidden coins are left, the first one becomes visible.
        return result.withRotation(result.rotation().get(0).id, true);
    }

    /** @param offset -1 for one place up, 1 for one place down */
    CoinList withMoved(String id, int offset) {
        int index = indexOf(id);
        int target = index + offset;
        if (index < 0 || target < 0 || target >= coins.size()) return this;
        List<Coin> changed = new ArrayList<>(coins);
        Collections.swap(changed, index, target);
        return new CoinList(changed);
    }

    CoinList withRotation(String id, boolean inRotation) {
        int index = indexOf(id);
        if (index < 0) return this;
        Coin coin = coins.get(index);
        List<Coin> changed = new ArrayList<>(coins);
        changed.set(index, new Coin(coin.id, coin.symbol, coin.name, inRotation));
        return new CoinList(changed);
    }

    private int indexOf(String id) {
        for (int index = 0; index < coins.size(); index++) {
            if (coins.get(index).id.equals(id)) return index;
        }
        return -1;
    }

    /**
     * The coin whose BTC ratio is shown next to the given one: the coin itself,
     * or for Bitcoin the first other coin. Null if there is no other coin.
     */
    Coin ratioCoin(Coin shown) {
        if (!shown.isBitcoin()) return shown;
        for (Coin coin : coins) {
            if (!coin.isBitcoin()) return coin;
        }
        return null;
    }

    /** Coins to fetch. Bitcoin is always included because ratios need it. */
    List<Coin> coinsToFetch() {
        List<Coin> result = new ArrayList<>(coins);
        for (Coin coin : coins) {
            if (coin.isBitcoin()) return result;
        }
        result.add(Coin.BITCOIN);
        return result;
    }
}
