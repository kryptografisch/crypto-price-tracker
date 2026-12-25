package biz.kryptografische.cryptopricetracker;

import android.content.Context;
import android.content.SharedPreferences;

/** Persists coins, prices and display settings. */
final class PriceStore {
    private static final String PREFS = "prices";
    private static final String COINS = "coins";
    private static final String SNAPSHOT = "snapshot";
    private static final String LAST_ERROR = "last_error";
    private static final String CURRENCY_PREFERENCE = "currency_preference";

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

    PriceSnapshot snapshot() {
        return PriceSnapshot.fromJson(prefs.getString(SNAPSHOT, null));
    }

    void saveSnapshot(PriceSnapshot snapshot) {
        prefs.edit()
                .putString(SNAPSHOT, snapshot.toJson())
                .remove(LAST_ERROR)
                .apply();
    }

    /** Null if the last update succeeded. */
    String lastError() {
        return prefs.getString(LAST_ERROR, null);
    }

    void saveError(String errorName) {
        prefs.edit().putString(LAST_ERROR, errorName).apply();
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
     * Runs the action on the main thread whenever new prices are stored, until
     * {@link #stopObserving()} is called.
     */
    void observeSnapshot(Runnable action) {
        stopObserving();
        // Android keeps only a weak reference, so the field is needed.
        listener = (changed, key) -> {
            if (SNAPSHOT.equals(key)) action.run();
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
