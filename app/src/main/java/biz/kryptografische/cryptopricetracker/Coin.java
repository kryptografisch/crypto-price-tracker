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

    boolean isBitcoin() {
        return id.equals(BITCOIN.id);
    }

    /** Currency sign if there is one, otherwise the ticker symbol. */
    String sign() {
        if (isBitcoin()) return "₿";
        if (id.equals(LITECOIN.id)) return "Ł";
        return symbol;
    }

    /**
     * Whether an exchange price belongs to this coin. Exchanges only know ticker
     * symbols, which different coins can share, so for coins added by the user
     * the price must be close to the last known one.
     */
    boolean matchesExchangePrice(double usd, Quote known) {
        if (isBitcoin() || id.equals(LITECOIN.id)) return true;
        if (known == null) return false;
        double factor = usd / known.usd;
        return factor > 0.5 && factor < 2.0;
    }
}
