package biz.kryptografische.cryptopricetracker;

import android.appwidget.AppWidgetManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

/** Applies the current schedule and redraws widgets after an app update. */
public final class PackageReplacedReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(
                new ComponentName(context, BitcoinWidgetProvider.class));
        WidgetScheduler.updatePeriodic(context);
        if (ids != null && ids.length > 0) WidgetScheduler.scheduleNow(context, false);
    }
}
