package biz.kryptografische.cryptopricetracker;

import org.junit.Test;

import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class CoinGeckoResponseParserTest {
    @Test
    public void parsesAllCoinsInOneResponse() throws Exception {
        String json = "[{\"id\":\"bitcoin\",\"current_price\":77123.0,"
                + "\"price_change_percentage_24h\":2.7,\"high_24h\":78000.0,\"low_24h\":74000.0},"
                + "{\"id\":\"litecoin\",\"current_price\":41.88,"
                + "\"price_change_percentage_24h\":-0.2,\"high_24h\":42.84,\"low_24h\":41.74}]";

        Map<String, Quote> result = CoinGeckoResponseParser.parseMarkets(json, 1234L);

        assertEquals(2, result.size());
        assertEquals(77123.0, result.get("bitcoin").usd, 0.001);
        Quote litecoin = result.get("litecoin");
        assertEquals(41.88, litecoin.usd, 0.001);
        assertEquals(-0.2, litecoin.changePercent, 0.001);
        assertEquals(42.84, litecoin.highUsd, 0.001);
        assertEquals(41.74, litecoin.lowUsd, 0.001);
        assertEquals(1234L, litecoin.updatedAt);
    }

    @Test
    public void toleratesMissingValuesOfObscureCoins() throws Exception {
        String json = "[{\"id\":\"a\",\"current_price\":null},"
                + "{\"id\":\"b\",\"current_price\":0.5,\"price_change_percentage_24h\":null}]";

        Map<String, Quote> result = CoinGeckoResponseParser.parseMarkets(json, 1L);

        assertEquals(1, result.size());
        assertTrue(Double.isNaN(result.get("b").changePercent));
        assertTrue(Double.isNaN(result.get("b").highUsd));
    }

    @Test
    public void findsLogosInThePriceResponse() throws Exception {
        String json = "[{\"id\":\"solana\",\"image\":\"https://example.com/solana.png?1\"},"
                + "{\"id\":\"a\",\"image\":\"missing_large.png\"},"
                + "{\"id\":\"b\",\"image\":null},{\"id\":\"c\"}]";

        Map<String, String> urls = CoinGeckoResponseParser.parseLogoUrls(json);

        assertEquals(1, urls.size());
        assertEquals("https://example.com/solana.png?1", urls.get("solana"));
    }

    @Test
    public void parsesSearchResultsUpToTheLimit() throws Exception {
        String json = "{\"coins\":["
                + "{\"id\":\"dogecoin\",\"name\":\"Dogecoin\",\"symbol\":\"doge\","
                + "\"market_cap_rank\":10},"
                + "{\"id\":\"other\",\"name\":\"Other\",\"symbol\":\"OTH\","
                + "\"market_cap_rank\":null}],\"exchanges\":[]}";

        assertEquals(2, CoinGeckoResponseParser.parseSearch(json, 10).size());
        assertEquals(1, CoinGeckoResponseParser.parseSearch(json, 1).size());
        Coin coin = CoinGeckoResponseParser.parseSearch(json, 1).get(0);
        assertEquals("dogecoin", coin.id);
        assertEquals("DOGE", coin.symbol);
        assertTrue(CoinGeckoResponseParser.parseSearch("{\"coins\":[]}", 10).isEmpty());
    }

    @Test(expected = IllegalStateException.class)
    public void rejectsResponseWithoutPrices() throws Exception {
        CoinGeckoResponseParser.parseMarkets("[]", 1L);
    }
}
