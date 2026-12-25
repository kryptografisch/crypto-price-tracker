package biz.kryptografische.cryptopricetracker;

/** Makes logos fit a dark background. Works on ARGB pixels, row by row. */
final class LogoPixels {
    /** Lowest channel value that counts as white. JPG files are not exactly white. */
    private static final int WHITE = 238;
    /** Largest difference between the channels of a grey pixel. */
    private static final int GREY = 40;
    /** Highest average brightness of a logo that is too dark. */
    private static final int DARK = 110;

    private LogoPixels() {}

    /** Removes a white background and turns black and dark grey logos white. */
    static void adapt(int[] pixels, int width, int height) {
        boolean whiteBackground = hasWhiteCorners(pixels, width, height);
        boolean dark = isDarkGrey(pixels, whiteBackground);
        if (dark && whiteBackground) {
            whiteOnTransparent(pixels);
        } else if (dark) {
            invertGrey(pixels);
        } else if (whiteBackground) {
            removeBackground(pixels, width, height);
        }
    }

    /** Whether the image fills its corners, unlike a round or freely shaped logo. */
    static boolean isSquare(int[] pixels, int width, int height) {
        for (int corner : corners(pixels, width, height)) {
            if (alpha(corner) < 128) return false;
        }
        return true;
    }

    private static boolean hasWhiteCorners(int[] pixels, int width, int height) {
        for (int corner : corners(pixels, width, height)) {
            if (lowest(corner) < WHITE) return false;
        }
        return isSquare(pixels, width, height);
    }

    /**
     * Pixels near the corners. Not the outermost ones, because the edge of a square can be
     * transparent. A circle that fills the image does not reach these pixels.
     */
    private static int[] corners(int[] pixels, int width, int height) {
        int left = width / 10;
        int right = width - 1 - left;
        int top = height / 10 * width;
        int bottom = (height - 1 - height / 10) * width;
        return new int[]{pixels[top + left], pixels[top + right],
                pixels[bottom + left], pixels[bottom + right]};
    }

    private static boolean isDarkGrey(int[] pixels, boolean ignoreWhite) {
        long count = 0;
        long grey = 0;
        long brightness = 0;
        for (int pixel : pixels) {
            if (alpha(pixel) < 128 || ignoreWhite && isWhite(pixel)) continue;
            count++;
            if (isGrey(pixel)) grey++;
            brightness += brightness(pixel);
        }
        return count > 0 && grey * 10 >= count * 9 && brightness < count * DARK;
    }

    /** The darker a pixel, the more opaque. This also clears enclosed white areas. */
    private static void whiteOnTransparent(int[] pixels) {
        int darkest = 255;
        for (int pixel : pixels) {
            if (alpha(pixel) >= 128) darkest = Math.min(darkest, brightness(pixel));
        }
        for (int i = 0; i < pixels.length; i++) {
            int pixel = pixels[i];
            if (isWhite(pixel)) {
                pixels[i] = 0;
            } else if (isGrey(pixel)) {
                int opacity = (255 - brightness(pixel)) * alpha(pixel) / (255 - darkest);
                pixels[i] = Math.min(255, opacity) << 24 | 0xFFFFFF;
            }
        }
    }

    private static void invertGrey(int[] pixels) {
        for (int i = 0; i < pixels.length; i++) {
            if (isGrey(pixels[i])) pixels[i] ^= 0xFFFFFF;
        }
    }

    /** Clears only white that is connected to the border, not white inside the logo. */
    private static void removeBackground(int[] pixels, int width, int height) {
        int[] original = pixels.clone();
        boolean[] background = new boolean[pixels.length];
        int[] queue = new int[pixels.length];
        int end = 0;
        for (int i = 0; i < pixels.length; i++) {
            int x = i % width;
            int y = i / width;
            boolean border = x == 0 || y == 0 || x == width - 1 || y == height - 1;
            if (border && isWhite(original[i])) {
                background[i] = true;
                queue[end++] = i;
            }
        }
        for (int start = 0; start < end; start++) {
            int x = queue[start] % width;
            int y = queue[start] / width;
            pixels[queue[start]] = 0;
            for (int ny = Math.max(0, y - 1); ny <= Math.min(height - 1, y + 1); ny++) {
                for (int nx = Math.max(0, x - 1); nx <= Math.min(width - 1, x + 1); nx++) {
                    int next = ny * width + nx;
                    if (background[next]) continue;
                    if (isWhite(original[next])) {
                        // Diagonal steps could slip through a thin outline.
                        if (nx != x && ny != y) continue;
                        background[next] = true;
                        queue[end++] = next;
                    } else {
                        pixels[next] = withoutWhite(original, width, height, nx, ny);
                    }
                }
            }
        }
    }

    /**
     * Pixels at the edge are a mix of the logo and the white background. They get the
     * colour of the logo next to them and become partly transparent instead.
     */
    private static int withoutWhite(int[] original, int width, int height, int x, int y) {
        int pixel = original[y * width + x];
        int strongest = pixel;
        for (int ny = Math.max(0, y - 2); ny <= Math.min(height - 1, y + 2); ny++) {
            for (int nx = Math.max(0, x - 2); nx <= Math.min(width - 1, x + 2); nx++) {
                int other = original[ny * width + nx];
                if (alpha(other) == 255 && lowest(other) < lowest(strongest)) strongest = other;
            }
        }
        // Not white, so the lowest channel is below 255.
        int opacity = (255 - lowest(pixel)) * alpha(pixel) / (255 - lowest(strongest));
        return opacity << 24 | strongest & 0xFFFFFF;
    }

    /** White or nearly invisible. */
    private static boolean isWhite(int pixel) {
        return alpha(pixel) < 16 || lowest(pixel) >= WHITE;
    }

    private static boolean isGrey(int pixel) {
        return highest(pixel) - lowest(pixel) <= GREY;
    }

    private static int brightness(int pixel) {
        return (red(pixel) * 299 + green(pixel) * 587 + blue(pixel) * 114) / 1000;
    }

    private static int lowest(int pixel) {
        return Math.min(red(pixel), Math.min(green(pixel), blue(pixel)));
    }

    private static int highest(int pixel) {
        return Math.max(red(pixel), Math.max(green(pixel), blue(pixel)));
    }

    private static int alpha(int pixel) {
        return pixel >>> 24;
    }

    private static int red(int pixel) {
        return pixel >> 16 & 0xFF;
    }

    private static int green(int pixel) {
        return pixel >> 8 & 0xFF;
    }

    private static int blue(int pixel) {
        return pixel & 0xFF;
    }
}
