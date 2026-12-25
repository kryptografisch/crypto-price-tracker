package biz.kryptografische.cryptopricetracker;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.net.URLEncoder;
import java.util.List;

/** Coins, currencies, the interval of background updates and the way to the alerts. */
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
    private TextView alertCount;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new PriceStore(this);

        LinearLayout content = Ui.column(this);
        content.addView(Ui.header(this, R.string.settings));
        content.addView(heading(R.string.settings_coins));
        LinearLayout coinCard = Ui.card(this);
        coinRows = Ui.column(this);
        coinCard.addView(coinRows);
        addSearch(coinCard);
        content.addView(coinCard);
        content.addView(heading(R.string.settings_alerts));
        content.addView(buildAlertsLink());
        content.addView(heading(R.string.settings_currencies));
        content.addView(Ui.choices(this,
                new String[]{getString(R.string.currency_both), "USD", "EUR"},
                new CurrencyPreference[]{CurrencyPreference.BOTH, CurrencyPreference.USD,
                        CurrencyPreference.EUR},
                store.currencyPreference(), preference -> {
                    store.saveCurrencyPreference(preference);
                    WidgetRenderer.renderAll(this);
                }));
        content.addView(heading(R.string.settings_interval));
        content.addView(Ui.choices(this,
                getResources().getStringArray(R.array.interval_labels),
                PriceStore.INTERVALS_MINUTES, store.intervalMinutes(), minutes -> {
                    store.saveIntervalMinutes(minutes);
                    WidgetScheduler.updatePeriodic(this);
                }));
        content.addView(Ui.hint(this, R.string.settings_interval_hint),
                Ui.margins(this, 8, 0));
        Ui.setPage(this, content);
        renderCoins();
    }

    @Override
    protected void onStart() {
        super.onStart();
        // Shows the logo of a new coin as soon as it is there.
        store.observeSnapshot(this::renderCoins);
    }

    @Override
    protected void onStop() {
        store.stopObserving();
        super.onStop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderAlertCount();
    }

    private View heading(int textResource) {
        TextView heading = Ui.text(this, getString(textResource), 11,
                Ui.TEXT_MUTED, Typeface.BOLD);
        heading.setLetterSpacing(0.13f);
        heading.setLayoutParams(Ui.margins(this, 24, 8));
        return heading;
    }

    private void renderCoins() {
        CoinList list = store.coins();
        coinRows.removeAllViews();
        for (int index = 0; index < list.coins.size(); index++) {
            Coin coin = list.coins.get(index);
            LinearLayout row = Ui.row(this);
            addLogo(row, coin);
            Ui.addLabel(row, coin.symbol, coin.color(), coin.name);
            Ui.addAction(row, "↑", getString(R.string.move_up, coin.name), index > 0,
                    () -> saveCoins(store.coins().withMoved(coin.id, -1)));
            Ui.addAction(row, "↓", getString(R.string.move_down, coin.name),
                    index < list.coins.size() - 1,
                    () -> saveCoins(store.coins().withMoved(coin.id, 1)));
            Ui.addAction(row, "✕", getString(R.string.remove_coin, coin.name),
                    list.coins.size() > 1,
                    () -> {
                        saveCoins(store.coins().withRemoved(coin.id));
                        CoinLogos.delete(this, coin);
                        store.forgetLogoBackground(coin.id);
                    });
            coinRows.addView(row);
        }
    }

    /** Logo or currency sign, which changes its background when tapped. */
    private void addLogo(LinearLayout row, Coin coin) {
        View view;
        Bitmap logo = CoinLogos.load(this, coin);
        if (logo == null) {
            // The space stays empty until the logo is downloaded.
            TextView sign = Ui.text(this, coin.hasSign() ? coin.sign() : "", 22,
                    coin.color(), Typeface.BOLD);
            sign.setGravity(Gravity.CENTER);
            view = sign;
        } else {
            ImageView image = new ImageView(this);
            image.setImageBitmap(logo);
            view = image;
        }
        view.setPadding(0, Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        if (logo != null || coin.hasSign()) {
            view.setContentDescription(getString(R.string.change_logo, coin.name));
            view.setOnClickListener(tapped -> {
                store.saveLogoBackground(coin.id, store.logoBackground(coin.id).next());
                WidgetRenderer.renderAll(this);
                // Not directly, because the view that was tapped is replaced.
                handler.post(this::renderCoins);
            });
        }
        row.addView(view, new LinearLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 52)));
    }

    private void saveCoins(CoinList coins) {
        store.saveCoins(coins);
        AlertNotifier.change(this, alerts -> alerts.withOnly(coins));
        renderAlertCount();
        // Not directly, because the view that was tapped is replaced.
        handler.post(this::renderCoins);
    }

    private View buildAlertsLink() {
        LinearLayout card = Ui.card(this);
        LinearLayout row = Ui.row(this);
        alertCount = Ui.text(this, "", 14, Ui.TEXT_PRIMARY, Typeface.BOLD);
        alertCount.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(alertCount, new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f));
        TextView arrow = Ui.text(this, "→", 16, Ui.ACCENT, Typeface.BOLD);
        arrow.setPadding(0, 0, Ui.dp(this, 12), 0);
        row.addView(arrow);
        card.addView(row);
        card.setOnClickListener(view -> startActivity(new Intent(this, AlertsActivity.class)));
        return card;
    }

    private void renderAlertCount() {
        alertCount.setText(getString(R.string.alerts_count, store.alerts().alerts.size()));
    }

    /** Last row of the coin list, set apart by a line. Results appear below it. */
    private void addSearch(LinearLayout card) {
        Ui.addLine(card);
        LinearLayout row = Ui.row(this);
        searchField = Ui.inputField(this);
        searchField.setHint(R.string.search_hint);
        searchField.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        searchField.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchField.setOnEditorActionListener((view, actionId, event) -> {
            search();
            return true;
        });
        row.addView(searchField, new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1f));
        Ui.addTextButton(row, R.string.search, this::search);
        card.addView(row);
        searchResults = Ui.column(this);
        card.addView(searchResults);
    }

    /** Searches on request only, because CoinGecko allows few requests per minute. */
    private void search() {
        String query = searchField.getText().toString().trim();
        if (query.isEmpty()) return;
        Ui.hideKeyboard(searchField);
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
            Ui.addLabel(row, coin.symbol, coin.color(), coin.name);
            boolean isNew = !store.coins().contains(coin.id);
            Ui.addAction(row, isNew ? "+" : "✓", getString(R.string.add_coin, coin.name),
                    isNew, () -> {
                        saveCoins(store.coins().withAdded(coin));
                        searchField.setText("");
                        searchResults.removeAllViews();
                        fetchNewCoin();
                    });
            searchResults.addView(row);
        }
    }

    /** Gets the price and the logo right away. */
    private void fetchNewCoin() {
        Context context = getApplicationContext();
        new Thread(() -> PriceUpdater.update(context, true), "new-coin").start();
    }
}
