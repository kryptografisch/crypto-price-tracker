package biz.kryptografische.cryptopricetracker;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.net.URLEncoder;
import java.util.List;
import java.util.function.Consumer;

/** Coins, currencies and the interval of background updates. */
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
        coinRows = card();
        content.addView(coinRows);
        content.addView(heading(R.string.settings_add_coin));
        content.addView(buildSearch());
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
        TextView hint = Ui.text(this, getString(R.string.settings_interval_hint), 11,
                Ui.TEXT_MUTED, Typeface.NORMAL);
        hint.setLineSpacing(Ui.dp(this, 3), 1f);
        content.addView(hint, topMargin(8));

        ScrollView page = new ScrollView(this);
        Ui.stylePage(page);
        page.setClipToPadding(false);
        page.addView(content);
        setContentView(page);
        renderCoins();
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
            addAction(row, "↑", R.string.move_up, coin, index > 0,
                    () -> saveCoins(store.coins().withMoved(coin.id, -1)));
            addAction(row, "↓", R.string.move_down, coin, index < list.coins.size() - 1,
                    () -> saveCoins(store.coins().withMoved(coin.id, 1)));

            Switch rotation = new Switch(this);
            rotation.setContentDescription(getString(R.string.show_coin, coin.name));
            rotation.setThumbTintList(ColorStateList.valueOf(
                    coin.inRotation ? Ui.ACCENT : Ui.TEXT_MUTED));
            rotation.setChecked(coin.inRotation);
            // At least one coin must stay visible.
            rotation.setEnabled(!coin.inRotation || list.rotation().size() > 1);
            rotation.setAlpha(rotation.isEnabled() ? 1f : 0.35f);
            rotation.setOnCheckedChangeListener((view, checked) ->
                    saveCoins(store.coins().withRotation(coin.id, checked)));
            row.addView(rotation);

            addAction(row, "✕", R.string.remove_coin, coin, list.coins.size() > 1,
                    () -> saveCoins(store.coins().withRemoved(coin.id)));
            coinRows.addView(row);
        }
    }

    private View coinLabel(Coin coin) {
        LinearLayout label = new LinearLayout(this);
        label.setOrientation(LinearLayout.VERTICAL);
        TextView symbol = Ui.text(this, coin.symbol, 14, Ui.TEXT_PRIMARY, Typeface.BOLD);
        TextView name = Ui.text(this, coin.name, 11, Ui.TEXT_MUTED, Typeface.NORMAL);
        for (TextView view : new TextView[]{symbol, name}) {
            view.setSingleLine(true);
            view.setEllipsize(TextUtils.TruncateAt.END);
        }
        label.addView(symbol);
        label.addView(name, topMargin(3));
        return label;
    }

    private void addAction(LinearLayout row, String symbol, int description, Coin coin,
                           boolean enabled, Runnable action) {
        TextView button = Ui.text(this, symbol, 16, Ui.TEXT_PRIMARY, Typeface.BOLD);
        button.setGravity(Gravity.CENTER);
        button.setContentDescription(getString(description, coin.name));
        button.setAlpha(enabled ? 1f : 0.25f);
        if (enabled) button.setOnClickListener(view -> action.run());
        row.addView(button, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 52)));
    }

    private void saveCoins(CoinList coins) {
        store.saveCoins(coins);
        renderWidgets();
        // Not directly, because the view that was tapped is replaced.
        handler.post(this::renderCoins);
    }

    private View buildSearch() {
        LinearLayout card = card();
        LinearLayout row = Ui.row(this);
        searchField = new EditText(this);
        searchField.setHint(R.string.search_hint);
        searchField.setHintTextColor(Ui.TEXT_MUTED);
        searchField.setTextColor(Ui.TEXT_PRIMARY);
        searchField.setTextSize(14);
        searchField.setBackground(null);
        searchField.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        searchField.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchField.setOnEditorActionListener((view, actionId, event) -> {
            search();
            return true;
        });
        row.addView(searchField, new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1f));
        TextView button = Ui.text(this, getString(R.string.search), 12,
                Ui.ACCENT, Typeface.BOLD);
        button.setGravity(Gravity.CENTER);
        button.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
        button.setOnClickListener(view -> search());
        row.addView(button, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 48)));
        card.addView(row);
        searchResults = new LinearLayout(this);
        searchResults.setOrientation(LinearLayout.VERTICAL);
        card.addView(searchResults);
        return card;
    }

    /** Searches on request only, because CoinGecko allows few requests per minute. */
    private void search() {
        String query = searchField.getText().toString().trim();
        if (query.isEmpty()) return;
        getSystemService(InputMethodManager.class)
                .hideSoftInputFromWindow(searchField.getWindowToken(), 0);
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
            addAction(row, isNew ? "+" : "✓", R.string.add_coin, coin, isNew, () -> {
                saveCoins(store.coins().withAdded(coin));
                searchField.setText("");
                searchResults.removeAllViews();
            });
            searchResults.addView(row);
        }
    }

    private <T> View choices(String[] labels, T[] values, T selected, Consumer<T> onSelected) {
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
