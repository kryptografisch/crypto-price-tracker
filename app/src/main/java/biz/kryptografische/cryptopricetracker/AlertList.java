package biz.kryptografische.cryptopricetracker;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The user's alerts in the order they were created. */
final class AlertList {
    static final AlertList EMPTY = new AlertList(Collections.emptyList());

    final List<Alert> alerts;

    AlertList(List<Alert> alerts) {
        this.alerts = Collections.unmodifiableList(new ArrayList<>(alerts));
    }

    static AlertList fromJson(String json) {
        if (json == null) return EMPTY;
        try {
            JSONArray array = new JSONArray(json);
            List<Alert> alerts = new ArrayList<>();
            for (int index = 0; index < array.length(); index++) {
                alerts.add(Alert.fromJson(array.getJSONObject(index)));
            }
            return new AlertList(alerts);
        } catch (JSONException error) {
            return EMPTY;
        }
    }

    String toJson() {
        JSONArray array = new JSONArray();
        try {
            for (Alert alert : alerts) array.put(alert.toJson());
        } catch (JSONException error) {
            throw new IllegalStateException(error);
        }
        return array.toString();
    }

    AlertList withAdded(Alert added) {
        for (Alert alert : alerts) {
            if (alert.key().equals(added.key())) return this;
        }
        List<Alert> changed = new ArrayList<>(alerts);
        changed.add(added);
        return new AlertList(changed);
    }

    AlertList withRemoved(String key) {
        List<Alert> changed = new ArrayList<>(alerts);
        changed.removeIf(alert -> alert.key().equals(key));
        return new AlertList(changed);
    }

    /** Drops alerts for coins that are no longer followed. */
    AlertList withOnly(CoinList coins) {
        List<Alert> changed = new ArrayList<>(alerts);
        changed.removeIf(alert -> !coins.contains(alert.coinId));
        return new AlertList(changed);
    }

    /** Alerts to notify about. */
    List<Alert> crossed(PriceSnapshot snapshot) {
        List<Alert> result = new ArrayList<>(alerts);
        result.removeIf(alert -> !alert.isCrossed(snapshot));
        return result;
    }

    AlertList checked(PriceSnapshot snapshot) {
        List<Alert> result = new ArrayList<>();
        for (Alert alert : alerts) result.add(alert.checked(snapshot));
        return new AlertList(result);
    }
}
