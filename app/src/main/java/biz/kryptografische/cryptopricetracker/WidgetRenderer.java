package biz.kryptografische.cryptopricetracker;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;

import java.util.Locale;

final class WidgetRenderer {
    private static final int POSITIVE = Color.rgb(69, 214, 128);
    private static final int NEGATIVE = Color.rgb(255, 94, 94);
    private static final int NEUTRAL = Color.rgb(183, 190, 200);
    private static final int DIMMED = Color.rgb(120, 129, 141);
    /** Same as in the layout. */
    private static final int SECONDARY = Color.rgb(166, 175, 186);
    /** About three cells. */
    private static final int LIMITS_ON_TOP_MIN_WIDTH_DP = 200;
    private static final int DETAILS_MIN_WIDTH_DP = 280;
    private static final long OUTDATED_AGE_MS = 60L * 60L * 1000L;

    private WidgetRenderer() {}

    static void renderAll(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        ComponentName component = new ComponentName(context, BitcoinWidgetProvider.class);
        try {
            renderCached(context, manager, manager.getAppWidgetIds(component), false);
        } catch (RuntimeException ignored) {
            // Data and settings are already saved, even if a launcher rejects one render.
        }
    }

    /** @param refreshing dims the price until the next render */
    static void renderCached(Context context, AppWidgetManager manager,
                             int[] ids, boolean refreshing) {
        PriceStore store = new PriceStore(context);
        PriceSnapshot snapshot = store.snapshot();
        CoinList coins = store.coins();
        AlertList alerts = store.alerts();
        CurrencyPreference preference = store.currencyPreference();

        for (int id : ids) {
            Coin coin = coins.resolve(store.widgetCoinId(id));
            RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.bitcoin_widget);
            setClickActions(context, views, id, coin);
            setCoin(context, views, coin);
            Quote quote = snapshot.quote(coin.id);
            setPrices(context, views, coin, quote, snapshot.eurPerUsd, preference);
            // The widget does not show the time, so an old price is dimmed as well.
            boolean outdated = quote != null
                    && System.currentTimeMillis() - quote.updatedAt > OUTDATED_AGE_MS;
            Alert priceAlert = outdated ? null : alerts.reached(coin.id, false, snapshot);
            views.setTextColor(R.id.price_main, refreshing || outdated ? DIMMED
                    : priceAlert == null ? Color.WHITE : alertColor(priceAlert));

            int width = manager.getAppWidgetOptions(id).getInt(
                    AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
            boolean showDetails = width == 0 || width >= DETAILS_MIN_WIDTH_DP;
            views.setViewVisibility(R.id.details, showDetails ? View.VISIBLE : View.GONE);
            Coin ratioCoin = coins.ratioCoin(coin);
            setRatio(views, coin, ratioCoin, snapshot, showDetails);
            Alert ratioAlert = ratioCoin == null || outdated ? null
                    : alerts.reached(ratioCoin.id, true, snapshot);
            views.setTextColor(R.id.ratio,
                    ratioAlert == null ? Color.WHITE : alertColor(ratioAlert));
            views.setTextColor(R.id.ratio_compact,
                    ratioAlert == null ? SECONDARY : alertColor(ratioAlert));
            boolean limitsOnTop = width == 0 || width >= LIMITS_ON_TOP_MIN_WIDTH_DP;
            setReachedLimits(views, priceAlert, ratioAlert, limitsOnTop, showDetails);
            manager.updateAppWidget(id, views);
        }
    }

