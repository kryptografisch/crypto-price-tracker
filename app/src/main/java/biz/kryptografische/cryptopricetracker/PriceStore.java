package biz.kryptografische.cryptopricetracker;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.function.UnaryOperator;

/** Persists coins, alerts, prices and display settings. */
final class PriceStore {
    private static final String PREFS = "prices";
    private static final String COINS = "coins";
    private static final String ALERTS = "alerts";
    private static final Object ALERTS_LOCK = new Object();
    private static final String SNAPSHOT = "snapshot";
    private static final String LOGOS_CHANGED = "logos_changed";
    private static final String LOGO_ON_CIRCLE_PREFIX = "logo_on_circle_";
    private static final String CURRENCY_PREFERENCE = "currency_preference";

    /** Android runs periodic work at most every 15 minutes. */
    static final Integer[] INTERVALS_MINUTES = {15, 30, 60, 180};
    private static final String INTERVAL = "interval_minutes";
    private static final String APP_CURRENCY = "app_currency";
    private static final String APP_COIN = "app_coin";
    private static final String WIDGET_COIN_PREFIX = "widget_coin_";

    private final SharedPreferences prefs;
    private SharedPreferences.OnSharedPreferenceChangeListener listener;

    PriceStore(Context context) {
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    CoinList coins() {
        return CoinList.fromJson(prefs.getString(COINS, null));
    }

    void saveCoins(CoinList coins) {
        prefs.edit().putString(COINS, coins.toJson()).apply();
    }

    AlertList alerts() {
        return AlertList.fromJson(prefs.getString(ALERTS, null));
    }

    /** Locked, because the settings and a background update can change alerts at once. */
    void changeAlerts(UnaryOperator<AlertList> change) {
        synchronized (ALERTS_LOCK) {
            prefs.edit().putString(ALERTS, change.apply(alerts()).toJson()).apply();
        }
    }

    int intervalMinutes() {
        int stored = prefs.getInt(INTERVAL, INTERVALS_MINUTES[0]);
        for (int allowed : INTERVALS_MINUTES) {
            if (stored == allowed) return stored;
        }
        return INTERVALS_MINUTES[0];
    }

    void saveIntervalMinutes(int minutes) {
        prefs.edit().putInt(INTERVAL, minutes).apply();
    }

    /** The currency last shown large in the app. */
    ChartCurrency appCurrency() {
        return ChartCurrency.EUR.name().equals(prefs.getString(APP_CURRENCY, null))
                ? ChartCurrency.EUR : ChartCurrency.USD;
    }

    void saveAppCurrency(ChartCurrency currency) {
        prefs.edit().putString(APP_CURRENCY, currency.name()).apply();
    }

    PriceSnapshot snapshot() {
        return PriceSnapshot.fromJson(prefs.getString(SNAPSHOT, null));
    }

    void saveSnapshot(PriceSnapshot snapshot) {
        prefs.edit().putString(SNAPSHOT, snapshot.toJson()).apply();
    }

    /** Tells the app that new logos can be shown. */
    void saveLogosChanged(long now) {
        prefs.edit().putLong(LOGOS_CHANGED, now).apply();
    }

    /** Whether the logo is shown on a white circle instead of a transparent background. */
    boolean isLogoOnCircle(String coinId) {
        return prefs.getBoolean(LOGO_ON_CIRCLE_PREFIX + coinId, false);
    }

    void saveLogoOnCircle(String coinId, boolean onCircle) {
        SharedPreferences.Editor editor = prefs.edit();
        if (onCircle) {
            editor.putBoolean(LOGO_ON_CIRCLE_PREFIX + coinId, true);
        } else {
            editor.remove(LOGO_ON_CIRCLE_PREFIX + coinId);
        }
        editor.apply();
    }

    /** The coin last shown in the app. */
    String appCoinId() {
        return prefs.getString(APP_COIN, null);
    }

    void saveAppCoinId(String coinId) {
        prefs.edit().putString(APP_COIN, coinId).apply();
    }

    /** The coin a widget shows, or null for a new widget. */
    String widgetCoinId(int widgetId) {
        return prefs.getString(WIDGET_COIN_PREFIX + widgetId, null);
    }

    void saveWidgetCoinId(int widgetId, String coinId) {
        prefs.edit().putString(WIDGET_COIN_PREFIX + widgetId, coinId).apply();
    }

    void forgetWidgets(int[] widgetIds) {
        SharedPreferences.Editor editor = prefs.edit();
        for (int id : widgetIds) editor.remove(WIDGET_COIN_PREFIX + id);
        editor.apply();
    }

    /**
     * Runs the action on the main thread whenever new prices or logos are stored, until
     * {@link #stopObserving()} is called.
     */
    void observeSnapshot(Runnable action) {
        stopObserving();
        // Android keeps only a weak reference, so the field is needed.
        listener = (changed, key) -> {
            if (SNAPSHOT.equals(key) || LOGOS_CHANGED.equals(key)) action.run();
        };
        prefs.registerOnSharedPreferenceChangeListener(listener);
    }

    void stopObserving() {
        if (listener != null) prefs.unregisterOnSharedPreferenceChangeListener(listener);
        listener = null;
    }

    CurrencyPreference currencyPreference() {
        return CurrencyPreference.fromStored(prefs.getString(CURRENCY_PREFERENCE, null));
    }

    void saveCurrencyPreference(CurrencyPreference preference) {
        prefs.edit().putString(CURRENCY_PREFERENCE, preference.name()).apply();
    }
}
