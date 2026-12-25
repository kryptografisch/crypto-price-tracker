package biz.kryptografische.cryptopricetracker;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class CoinbaseResponseParserTest {
    @Test
    public void parsesFallbackStatsAndComputesChange() throws Exception {
        String json = "{\"open\":\"70000\",\"high\":\"78000\",\"low\":\"69000\",\"last\":\"73500\"}";

        Quote result = CoinbaseResponseParser.parseStats(json, 1234L);

        assertEquals(73500.0, result.usd, 0.001);
        assertEquals(5.0, result.changePercent, 0.001);
        assertEquals(78000.0, result.highUsd, 0.001);
        assertEquals(69000.0, result.lowUsd, 0.001);
        assertEquals(1234L, result.updatedAt);
    }
}
