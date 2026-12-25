package biz.kryptografische.cryptopricetracker;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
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

    /**
     * The logo as downloaded or on a white circle, as chosen in the settings. Null if the
     * coin has its own sign or the logo has not been downloaded yet.
     */
    static Bitmap load(Context context, Coin coin) {
        if (coin.hasSign()) return null;
        Bitmap logo = BitmapFactory.decodeFile(file(context, coin).getPath());
        if (logo == null || !new PriceStore(context).isLogoOnCircle(coin.id)) return logo;
        return onCircle(logo);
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
                save(file(context, coin),
                        Bitmap.createScaledBitmap(logo, SIZE_PX, SIZE_PX, true));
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

    private static Bitmap onCircle(Bitmap logo) {
        int size = logo.getWidth();
        Bitmap result = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(result);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        paint.setColor(Color.WHITE);
        // Slightly smaller, so that it does not show around round logos.
        canvas.drawCircle(size / 2f, size / 2f, size / 2f - 2, paint);
        if (Color.alpha(logo.getPixel(0, 0)) == 255) {
            // A square image. This cuts off its corners.
            paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
        }
        canvas.drawBitmap(logo, null, new RectF(0, 0, size, size), paint);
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
                    URLEncoder.encode(coin.id, "UTF-8") + "-plain.png");
        } catch (IOException error) {
            throw new IllegalStateException(error);
        }
    }
}
