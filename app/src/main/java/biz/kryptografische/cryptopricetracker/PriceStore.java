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

    private final SharedPreferences prefs;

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

    CurrencyPreference currencyPreference() {
        return CurrencyPreference.fromStored(prefs.getString(CURRENCY_PREFERENCE, null));
    }

    void saveCurrencyPreference(CurrencyPreference preference) {
        prefs.edit().putString(CURRENCY_PREFERENCE, preference.name()).apply();
    }
}
