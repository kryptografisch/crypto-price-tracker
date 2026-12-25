package biz.kryptografische.cryptopricetracker;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

public final class BitcoinWidgetProvider extends AppWidgetProvider {
    static final String ACTION_REFRESH =
            "biz.kryptografische.cryptopricetracker.action.REFRESH";
    static final String ACTION_NEXT_COIN =
            "biz.kryptografische.cryptopricetracker.action.NEXT_COIN";

    @Override
    public void onEnabled(Context context) {
        WidgetScheduler.schedulePeriodic(context);
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] appWidgetIds) {
        render(context, manager, appWidgetIds, false);
        WidgetScheduler.schedulePeriodic(context);
        WidgetScheduler.scheduleNow(context, false);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        int widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID);
        boolean tapped = widgetId != AppWidgetManager.INVALID_APPWIDGET_ID;
        if (tapped && ACTION_REFRESH.equals(action)) {
            render(context, AppWidgetManager.getInstance(context), new int[]{widgetId}, true);
            WidgetScheduler.scheduleNow(context, true);
        } else if (tapped && ACTION_NEXT_COIN.equals(action)) {
            PriceStore store = new PriceStore(context);
            Coin next = store.coins().next(store.widgetCoinId(widgetId));
            store.saveWidgetCoinId(widgetId, next.id);
            render(context, AppWidgetManager.getInstance(context), new int[]{widgetId}, false);
            WidgetScheduler.scheduleNow(context, false);
        } else {
            super.onReceive(context, intent);
        }
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager,
                                          int appWidgetId, Bundle newOptions) {
        // Resized: the layout depends on the width.
        render(context, manager, new int[]{appWidgetId}, false);
    }

    @Override
    public void onDeleted(Context context, int[] appWidgetIds) {
        new PriceStore(context).forgetWidgets(appWidgetIds);
    }

    @Override
    public void onDisabled(Context context) {
        // Keeps running if there are alerts.
        WidgetScheduler.updatePeriodic(context);
    }

    private static void render(Context context, AppWidgetManager manager, int[] ids,
                               boolean refreshing) {
        try {
            WidgetRenderer.renderCached(context, manager, ids, refreshing);
        } catch (RuntimeException ignored) {
            // A launcher render failure must not prevent the next update.
        }
    }
}
