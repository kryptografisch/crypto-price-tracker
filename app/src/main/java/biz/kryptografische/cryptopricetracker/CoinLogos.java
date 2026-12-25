package biz.kryptografische.cryptopricetracker;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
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

/** Images of coins. Logos of coins without a currency sign are downloaded once. */
final class CoinLogos {
    private static final int SIZE_PX = 144;

    private CoinLogos() {}

    /**
     * The logo or currency sign on the background chosen in the settings. Null if the
     * coin is shown as text: a sign without background, or a logo that has not been
     * downloaded yet.
     */
    static Bitmap load(Context context, Coin coin) {
        LogoBackground background = new PriceStore(context).logoBackground(coin.id);
        if (coin.hasSign()) {
            return background == LogoBackground.NONE ? null : signOn(background, context, coin);
        }
        Bitmap logo = BitmapFactory.decodeFile(file(context, coin).getPath());
        if (logo == null) return null;
        return background == LogoBackground.NONE
                ? withoutBackground(logo) : logoOn(background, logo);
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

    private static Bitmap withoutBackground(Bitmap logo) {
        int[] pixels = pixels(logo);
        LogoPixels.adapt(pixels, logo.getWidth(), logo.getHeight());
        return Bitmap.createBitmap(pixels, logo.getWidth(), logo.getHeight(),
                Bitmap.Config.ARGB_8888);
    }

    private static Bitmap logoOn(LogoBackground background, Bitmap logo) {
        Bitmap result = Bitmap.createBitmap(SIZE_PX, SIZE_PX, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(result);
        Paint paint = drawBackground(canvas, background);
        if (LogoPixels.isSquare(pixels(logo), logo.getWidth(), logo.getHeight())) {
            // Cuts off the corners.
            paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
        }
        canvas.drawBitmap(logo, null, new RectF(0, 0, SIZE_PX, SIZE_PX), paint);
        return result;
    }

    private static Bitmap signOn(LogoBackground background, Context context, Coin coin) {
        Bitmap result = Bitmap.createBitmap(SIZE_PX, SIZE_PX, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(result);
        Paint paint = drawBackground(canvas, background);
        paint.setColor(coin.color());
        paint.setTypeface(context.getResources().getFont(R.font.space_grotesk_bold));
        paint.setTextSize(SIZE_PX * 0.7f);
        paint.setTextAlign(Paint.Align.CENTER);
        String sign = coin.sign();
        Rect bounds = new Rect();
        paint.getTextBounds(sign, 0, sign.length(), bounds);
        canvas.drawText(sign, SIZE_PX / 2f, SIZE_PX / 2f - bounds.exactCenterY(), paint);
        return result;
    }

    private static Paint drawBackground(Canvas canvas, LogoBackground background) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        paint.setColor(Color.WHITE);
        // Slightly smaller, so that a circle does not show around round logos.
        RectF area = new RectF(2, 2, SIZE_PX - 2, SIZE_PX - 2);
        float radius = background == LogoBackground.CIRCLE ? SIZE_PX / 2f : SIZE_PX * 0.2f;
        canvas.drawRoundRect(area, radius, radius, paint);
        return paint;
    }

    private static int[] pixels(Bitmap logo) {
        int width = logo.getWidth();
        int[] pixels = new int[width * logo.getHeight()];
        logo.getPixels(pixels, 0, width, 0, 0, width, logo.getHeight());
        return pixels;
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
