package biz.kryptografische.cryptopricetracker;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;

public class LogoPixelsTest {
    private static final int SIZE = 20;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int BLACK = 0xFF000000;
    private static final int BLUE = 0xFF2060D0;

    @Test
    public void blackOnWhiteBecomesWhiteOnTransparent() {
        int[] pixels = square(0xFFFCFDFB, BLACK);
        pixels[at(10, 10)] = WHITE;
        pixels[at(5, 10)] = 0xFF808080;

        LogoPixels.adapt(pixels, SIZE, SIZE);

        assertEquals(0, pixels[at(0, 0)]);
        assertEquals(WHITE, pixels[at(7, 7)]);
        assertEquals("enclosed white", 0, pixels[at(10, 10)]);
        assertEquals("smooth edge", 0x7FFFFFFF, pixels[at(5, 10)]);
    }

    @Test
    public void darkGreyOnTransparentIsInverted() {
        int[] pixels = square(0, 0xFF23292F);

        LogoPixels.adapt(pixels, SIZE, SIZE);

        assertEquals(0, pixels[at(0, 0)] >>> 24);
        assertEquals(0xFFDCD6D0, pixels[at(10, 10)]);
    }

    @Test
    public void colouredLogoLosesOnlyItsBackground() {
        int[] pixels = square(WHITE, BLUE);
        pixels[at(10, 10)] = WHITE;
        // Half blue, half white.
        pixels[at(5, 10)] = 0xFF90B0E8;

        LogoPixels.adapt(pixels, SIZE, SIZE);

        assertEquals(0, pixels[at(0, 0)]);
        assertEquals(BLUE, pixels[at(7, 7)]);
        assertEquals("white inside the logo", WHITE, pixels[at(10, 10)]);
        assertEquals("edge keeps the colour", 0x2060D0, pixels[at(5, 10)] & 0xFFFFFF);
        assertEquals("edge is half transparent", 127, pixels[at(5, 10)] >>> 24, 2);
    }

    @Test
    public void whiteSquareWithTransparentEdgeIsRemoved() {
        for (int logo : new int[]{BLACK, BLUE}) {
            int[] pixels = square(WHITE, logo);
            for (int i = 0; i < SIZE; i++) {
                pixels[at(i, 0)] = 0;
                pixels[at(0, i)] = 0x80FFFFFF;
            }
            assertTrue(LogoPixels.isSquare(pixels, SIZE, SIZE));

            LogoPixels.adapt(pixels, SIZE, SIZE);

            assertEquals(0, pixels[at(0, 10)]);
            assertEquals(0, pixels[at(2, 2)]);
            assertEquals(logo == BLACK ? WHITE : BLUE, pixels[at(10, 10)]);
        }
    }

    @Test
    public void logoOnTransparentIsNotSquare() {
        assertFalse(LogoPixels.isSquare(square(0, BLUE), SIZE, SIZE));
    }

    @Test
    public void colouredLogosOnOtherBackgroundsStay() {
        assertUnchanged(square(0, BLUE));
        // Black on green, like NEAR.
        assertUnchanged(square(0xFF00EC97, BLACK));
        assertUnchanged(square(0, WHITE));
    }

    private static void assertUnchanged(int[] pixels) {
        int[] expected = pixels.clone();
        LogoPixels.adapt(pixels, SIZE, SIZE);
        assertArrayEquals(expected, pixels);
    }

    /** A filled square from 5 to 14 in the middle of the background. */
    private static int[] square(int background, int logo) {
        int[] pixels = new int[SIZE * SIZE];
        Arrays.fill(pixels, background);
        for (int y = 5; y < 15; y++) {
            for (int x = 5; x < 15; x++) pixels[at(x, y)] = logo;
        }
        return pixels;
    }

    private static int at(int x, int y) {
        return y * SIZE + x;
    }
}
