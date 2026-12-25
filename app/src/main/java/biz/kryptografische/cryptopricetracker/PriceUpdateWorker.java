package biz.kryptografische.cryptopricetracker;

import android.app.KeyguardManager;
import android.content.Context;
import android.os.PowerManager;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

public final class PriceUpdateWorker extends Worker {
    /** Set for the recurring job, as opposed to one requested by an event. */
    static final String KEY_PERIODIC = "periodic";
    static final String KEY_FORCE = "force";

    public PriceUpdateWorker(@NonNull Context appContext,
                             @NonNull WorkerParameters workerParams) {
        super(appContext, workerParams);
    }

    @NonNull
    @Override
    public Result doWork() {
        boolean periodic = getInputData().getBoolean(KEY_PERIODIC, false);
        try {
            if (periodic && !isPhoneInUse()
                    && !AlertNotifier.isActive(getApplicationContext())) {
                // Nobody can see the prices or waits for an alert, so save the data.
                return Result.success();
            }
            boolean force = getInputData().getBoolean(KEY_FORCE, false);
            if (PriceUpdater.update(getApplicationContext(), force)) {
                return Result.success();
            }
        } catch (Throwable error) {
            PriceUpdater.recordUnexpectedError(getApplicationContext(), error);
        }
        return periodic ? Result.retry() : Result.failure();
    }

    private boolean isPhoneInUse() {
        PowerManager power = getApplicationContext().getSystemService(PowerManager.class);
        KeyguardManager keyguard =
                getApplicationContext().getSystemService(KeyguardManager.class);
        return power.isInteractive() && !keyguard.isKeyguardLocked();
    }
}
