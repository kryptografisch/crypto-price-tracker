package biz.kryptografische.cryptopricetracker;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class LogoBackgroundTest {
    @Test
    public void tappingGoesThroughAllBackgrounds() {
        assertEquals(LogoBackground.CIRCLE, LogoBackground.NONE.next());
        assertEquals(LogoBackground.SQUARE, LogoBackground.CIRCLE.next());
        assertEquals(LogoBackground.NONE, LogoBackground.SQUARE.next());
    }

    @Test
    public void unknownValuesMeanNoBackground() {
        assertEquals(LogoBackground.NONE, LogoBackground.fromStored(null));
        assertEquals(LogoBackground.NONE, LogoBackground.fromStored("other"));
        assertEquals(LogoBackground.SQUARE, LogoBackground.fromStored("SQUARE"));
    }
}