    /**
     * Shows the limits that were reached, for example "▲ $49,340", above or below the
     * large price. Without the details the ratio is below the prices as well, which
     * leaves no height for another line, so the limits replace the second price.
     */
    private static void setReachedLimits(RemoteViews views, Alert priceAlert, Alert ratioAlert,
                                         boolean onTop, boolean showDetails) {
        SpannableStringBuilder limits = new SpannableStringBuilder();
        for (Alert alert : new Alert[]{priceAlert, ratioAlert}) {
            if (alert == null) continue;
            if (limits.length() > 0) limits.append("  ");
            limits.append((alert.above ? "▲ " : "▼ ") + AlertNotifier.formatLimit(alert),
                    new ForegroundColorSpan(alertColor(alert)),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        boolean reached = limits.length() > 0;
        views.setTextViewText(R.id.reached, limits);
        views.setTextViewText(R.id.reached_compact, limits);
        views.setViewVisibility(R.id.reached, reached && onTop ? View.VISIBLE : View.GONE);
        views.setViewVisibility(R.id.reached_compact,
                reached && !onTop ? View.VISIBLE : View.GONE);
        if (reached && !showDetails) {
            views.setViewVisibility(R.id.price_secondary, View.GONE);
        }
    }

    private static int alertColor(Alert reached) {
        return reached.above ? POSITIVE : NEGATIVE;
    }

    private static void setCoin(Context context, RemoteViews views, Coin coin) {
        Bitmap logo = CoinLogos.load(context, coin);
        if (logo != null) views.setImageViewBitmap(R.id.coin_logo, logo);
        views.setViewVisibility(R.id.coin_logo, logo == null ? View.GONE : View.VISIBLE);
        views.setViewVisibility(R.id.coin_sign, logo == null ? View.VISIBLE : View.GONE);
        String sign = coin.sign();
        views.setTextViewText(R.id.coin_sign, sign);
        views.setTextColor(R.id.coin_sign, coin.color());
        // Not scaled with the font size of the phone, because the row has a fixed height.
        views.setTextViewTextSize(R.id.coin_sign, TypedValue.COMPLEX_UNIT_DIP,
                sign.length() == 1 ? 25 : sign.length() <= 4 ? 14 : 10);
    }

    /**
     * Below the prices in a narrow widget, otherwise in the details beside them. The
     * coin is only named if it is not the one the widget shows.
     */
    private static void setRatio(RemoteViews views, Coin shown, Coin ratioCoin,
                                 PriceSnapshot snapshot, boolean showDetails) {
        String ratio = ratioCoin == null ? ""
                : (ratioCoin == shown ? "" : ratioCoin.symbol) + "/BTC "
                + Numbers.format(snapshot.btcRatio(ratioCoin.id), Locale.getDefault());
        views.setTextViewText(R.id.ratio, ratio);
        views.setTextViewText(R.id.ratio_compact, ratio);
        views.setViewVisibility(R.id.ratio, ratioCoin == null ? View.GONE : View.VISIBLE);
        views.setViewVisibility(R.id.ratio_compact,
                ratioCoin == null || showDetails ? View.GONE : View.VISIBLE);
    }

    /** USD is the main price unless the user wants to see EUR only. */
    private static void setPrices(Context context, RemoteViews views, Coin coin, Quote quote,
                                  double eurPerUsd, CurrencyPreference preference) {
        boolean eurOnly = preference == CurrencyPreference.EUR;
        ChartCurrency main = eurOnly ? ChartCurrency.EUR : ChartCurrency.USD;
        double rate = eurOnly ? eurPerUsd : 1.0;
        double usd = quote == null ? Double.NaN : quote.usd;
        double high = quote == null ? Double.NaN : quote.highUsd;
        double low = quote == null ? Double.NaN : quote.lowUsd;

        views.setTextViewText(R.id.price_main, main.format(usd * rate));
        views.setTextViewText(R.id.price_secondary, ChartCurrency.EUR.format(usd * eurPerUsd));
        views.setViewVisibility(R.id.price_secondary,
                preference == CurrencyPreference.BOTH ? View.VISIBLE : View.GONE);
        views.setTextViewText(R.id.range, context.getString(R.string.widget_range,
                formatCompact(high * rate), formatCompact(low * rate)));
        views.setImageViewBitmap(R.id.range_meter,
                createRangeMeter(context, rangePosition(usd, high, low), coin.color()));
        setChange(views, quote == null ? Double.NaN : quote.changePercent);
    }

    private static void setClickActions(Context context, RemoteViews views, int widgetId,
                                        Coin coin) {
        views.setOnClickPendingIntent(R.id.price_main,
                broadcast(context, BitcoinWidgetProvider.ACTION_REFRESH, widgetId));
        views.setOnClickPendingIntent(R.id.coin_panel,
                broadcast(context, BitcoinWidgetProvider.ACTION_NEXT_COIN, widgetId));

        Intent appIntent = new Intent(context, MainActivity.class)
                .setAction(Intent.ACTION_VIEW)
                .putExtra(MainActivity.EXTRA_COIN_ID, coin.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        views.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(
                context, widgetId, appIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }

    private static PendingIntent broadcast(Context context, String action, int widgetId) {
        Intent intent = new Intent(context, BitcoinWidgetProvider.class)
                .setAction(action)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
        return PendingIntent.getBroadcast(context, widgetId, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void setChange(RemoteViews views, double change) {
        String arrow = change > 0.005 ? "▲" : change < -0.005 ? "▼" : "•";
        int color = change > 0.005 ? POSITIVE : change < -0.005 ? NEGATIVE : NEUTRAL;
        views.setTextViewText(R.id.trend_marker, arrow);
        views.setTextColor(R.id.trend_marker, color);
        views.setTextViewText(R.id.change_24h, Double.isFinite(change)
                ? String.format(Locale.getDefault(), "%+.2f%%", change) : "");
        views.setTextColor(R.id.change_24h, color);
    }

    private static int rangePosition(double current, double high, double low) {
        // Also true if high or low is NaN.
        if (!(high > low)) {
            return 0;
        }
        double position = (current - low) / (high - low);
        return (int) Math.round(Math.max(0.0, Math.min(1.0, position)) * 100.0);
    }

    private static Bitmap createRangeMeter(Context context, int progress, int color) {
        float density = context.getResources().getDisplayMetrics().density;
        int width = Math.max(1, Math.round(102f * density));
        int height = Math.max(1, Math.round(5f * density));
        float centerY = height / 2f;
        float dotRadius = Math.max(1f, 2f * density);
        float startX = dotRadius;
        float endX = width - dotRadius;
        float markerX = startX + (endX - startX) * progress / 100f;

        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(Math.max(1f, density));
        paint.setColor(Color.rgb(48, 57, 70));
        canvas.drawLine(startX, centerY, endX, centerY, paint);

        paint.setColor(color);
        paint.setStrokeWidth(Math.max(1f, 1.4f * density));
        canvas.drawLine(startX, centerY, markerX, centerY, paint);
        canvas.drawCircle(markerX, centerY, dotRadius, paint);
        return bitmap;
    }

    private static String formatCompact(double value) {
        if (value >= 1000.0) {
            return String.format(Locale.getDefault(), "%.1fk", value / 1000.0);
        }
        return Numbers.format(value, Locale.getDefault());
    }
}
