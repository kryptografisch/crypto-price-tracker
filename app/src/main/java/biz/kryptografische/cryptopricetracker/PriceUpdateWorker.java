package biz.kryptografische.cryptopricetracker;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

public final class PriceUpdateWorker extends Worker {
    static final String KEY_RETRY_ON_FAILURE = "retry_on_failure";
    static final String KEY_FORCE = "force";

    public PriceUpdateWorker(@NonNull Context appContext,
                             @NonNull WorkerParameters workerParams) {
        super(appContext, workerParams);
    }

    @NonNull
    @Override
    public Result doWork() {
        try {
            boolean force = getInputData().getBoolean(KEY_FORCE, false);
            if (PriceUpdater.update(getApplicationContext(), force)) {
                return Result.success();
            }
            return retryOrFail();
        } catch (Throwable error) {
            PriceUpdater.recordUnexpectedError(getApplicationContext(), error);
            return retryOrFail();
        }
    }

    private Result retryOrFail() {
        return getInputData().getBoolean(KEY_RETRY_ON_FAILURE, false)
                ? Result.retry()
                : Result.failure();
    }
}
