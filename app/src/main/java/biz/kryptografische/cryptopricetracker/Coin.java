package biz.kryptografische.cryptopricetracker;

/** A coin the user follows, identified by its unique CoinGecko ID. */
final class Coin {
    static final Coin BITCOIN = new Coin("bitcoin", "BTC", "Bitcoin", true);
    static final Coin LITECOIN = new Coin("litecoin", "LTC", "Litecoin", true);

    final String id;
    final String symbol;
    final String name;
    /** Whether tapping the coin in the app or widget cycles through this one. */
    final boolean inRotation;

    Coin(String id, String symbol, String name, boolean inRotation) {
        this.id = id;
        this.symbol = symbol;
        this.name = name;
        this.inRotation = inRotation;
    }
}
