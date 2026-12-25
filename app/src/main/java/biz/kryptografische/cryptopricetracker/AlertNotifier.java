package biz.kryptografische.cryptopricetracker;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.UnaryOperator;

/** Compares new prices with the alerts and shows local notifications. */
final class AlertNotifier {
    private static final String CHANNEL = "price_alerts";
    private static final int NOTIFICATION_ID = 1;

    private AlertNotifier() {}

    /** Whether there are alerts and the user would see their notifications. */
    static boolean isActive(Context context) {
        return !new PriceStore(context).alerts().alerts.isEmpty() && isAllowed(context);
    }

    /** False if the user has turned off notifications for the app or for alerts. */
    static boolean isAllowed(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        NotificationChannel channel = manager.getNotificationChannel(CHANNEL);
        return manager.areNotificationsEnabled() && (channel == null
                || channel.getImportance() != NotificationManager.IMPORTANCE_NONE);
    }

    /** Applies a change made by the user, also to background updates and widgets. */
    static void change(Context context, UnaryOperator<AlertList> change) {
        new PriceStore(context).changeAlerts(change);
        WidgetScheduler.updatePeriodic(context);
        WidgetRenderer.renderAll(context);
    }

    static void check(Context context, PriceSnapshot snapshot) {
        List<Alert> crossed = new ArrayList<>();
        new PriceStore(context).changeAlerts(alerts -> {
            crossed.addAll(alerts.crossed(snapshot));
            return alerts.checked(snapshot);
        });
        for (Alert alert : crossed) notify(context, alert, snapshot);
    }

    /** For example "LTC/BTC above 0.00094". */
    static String describe(Context context, Alert alert) {
        return context.getString(alert.above ? R.string.alert_above : R.string.alert_below,
                alert.pair(), formatLimit(alert));
    }

    /** For example "$49,340" or "0.00094". */
    static String formatLimit(Alert alert) {
        Locale locale = Locale.getDefault();
        String limit = Numbers.formatExact(alert.limit, locale);
        return alert.inBtc ? limit : ChartCurrency.USD.withSymbol(limit, locale);
    }

    /** For example "Now 0.0009412". */
    static String describeValue(Context context, Alert alert, PriceSnapshot snapshot) {
        double value = alert.value(snapshot);
        return context.getString(R.string.alert_value, alert.inBtc
                ? Numbers.format(value, Locale.getDefault())
                : ChartCurrency.USD.format(value));
    }

    private static void notify(Context context, Alert alert, PriceSnapshot snapshot) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        // Does nothing if the channel exists.
        manager.createNotificationChannel(new NotificationChannel(CHANNEL,
                context.getString(R.string.alert_channel), NotificationManager.IMPORTANCE_HIGH));

        Intent open = new Intent(context, MainActivity.class)
                .setAction(Intent.ACTION_VIEW)
                .putExtra(MainActivity.EXTRA_COIN_ID, alert.coinId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        // The hash keeps this intent apart from those of widgets and other alerts.
        PendingIntent tap = PendingIntent.getActivity(context, alert.key().hashCode(), open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        manager.notify(alert.key(), NOTIFICATION_ID, new Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_alert)
                .setContentTitle(describe(context, alert))
                .setContentText(describeValue(context, alert, snapshot))
                .setContentIntent(tap)
                .setAutoCancel(true)
                .build());
    }
}
