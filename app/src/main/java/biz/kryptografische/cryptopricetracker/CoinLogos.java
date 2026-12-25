package biz.kryptografische.cryptopricetracker;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.Log;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;

/** Logos of coins without a currency sign. Each one is downloaded once. */
final class CoinLogos {
    private static final int SIZE_PX = 144;

    private CoinLogos() {}

    /** Null if the coin has its own sign or the logo has not been downloaded yet. */
    static Bitmap load(Context context, Coin coin) {
        if (coin.hasSign()) return null;
        return BitmapFactory.decodeFile(file(context, coin).getPath());
    }

    /**
     * Downloads logos that are not stored yet. Failed ones are tried again after the
     * next price update.
     *
     * @param urls addresses by coin ID
     * @return whether there are new logos
     */
    static boolean downloadMissing(Context context, List<Coin> coins, Map<String, String> urls) {
        boolean changed = false;
        for (Coin coin : coins) {
            String url = urls.get(coin.id);
            if (url == null || coin.hasSign() || file(context, coin).isFile()) continue;
            try {
                byte[] image = HttpClient.getBytes(url, 4_000, 7_000);
                Bitmap logo = BitmapFactory.decodeByteArray(image, 0, image.length);
                if (logo == null) throw new IOException("Not an image");
                save(file(context, coin), adapted(logo));
                changed = true;
            } catch (Exception error) {
                Log.w("CoinLogos", "No logo for " + coin.id, error);
            }
        }
        return changed;
    }

    /** For a removed coin. Adding it again downloads the current logo. */
    static void delete(Context context, Coin coin) {
        file(context, coin).delete();
    }

    /** Scaled, and visible on the dark background without a square around it. */
    private static Bitmap adapted(Bitmap logo) {
        int width = logo.getWidth();
        int height = logo.getHeight();
        int[] pixels = new int[width * height];
        logo.getPixels(pixels, 0, width, 0, 0, width, height);
        LogoPixels.adapt(pixels, width, height);
        Bitmap adapted = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888);

        Bitmap result = Bitmap.createBitmap(SIZE_PX, SIZE_PX, Bitmap.Config.ARGB_8888);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        new Canvas(result).drawBitmap(adapted, null, new RectF(0, 0, SIZE_PX, SIZE_PX), paint);
        return result;
    }

    private static void save(File file, Bitmap logo) throws IOException {
        File directory = file.getParentFile();
        Files.createDirectories(directory.toPath());
        // Written elsewhere first, so that nobody reads a half-written file.
        File temporary = File.createTempFile("logo", null, directory);
        try (OutputStream stream = Files.newOutputStream(temporary.toPath())) {
            logo.compress(Bitmap.CompressFormat.PNG, 100, stream);
        }
        Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    private static File file(Context context, Coin coin) {
        try {
            // Encoded, because the ID comes from a server.
            return new File(new File(context.getCacheDir(), "logos"),
                    URLEncoder.encode(coin.id, "UTF-8") + "-adapted.png");
        } catch (IOException error) {
            throw new IllegalStateException(error);
        }
    }
}
