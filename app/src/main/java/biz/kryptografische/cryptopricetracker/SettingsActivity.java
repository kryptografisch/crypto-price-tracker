package biz.kryptografische.cryptopricetracker;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.text.TextUtils;
import android.text.method.DigitsKeyListener;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

/** Coins, alerts, currencies and the interval of background updates. */
public final class SettingsActivity extends Activity {
    private static final String COINGECKO_SEARCH =
            "https://api.coingecko.com/api/v3/search?query=";
    private static final int MAX_RESULTS = 10;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private PriceStore store;
    private LinearLayout coinRows;
    private LinearLayout searchResults;
    private EditText searchField;
    private int searchNumber;
    private TextView alertsBlocked;
    private LinearLayout alertRows;
    private HorizontalScrollView alertPairs;
    private EditText limitField;
    /** Coin and unit chosen for a new alert. Its other values are not used. */
    private Alert alertPair;
    private boolean alertAbove = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new PriceStore(this);
        getWindow().setStatusBarColor(Ui.BACKGROUND);
        getWindow().setNavigationBarColor(Ui.BACKGROUND);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.addView(buildHeader());
        content.addView(heading(R.string.settings_coins));
        LinearLayout coinCard = card();
        coinRows = new LinearLayout(this);
        coinRows.setOrientation(LinearLayout.VERTICAL);
        coinCard.addView(coinRows);
        addSearch(coinCard);
        content.addView(coinCard);
        content.addView(heading(R.string.settings_alerts));
        content.addView(buildAlerts());
        content.addView(heading(R.string.settings_currencies));
        content.addView(choices(
                new String[]{getString(R.string.currency_both), "USD", "EUR"},
                new CurrencyPreference[]{CurrencyPreference.BOTH, CurrencyPreference.USD,
                        CurrencyPreference.EUR},
                store.currencyPreference(), preference -> {
                    store.saveCurrencyPreference(preference);
                    renderWidgets();
                }));
        content.addView(heading(R.string.settings_interval));
        content.addView(choices(
                getResources().getStringArray(R.array.interval_labels),
                PriceStore.INTERVALS_MINUTES, store.intervalMinutes(), minutes -> {
                    store.saveIntervalMinutes(minutes);
                    WidgetScheduler.updatePeriodic(this);
                }));
        content.addView(hint(R.string.settings_interval_hint), topMargin(8));

