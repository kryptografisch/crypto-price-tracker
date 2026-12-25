package biz.kryptografische.cryptopricetracker;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;

import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.OutOfQuotaPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import java.util.concurrent.TimeUnit;

final class WidgetScheduler {
    private static final String PERIODIC_WORK_NAME = "periodic-refresh";
    private static final String IMMEDIATE_WORK_NAME = "immediate-refresh";

    private WidgetScheduler() {}

    /** Applies the current settings. Without a widget nobody needs background updates. */
    static void updatePeriodic(Context context) {
        int[] widgets = AppWidgetManager.getInstance(context).getAppWidgetIds(
                new ComponentName(context, BitcoinWidgetProvider.class));
        if (widgets.length > 0) {
            schedulePeriodic(context);
        } else {
            cancelPeriodic(context);
        }
    }

    static void schedulePeriodic(Context context) {
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();
        PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(
                PriceUpdateWorker.class,
                new PriceStore(context).intervalMinutes(),
                TimeUnit.MINUTES)
                .setConstraints(constraints)
                .setInputData(new Data.Builder()
                        .putBoolean(PriceUpdateWorker.KEY_PERIODIC, true)
                        .build())
                .build();

        WorkManager.getInstance(context.getApplicationContext()).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request);
    }

    /** @param force fetch even if the stored prices are recent */
    static void scheduleNow(Context context, boolean force) {
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(
                PriceUpdateWorker.class)
                .setConstraints(constraints)
                .setInputData(new Data.Builder()
                        .putBoolean(PriceUpdateWorker.KEY_FORCE, force)
                        .build())
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build();

        WorkManager.getInstance(context.getApplicationContext()).enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request);
    }

    static void cancelPeriodic(Context context) {
        WorkManager workManager = WorkManager.getInstance(context.getApplicationContext());
        workManager.cancelUniqueWork(PERIODIC_WORK_NAME);
        workManager.cancelUniqueWork(IMMEDIATE_WORK_NAME);
    }
}
