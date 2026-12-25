package biz.kryptografische.cryptopricetracker;

/** A coin the user follows, identified by its unique CoinGecko ID. */
final class Coin {
    static final Coin BITCOIN = new Coin("bitcoin", "BTC", "Bitcoin");
    static final Coin LITECOIN = new Coin("litecoin", "LTC", "Litecoin");

    final String id;
    final String symbol;
    final String name;

    Coin(String id, String symbol, String name) {
        this.id = id;
        this.symbol = symbol;
        this.name = name;
    }

    boolean isBitcoin() {
        return id.equals(BITCOIN.id);
    }

    /** Currency sign if there is a common one, otherwise the ticker symbol. */
    String sign() {
        switch (id) {
            case "bitcoin": return "₿";
            case "litecoin": return "Ł";
            case "dogecoin": return "Ð";
            case "ethereum": return "Ξ";
            case "cardano": return "₳";
            case "monero": return "ɱ";
            case "solana": return "◎";
            case "tether": return "₮";
            default: return symbol;
        }
    }

    /**
     * The coin's usual colour, lightened where it would be hard to read on the dark
     * background. Neutral for coins that are not listed here.
     */
    int color() {
        switch (id) {
            case "bitcoin": return 0xFFF7931A;
            case "litecoin": return 0xFF5B93E6;
            case "dogecoin": return 0xFFD1B23F;
            case "ethereum": return 0xFF8198EE;
            case "cardano": return 0xFF4C7DF0;
            case "monero": return 0xFFFF6600;
            case "solana": return 0xFFA974FF;
            case "tether": return 0xFF26A17B;
            case "bitcoin-cash": return 0xFF0AC18E;
            case "binancecoin": return 0xFFF3BA2F;
            case "tron": return 0xFFF0505A;
            case "polkadot": return 0xFFF0409A;
            case "chainlink": return 0xFF5B84F0;
            case "zcash": return 0xFFF4B728;
            case "dash": return 0xFF1E9BF0;
            default: return 0xFFC3CBD6;
        }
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