        ScrollView page = new ScrollView(this);
        Ui.stylePage(page);
        page.setClipToPadding(false);
        page.addView(content);
        setContentView(page);
        renderCoins();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Also after the user has answered the permission request.
        renderAlerts();
        WidgetScheduler.updatePeriodic(this);
    }

    private View buildHeader() {
        LinearLayout row = Ui.row(this);
        TextView back = Ui.iconButton(this, "←", getString(R.string.back));
        back.setOnClickListener(view -> finish());
        int size = Ui.dp(this, 46);
        row.addView(back, new LinearLayout.LayoutParams(size, size));
        TextView title = Ui.text(this, getString(R.string.settings), 20,
                Ui.TEXT_PRIMARY, Typeface.BOLD);
        title.setPadding(Ui.dp(this, 12), 0, 0, 0);
        row.addView(title);
        return row;
    }

    private View heading(int textResource) {
        TextView heading = Ui.text(this, getString(textResource), 11,
                Ui.TEXT_MUTED, Typeface.BOLD);
        heading.setLetterSpacing(0.13f);
        heading.setLayoutParams(margins(24, 8));
        return heading;
    }

    private TextView hint(int textResource) {
        TextView hint = Ui.text(this, getString(textResource), 11,
                Ui.TEXT_MUTED, Typeface.NORMAL);
        hint.setLineSpacing(Ui.dp(this, 3), 1f);
        return hint;
    }

    private LinearLayout card() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(Ui.dp(this, 14), Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4));
        card.setBackground(ShapeFactory.roundedBorder(Ui.SURFACE, Ui.BORDER, 18, 1));
        return card;
    }

    private void renderCoins() {
        CoinList list = store.coins();
        coinRows.removeAllViews();
        for (int index = 0; index < list.coins.size(); index++) {
            Coin coin = list.coins.get(index);
            LinearLayout row = Ui.row(this);
            row.addView(coinLabel(coin), new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            addAction(row, "↑", R.string.move_up, coin.name, index > 0,
                    () -> saveCoins(store.coins().withMoved(coin.id, -1)));
            addAction(row, "↓", R.string.move_down, coin.name, index < list.coins.size() - 1,
                    () -> saveCoins(store.coins().withMoved(coin.id, 1)));
            addAction(row, "✕", R.string.remove_coin, coin.name, list.coins.size() > 1,
                    () -> saveCoins(store.coins().withRemoved(coin.id)));
            coinRows.addView(row);
        }
    }

    private View coinLabel(Coin coin) {
        return label(coin.symbol, coin.color(), coin.name);
    }

    private View label(String title, int titleColor, String detail) {
        LinearLayout label = new LinearLayout(this);
        label.setOrientation(LinearLayout.VERTICAL);
        TextView titleView = Ui.text(this, title, 14, titleColor, Typeface.BOLD);
        TextView detailView = Ui.text(this, detail, 11, Ui.TEXT_MUTED, Typeface.NORMAL);
        for (TextView view : new TextView[]{titleView, detailView}) {
            view.setSingleLine(true);
            view.setEllipsize(TextUtils.TruncateAt.END);
        }
        label.addView(titleView);
        label.addView(detailView, topMargin(3));
        return label;
    }

    private void addAction(LinearLayout row, String symbol, int description, String name,
                           boolean enabled, Runnable action) {
        TextView button = Ui.text(this, symbol, 16, Ui.TEXT_PRIMARY, Typeface.BOLD);
        button.setGravity(Gravity.CENTER);
        button.setContentDescription(getString(description, name));
        button.setAlpha(enabled ? 1f : 0.25f);
        if (enabled) button.setOnClickListener(view -> action.run());
        row.addView(button, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 52)));
    }

    private void saveCoins(CoinList coins) {
        store.saveCoins(coins);
        store.changeAlerts(alerts -> alerts.withOnly(coins));
        WidgetScheduler.updatePeriodic(this);
        renderWidgets();
        // Not directly, because the view that was tapped is replaced.
        handler.post(() -> {
            renderCoins();
            renderAlerts();
        });
    }

    private View buildAlerts() {
        LinearLayout section = new LinearLayout(this);
        section.setOrientation(LinearLayout.VERTICAL);

        alertsBlocked = hint(R.string.alerts_blocked);
        alertsBlocked.setTextColor(Ui.ACCENT);
        alertsBlocked.setPadding(0, 0, 0, Ui.dp(this, 10));
        alertsBlocked.setOnClickListener(view -> startActivity(
                new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())));
        section.addView(alertsBlocked);

        alertRows = card();
        section.addView(alertRows, margins(0, 8));

        alertPairs = new HorizontalScrollView(this);
        alertPairs.setHorizontalScrollBarEnabled(false);
        section.addView(alertPairs);
        section.addView(choices(
                new String[]{getString(R.string.alert_choice_above),
                        getString(R.string.alert_choice_below)},
                new Boolean[]{true, false}, alertAbove, above -> alertAbove = above),
                topMargin(8));

        LinearLayout input = card();
        LinearLayout row = Ui.row(this);
        limitField = inputField();
        limitField.setKeyListener(DigitsKeyListener.getInstance("0123456789.,"));
        limitField.setRawInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        limitField.setImeOptions(EditorInfo.IME_ACTION_DONE);
        limitField.setOnEditorActionListener((view, actionId, event) -> {
            addAlert();
            return true;
        });
        row.addView(limitField, new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1f));
        addTextButton(row, R.string.alert_add, this::addAlert);
        input.addView(row);
        section.addView(input, topMargin(8));
        section.addView(hint(R.string.alerts_hint), topMargin(8));
        return section;
    }

    private void renderAlerts() {
        AlertList list = store.alerts();
        PriceSnapshot snapshot = store.snapshot();
        alertsBlocked.setVisibility(!list.alerts.isEmpty() && !AlertNotifier.isAllowed(this)
                ? View.VISIBLE : View.GONE);
        alertRows.setVisibility(list.alerts.isEmpty() ? View.GONE : View.VISIBLE);
        alertRows.removeAllViews();
        for (Alert alert : list.alerts) {
            String description = AlertNotifier.describe(this, alert);
            String value = AlertNotifier.describeValue(this, alert, snapshot);
            LinearLayout row = Ui.row(this);
            row.addView(label(description, store.coins().resolve(alert.coinId).color(),
                    Boolean.TRUE.equals(alert.reached)
                            ? getString(R.string.alert_reached, value) : value),
                    new LinearLayout.LayoutParams(0,
                            LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            addAction(row, "✕", R.string.remove_coin, description, true,
                    () -> saveAlerts(alerts -> alerts.withRemoved(alert.key())));
            alertRows.addView(row);
        }
        renderAlertPairs();
    }

    /** Every coin in USD, and all except Bitcoin also in BTC. */
    private void renderAlertPairs() {
        List<Alert> pairs = new ArrayList<>();
        for (Coin coin : store.coins().coins) {
            pairs.add(new Alert(coin.id, coin.symbol, false, true, 0, null));
            if (!coin.isBitcoin()) {
                pairs.add(new Alert(coin.id, coin.symbol, true, true, 0, null));
            }
        }
        Alert selected = pairs.get(0);
        String[] labels = new String[pairs.size()];
        for (int index = 0; index < labels.length; index++) {
            Alert pair = pairs.get(index);
            labels[index] = pair.pair();
            if (alertPair != null && pair.key().equals(alertPair.key())) selected = pair;
        }
        selectAlertPair(selected);

        LinearLayout row = choices(labels, pairs.toArray(new Alert[0]), selected,
                this::selectAlertPair);
        for (int index = 0; index < row.getChildCount(); index++) {
            View button = row.getChildAt(index);
            button.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), 0);
            button.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 40)));
        }
        alertPairs.removeAllViews();
        alertPairs.addView(row);
    }

    private void selectAlertPair(Alert pair) {
        alertPair = pair;
        double value = pair.value(store.snapshot());
        limitField.setHint(getString(R.string.alert_limit_hint, Double.isNaN(value)
                ? "—" : Numbers.format(value, Locale.getDefault())));
    }

    private void addAlert() {
        double limit = Numbers.parse(limitField.getText().toString(), Locale.getDefault());
        // Also rejects NaN.
        if (!(limit > 0)) {
            limitField.setError(getString(R.string.alert_invalid));
            return;
        }
        // Checked right away, so that a limit already reached waits for the next crossing.
        Alert alert = new Alert(alertPair.coinId, alertPair.symbol, alertPair.inBtc,
                alertAbove, limit, null).checked(store.snapshot());
        limitField.setText("");
        hideKeyboard(limitField);
        saveAlerts(alerts -> alerts.withAdded(alert));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && !AlertNotifier.isAllowed(this)) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 0);
        }
    }

    private void saveAlerts(UnaryOperator<AlertList> change) {
        store.changeAlerts(change);
        WidgetScheduler.updatePeriodic(this);
        // Not directly, because the view that was tapped is replaced.
        handler.post(this::renderAlerts);
    }

    private EditText inputField() {
        EditText field = new EditText(this);
        field.setHintTextColor(Ui.TEXT_MUTED);
        field.setTextColor(Ui.TEXT_PRIMARY);
        field.setTextSize(14);
        field.setBackground(null);
        // Lines the text up with the rows above.
        field.setPadding(0, 0, 0, 0);
        return field;
    }

    private void addTextButton(LinearLayout row, int textResource, Runnable action) {
        TextView button = Ui.text(this, getString(textResource), 12, Ui.ACCENT, Typeface.BOLD);
        button.setGravity(Gravity.CENTER);
        button.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
        button.setOnClickListener(view -> action.run());
        row.addView(button, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 48)));
    }

    private void hideKeyboard(View field) {
        getSystemService(InputMethodManager.class)
                .hideSoftInputFromWindow(field.getWindowToken(), 0);
    }

    /** Last row of the coin list, set apart by a line. Results appear below it. */
    private void addSearch(LinearLayout card) {
        View line = new View(this);
        line.setBackgroundColor(Ui.BORDER);
        LinearLayout.LayoutParams lineParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 1));
        // The card has less padding on this side.
        lineParams.rightMargin = Ui.dp(this, 8);
        card.addView(line, lineParams);

        LinearLayout row = Ui.row(this);
        searchField = inputField();
        searchField.setHint(R.string.search_hint);
        searchField.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        searchField.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchField.setOnEditorActionListener((view, actionId, event) -> {
            search();
            return true;
        });
        row.addView(searchField, new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1f));
        addTextButton(row, R.string.search, this::search);
        card.addView(row);
        searchResults = new LinearLayout(this);
        searchResults.setOrientation(LinearLayout.VERTICAL);
        card.addView(searchResults);
    }

    /** Searches on request only, because CoinGecko allows few requests per minute. */
    private void search() {
        String query = searchField.getText().toString().trim();
        if (query.isEmpty()) return;
        hideKeyboard(searchField);
        showSearchMessage(R.string.search_running);
        int number = ++searchNumber;
        new Thread(() -> {
            List<Coin> found = null;
            try {
                found = CoinGeckoResponseParser.parseSearch(HttpClient.get(
                        COINGECKO_SEARCH + URLEncoder.encode(query, "UTF-8"), 4_000, 7_000),
                        MAX_RESULTS);
            } catch (Exception ignored) {
                // The message asks the user to try again.
            }
            List<Coin> result = found;
            handler.post(() -> {
                if (number == searchNumber && !isDestroyed()) showSearchResults(result);
            });
        }, "coin-search").start();
    }

    private void showSearchMessage(int textResource) {
        searchResults.removeAllViews();
        TextView message = Ui.text(this, getString(textResource), 12,
                Ui.TEXT_MUTED, Typeface.NORMAL);
        message.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 14));
        searchResults.addView(message);
    }

    /** @param found null if the search failed */
    private void showSearchResults(List<Coin> found) {
        if (found == null || found.isEmpty()) {
            showSearchMessage(found == null ? R.string.search_failed : R.string.search_empty);
            return;
        }
        searchResults.removeAllViews();
        for (Coin coin : found) {
            LinearLayout row = Ui.row(this);
            row.addView(coinLabel(coin), new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            boolean isNew = !store.coins().contains(coin.id);
            addAction(row, isNew ? "+" : "✓", R.string.add_coin, coin.name, isNew, () -> {
                saveCoins(store.coins().withAdded(coin));
                searchField.setText("");
                searchResults.removeAllViews();
            });
            searchResults.addView(row);
        }
    }

    private <T> LinearLayout choices(String[] labels, T[] values, T selected, Consumer<T> onSelected) {
        LinearLayout row = Ui.row(this);
        int padding = Ui.dp(this, 3);
        row.setPadding(padding, padding, padding, padding);
        row.setBackground(ShapeFactory.roundedBorder(Ui.SURFACE, Ui.BORDER, 14, 1));
        TextView[] buttons = new TextView[labels.length];
        for (int index = 0; index < labels.length; index++) {
            T value = values[index];
            TextView button = Ui.text(this, labels[index], 12, Ui.TEXT_MUTED, Typeface.BOLD);
            buttons[index] = button;
            button.setGravity(Gravity.CENTER);
            button.setSingleLine(true);
            Ui.styleChoice(button, value.equals(selected));
            button.setOnClickListener(view -> {
                for (TextView other : buttons) Ui.styleChoice(other, other == button);
                onSelected.accept(value);
            });
            row.addView(button, new LinearLayout.LayoutParams(0, Ui.dp(this, 40), 1f));
        }
        return row;
    }

    private void renderWidgets() {
        Context appContext = getApplicationContext();
        try {
            WidgetRenderer.renderAll(appContext);
        } catch (RuntimeException ignored) {
            // The setting is saved even if a launcher rejects an immediate redraw.
        }
    }

    private LinearLayout.LayoutParams topMargin(int top) {
        return margins(top, 0);
    }

    private LinearLayout.LayoutParams margins(int top, int bottom) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = Ui.dp(this, top);
        params.bottomMargin = Ui.dp(this, bottom);
        return params;
    }
}
