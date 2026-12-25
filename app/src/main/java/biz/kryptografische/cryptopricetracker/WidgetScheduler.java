package biz.kryptografische.cryptopricetracker;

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
    private static final long REFRESH_INTERVAL_MINUTES = 15L;

    private WidgetScheduler() {}

    static void schedulePeriodic(Context context) {
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();
        PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(
                PriceUpdateWorker.class,
                REFRESH_INTERVAL_MINUTES,
                TimeUnit.MINUTES)
                .setConstraints(constraints)
                .setInputData(new Data.Builder()
                        .putBoolean(PriceUpdateWorker.KEY_RETRY_ON_FAILURE, true)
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
                        .putBoolean(PriceUpdateWorker.KEY_RETRY_ON_FAILURE, false)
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
