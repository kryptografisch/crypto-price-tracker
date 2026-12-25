package biz.kryptografische.cryptopricetracker;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Price, ratio and chart of one coin, with a switch between the user's coins. */
public final class MainActivity extends Activity {
    static final String EXTRA_COIN_ID = "coin_id";

    private static final int BACKGROUND =Color.rgb(8, 11, 15);
    private static final int SURFACE = Color.rgb(17, 22, 29);
    private static final int SURFACE_RAISED = Color.rgb(23, 29, 38);
    private static final int BORDER = Color.rgb(40, 48, 59);
    private static final int TEXT_PRIMARY = Color.rgb(247, 248, 250);
    private static final int TEXT_MUTED = Color.rgb(135, 145, 158);
    private static final int FOOTER_TEXT = Color.rgb(172, 182, 195);
    private static final int BITCOIN = Color.rgb(247, 147, 26);
    private static final int GREEN = Color.rgb(64, 201, 137);
    private static final int RED = Color.rgb(244, 99, 109);

    private final Handler handler = new Handler(Looper.getMainLooper());
    private static final ChartRange[] PRESET_RANGES = {ChartRange.HOUR, ChartRange.DAY,
            ChartRange.FOUR_DAYS, ChartRange.FOURTEEN_DAYS,
            ChartRange.FOUR_WEEKS, ChartRange.ALL};
    private final EnumMap<ChartRange, TextView> presetButtons =
            new EnumMap<>(ChartRange.class);
    private final EnumMap<ChartCurrency, TextView> currencyButtons =
            new EnumMap<>(ChartCurrency.class);
    private final Map<String, TextView> coinButtons = new HashMap<>();
    /** Charts loaded since the screen was opened, by {@link #chartKey}. */
    private final Map<String, ChartSeries> charts = new HashMap<>();
    private final Set<String> loading = new HashSet<>();
    private final Runnable loadSelectedChart = this::loadSelectedChart;
    private static final long CHART_LOAD_DELAY_MS = 200L;
    private static final long CHART_RELOAD_AGE_MS = 120_000L;
    private static final int INITIAL_ZOOM_PROGRESS = 200;
    private int zoomProgress = INITIAL_ZOOM_PROGRESS;
    private ChartCurrency selectedCurrency = ChartCurrency.EUR;
    private CurrencyPreference currencyPreference = CurrencyPreference.BOTH;

    private PriceStore store;
    private ChartDataClient chartClient;
    private CoinList coinList;
    private Coin selectedCoin;
    private long chartsLoadedAt;
    private TextView coinSign;
    private TextView coinName;
    private TextView priceText;
    private TextView ratioText;
    private TextView alternatePriceText;
    private TextView changeText;
    private TextView chartRangeText;
    private TextView lowText;
    private TextView highText;
    private TextView footerText;
    private TextView currencyPreferenceText;
    private View currencySelector;
    private BitcoinChartView chartView;
    private ProgressBar progress;
    private SeekBar zoomSlider;
    private View sliderControls;
    private View presetControls;
    private TextView presetModeButton;
    private TextView sliderModeButton;
    private boolean sliderMode = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new PriceStore(this);
        chartClient = new ChartDataClient(new ResponseCache(new File(getCacheDir(), "charts"),
                url -> HttpClient.get(url, 4_000, 7_000)));
        coinList = store.coins();
        String requestedCoin = getIntent().getStringExtra(EXTRA_COIN_ID);
        // Only when opened from a widget, not when Android recreates the screen.
        if (savedInstanceState == null && requestedCoin != null) {
            store.saveAppCoinId(requestedCoin);
        }
        selectedCoin = coinList.resolve(store.appCoinId());
        currencyPreference = store.currencyPreference();
        if (currencyPreference == CurrencyPreference.USD) {
            selectedCurrency = ChartCurrency.USD;
        }
        getWindow().setStatusBarColor(BACKGROUND);
        getWindow().setNavigationBarColor(BACKGROUND);
        getWindow().getDecorView().setSystemUiVisibility(0);
        setContentView(buildContent());
        showSelectedCoin();
    }

    @Override
    protected void onStart() {
        super.onStart();
        store.observeSnapshot(this::renderStoredPrice);
    }

    @Override
    protected void onStop() {
        store.stopObserving();
        handler.removeCallbacks(loadSelectedChart);
        super.onStop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        try {
            WidgetScheduler.schedulePeriodic(getApplicationContext());
        } catch (RuntimeException ignored) {
            // Keep the market screen usable on broken vendor WorkManager builds.
        }
        renderStoredPrice();
        refreshPriceInBackground();
        long now = SystemClock.elapsedRealtime();
        if (chartsLoadedAt == 0 || now - chartsLoadedAt >= CHART_RELOAD_AGE_MS) {
            // The disk cache decides what really needs to be downloaded again.
            charts.clear();
            chartsLoadedAt = now;
        }
        renderZoomWindow();
    }

    private View buildContent() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(19), dp(20), dp(16));
        page.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(dp(20), dp(19) + insets.getSystemWindowInsetTop(),
                    dp(20), dp(16) + insets.getSystemWindowInsetBottom());
            return insets;
        });
        page.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Color.rgb(30, 22, 14), BACKGROUND, Color.rgb(8, 13, 19)}));

        page.addView(buildHeader());
        page.addView(buildHeroCard());
        page.addView(buildChartCard(), chartCardParams());
        page.addView(buildZoomSelector());

        footerText = text(getString(R.string.public_market_data), 11,
                FOOTER_TEXT, Typeface.NORMAL);
        footerText.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams footerParams = wrapMatch();
        footerParams.topMargin = dp(12);
        page.addView(footerText, footerParams);

        currencyPreferenceText = text(currencyPreferenceLabel(), 11,
                FOOTER_TEXT, Typeface.NORMAL);
        currencyPreferenceText.setGravity(Gravity.CENTER);
        currencyPreferenceText.setPadding(dp(8), dp(6), dp(8), dp(2));
        currencyPreferenceText.setOnClickListener(v ->
                applyCurrencyPreference(currencyPreference.next()));
        page.addView(currencyPreferenceText, wrapMatch());

        return page;
    }

    private View buildHeader() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        View.OnClickListener showNextCoin = view ->
                selectCoin(coinList.next(selectedCoin.id));
        coinSign = text("", 25, BITCOIN, Typeface.BOLD);
        coinSign.setGravity(Gravity.CENTER);
        coinSign.setSingleLine(true);
        coinSign.setBackground(ShapeFactory.roundedBorder(Color.rgb(32, 24, 16),
                Color.rgb(110, 68, 24), 15, 1));
        coinSign.setContentDescription(getString(R.string.next_coin));
        coinSign.setOnClickListener(showNextCoin);
        row.addView(coinSign, new LinearLayout.LayoutParams(dp(46), dp(46)));

        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);
        names.setOnClickListener(showNextCoin);
        coinName = text("", 20, TEXT_PRIMARY, Typeface.BOLD);
        coinName.setSingleLine(true);
        coinName.setEllipsize(TextUtils.TruncateAt.END);
        TextView subtitle = text(getString(R.string.market_overview), 10,
                TEXT_MUTED, Typeface.BOLD);
        subtitle.setLetterSpacing(0.14f);
        LinearLayout.LayoutParams subParams = wrapWrap();
        subParams.topMargin = dp(4);
        names.addView(coinName);
        names.addView(subtitle, subParams);
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        nameParams.leftMargin = dp(12);
        row.addView(names, nameParams);

        TextView market = text(getString(R.string.market_badge), 10, BITCOIN, Typeface.BOLD);
        market.setLetterSpacing(0.08f);
        market.setGravity(Gravity.CENTER);
        market.setPadding(dp(11), 0, dp(11), 0);
        market.setBackground(ShapeFactory.roundedBorder(Color.rgb(29, 23, 17),
                Color.rgb(82, 55, 25), 14, 1));
        row.addView(market, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(29)));
        return row;
    }

    private View buildHeroCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(16), dp(20), dp(16));
        card.setBackground(ShapeFactory.roundedGradient(
                Color.rgb(44, 30, 18), Color.rgb(18, 22, 29), 22));
        LinearLayout.LayoutParams cardParams = wrapMatch();
        cardParams.topMargin = dp(18);
        card.setLayoutParams(cardParams);

        LinearLayout labelRow = new LinearLayout(this);
        labelRow.setOrientation(LinearLayout.HORIZONTAL);
        HorizontalScrollView coinScroller = new HorizontalScrollView(this);
        coinScroller.setHorizontalScrollBarEnabled(false);
        coinScroller.addView(buildCoinSelector());
        LinearLayout.LayoutParams coinParams = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        coinParams.rightMargin = dp(12);
        labelRow.addView(coinScroller, coinParams);
        currencySelector = buildCurrencySelector();
        currencySelector.setVisibility(currencyPreference == CurrencyPreference.BOTH
                ? View.VISIBLE : View.GONE);
        labelRow.addView(currencySelector);
        card.addView(labelRow);

        // Shrinks to fit, because prices of small coins have many digits.
        priceText = text("", 43, TEXT_PRIMARY, Typeface.BOLD);
        priceText.setMaxLines(1);
        priceText.setAutoSizeTextTypeUniformWithConfiguration(
                16, 43, 1, TypedValue.COMPLEX_UNIT_SP);
        alternatePriceText = text("", 17, TEXT_MUTED, Typeface.BOLD);
        alternatePriceText.setVisibility(currencyPreference == CurrencyPreference.BOTH
                ? View.VISIBLE : View.GONE);
        card.addView(heroRow(priceText, dp(54), alternatePriceText), heroRowParams(9));

        changeText = text("", 13, TEXT_MUTED, Typeface.BOLD);
        ratioText = text("", 13, TEXT_MUTED, Typeface.BOLD);
        card.addView(heroRow(changeText, LinearLayout.LayoutParams.WRAP_CONTENT, ratioText),
                heroRowParams(5));
        return card;
    }

    /** Main value on the left, related value at the right edge on the same baseline. */
    private LinearLayout heroRow(TextView main, int mainHeight, TextView related) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(main, new LinearLayout.LayoutParams(0, mainHeight, 1f));
        LinearLayout.LayoutParams relatedParams = wrapWrap();
        relatedParams.leftMargin = dp(12);
        related.setMaxLines(1);
        row.addView(related, relatedParams);
        return row;
    }

    private LinearLayout.LayoutParams heroRowParams(int topMargin) {
        LinearLayout.LayoutParams params = wrapMatch();
        params.topMargin = dp(topMargin);
        return params;
    }

    private LinearLayout selectorRow() {
        LinearLayout selector = new LinearLayout(this);
        selector.setOrientation(LinearLayout.HORIZONTAL);
        selector.setPadding(dp(2), dp(2), dp(2), dp(2));
        selector.setBackground(ShapeFactory.roundedBorder(Color.rgb(20, 23, 29),
                Color.rgb(63, 52, 38), 13, 1));
        return selector;
    }

    private View buildCoinSelector() {
        LinearLayout selector = selectorRow();
        for (Coin coin : coinList.rotation()) {
            TextView button = text(coin.symbol, 10, TEXT_MUTED, Typeface.BOLD);
            button.setGravity(Gravity.CENTER);
            button.setSingleLine(true);
            button.setMinWidth(dp(47));
            button.setPadding(dp(8), 0, dp(8), 0);
            button.setOnClickListener(view -> selectCoin(coin));
            selector.addView(button, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, dp(25)));
            coinButtons.put(coin.id, button);
        }
        return selector;
    }

    private View buildCurrencySelector() {
        LinearLayout selector = selectorRow();
        for (ChartCurrency currency : ChartCurrency.values()) {
            TextView button = text(currency.code, 10, TEXT_MUTED, Typeface.BOLD);
            button.setGravity(Gravity.CENTER);
            button.setOnClickListener(view -> selectCurrency(currency));
            selector.addView(button, new LinearLayout.LayoutParams(dp(47), dp(25)));
            currencyButtons.put(currency, button);
        }
        updateCurrencyButtons();
        return selector;
    }

    private View buildChartCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12), dp(13), dp(12), dp(10));
        card.setBackground(ShapeFactory.roundedBorder(SURFACE, BORDER, 22, 1));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(5), 0, dp(5), 0);
        TextView label = text(getString(R.string.chart_history), 10, TEXT_MUTED, Typeface.BOLD);
        label.setLetterSpacing(0.13f);
        header.addView(label);
        chartRangeText = text(getString(R.string.range_day).toUpperCase(Locale.getDefault()), 10,
                BITCOIN, Typeface.BOLD);
        chartRangeText.setLetterSpacing(0.08f);
        chartRangeText.setGravity(Gravity.END);
        chartRangeText.setSingleLine(true);
        header.addView(chartRangeText);
        card.addView(header, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(43)));

        chartView = new BitcoinChartView(this);
        card.addView(chartView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleSmall);
        progress.setIndeterminateTintList(ColorStateList.valueOf(BITCOIN));
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(dp(22), dp(22));
        progressParams.gravity = Gravity.CENTER_HORIZONTAL;
        progressParams.topMargin = -dp(39);
        progressParams.bottomMargin = dp(17);
        card.addView(progress, progressParams);

        LinearLayout stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.HORIZONTAL);
        stats.setPadding(dp(3), dp(5), dp(3), 0);
        lowText = stat(getString(R.string.low), "—", Gravity.START);
        highText = stat(getString(R.string.high), "—", Gravity.END);
        stats.addView(lowText, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        stats.addView(highText, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(stats);
        return card;
    }

    private View buildZoomSelector() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(12), dp(4), dp(12), dp(4));
        panel.setBackground(ShapeFactory.roundedBorder(Color.rgb(13, 17, 22),
                Color.rgb(30, 37, 46), 17, 1));

        LinearLayout modeSelector = new LinearLayout(this);
        modeSelector.setOrientation(LinearLayout.HORIZONTAL);
        modeSelector.setPadding(dp(2), dp(2), dp(2), dp(2));
        modeSelector.setBackground(ShapeFactory.roundedBorder(Color.rgb(20, 23, 29),
                Color.rgb(48, 55, 65), 12, 1));
        presetModeButton = modeButton(getString(R.string.zoom_mode_presets), false);
        sliderModeButton = modeButton(getString(R.string.zoom_mode_slider), true);
        presetModeButton.setOnClickListener(view -> setSliderMode(false));
        sliderModeButton.setOnClickListener(view -> setSliderMode(true));
        modeSelector.addView(presetModeButton, new LinearLayout.LayoutParams(0, dp(25), 1f));
        modeSelector.addView(sliderModeButton, new LinearLayout.LayoutParams(0, dp(25), 1f));
        LinearLayout.LayoutParams modeParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(29));
        modeParams.leftMargin = dp(75);
        modeParams.rightMargin = dp(75);
        modeParams.bottomMargin = dp(2);
        panel.addView(modeSelector, modeParams);

        presetControls = buildPresetControls();
        presetControls.setVisibility(View.GONE);
        panel.addView(presetControls);

        LinearLayout sliderPanel = new LinearLayout(this);
        sliderPanel.setOrientation(LinearLayout.VERTICAL);
        zoomSlider = new SeekBar(this);
        zoomSlider.setMax(ChartZoom.MAX_PROGRESS);
        zoomSlider.setProgress(zoomProgress);
        zoomSlider.setProgressTintList(ColorStateList.valueOf(BITCOIN));
        zoomSlider.setThumbTintList(ColorStateList.valueOf(Color.rgb(255, 177, 66)));
        zoomSlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progressValue,
                                                    boolean fromUser) {
                zoomProgress = progressValue;
                updatePresetButtons();
                renderZoomWindow();
            }

            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        sliderPanel.addView(zoomSlider, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(34)));

        sliderPanel.addView(new ZoomMarkerView(this), new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(17)));

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.HORIZONTAL);
        TextView near = text(getString(R.string.zoom_out), 9, TEXT_MUTED, Typeface.BOLD);
        TextView far = text(getString(R.string.zoom_in), 9, TEXT_MUTED, Typeface.BOLD);
        far.setGravity(Gravity.END);
        labels.addView(near, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        labels.addView(far, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        sliderPanel.addView(labels);
        sliderControls = sliderPanel;
        panel.addView(sliderControls);
        return panel;
    }

    private TextView modeButton(String label, boolean selected) {
        TextView button = text(label, 9,
                selected ? Color.rgb(20, 16, 12) : TEXT_MUTED, Typeface.BOLD);
        button.setGravity(Gravity.CENTER);
        button.setSingleLine(true);
        button.setBackground(selected
                ? ShapeFactory.roundedGradient(Color.rgb(255, 177, 66), BITCOIN, 10)
                : ShapeFactory.rounded(Color.TRANSPARENT, 10));
        return button;
    }

    private View buildPresetControls() {
        LinearLayout ranges = new LinearLayout(this);
        ranges.setOrientation(LinearLayout.HORIZONTAL);
        ranges.setGravity(Gravity.CENTER);
        for (ChartRange range : PRESET_RANGES) {
            TextView button = text(range.label(this), 9, TEXT_MUTED, Typeface.BOLD);
            button.setGravity(Gravity.CENTER);
            button.setSingleLine(true);
            button.setPadding(dp(1), dp(8), dp(1), dp(8));
            button.setOnClickListener(view -> selectPreset(range));
            ranges.addView(button, new LinearLayout.LayoutParams(0, dp(38), 1f));
            presetButtons.put(range, button);
        }
        updatePresetButtons();
        return ranges;
    }

    private void setSliderMode(boolean useSlider) {
        if (sliderMode == useSlider) return;
        sliderMode = useSlider;
        sliderControls.setVisibility(useSlider ? View.VISIBLE : View.GONE);
        presetControls.setVisibility(useSlider ? View.GONE : View.VISIBLE);
        if (!useSlider) selectPreset(nearestPreset(zoomProgress));
        updateModeButtons();
    }

    private void updateModeButtons() {
        styleModeButton(presetModeButton, !sliderMode);
        styleModeButton(sliderModeButton, sliderMode);
    }

    private void styleModeButton(TextView button, boolean selected) {
        button.setTextColor(selected ? Color.rgb(20, 16, 12) : TEXT_MUTED);
        button.setBackground(selected
                ? ShapeFactory.roundedGradient(Color.rgb(255, 177, 66), BITCOIN, 10)
                : ShapeFactory.rounded(Color.TRANSPARENT, 10));
    }

    private void selectPreset(ChartRange range) {
        int progressValue = presetProgress(range);
        zoomProgress = progressValue;
        zoomSlider.setProgress(progressValue);
        updatePresetButtons();
        renderZoomWindow();
    }

    private void updatePresetButtons() {
        for (ChartRange range : PRESET_RANGES) {
            TextView button = presetButtons.get(range);
            if (button == null) continue;
            boolean selected = presetProgress(range) == zoomProgress;
            button.setTextColor(selected ? Color.rgb(20, 16, 12) : TEXT_MUTED);
            button.setBackground(selected
                    ? ShapeFactory.roundedGradient(Color.rgb(255, 177, 66), BITCOIN, 11)
                    : ShapeFactory.rounded(Color.TRANSPARENT, 11));
        }
    }

    private ChartRange nearestPreset(int progressValue) {
        ChartRange closest = ChartRange.HOUR;
        int distance = Integer.MAX_VALUE;
        for (ChartRange range : PRESET_RANGES) {
            int candidateDistance = Math.abs(progressValue - presetProgress(range));
            if (candidateDistance < distance) {
                closest = range;
                distance = candidateDistance;
            }
        }
        return closest;
    }

    private int presetProgress(ChartRange range) {
        switch (range) {
            case HOUR: return 0;
            case DAY: return 200;
            case FOUR_DAYS: return 400;
            case FOURTEEN_DAYS: return 600;
            case FOUR_WEEKS: return 800;
            case ALL: return ChartZoom.MAX_PROGRESS;
            default: throw new IllegalArgumentException("Not a visible preset: " + range);
        }
    }

    private TextView stat(String label, String value, int gravity) {
        TextView view = text(label + "\n" + value, 10, TEXT_MUTED, Typeface.BOLD);
        view.setGravity(gravity);
        view.setLineSpacing(dp(3), 1f);
        return view;
    }

    private LinearLayout.LayoutParams chartCardParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        params.topMargin = dp(15);
        params.bottomMargin = dp(13);
        return params;
    }

    private void selectCoin(Coin coin) {
        if (coin.id.equals(selectedCoin.id)) return;
        selectedCoin = coin;
        store.saveAppCoinId(coin.id);
        showSelectedCoin();
        clearChart();
        renderStoredPrice();
        renderZoomWindow();
        refreshPriceInBackground();
    }

    private void showSelectedCoin() {
        String sign = selectedCoin.sign();
        coinSign.setText(sign);
        coinSign.setTextSize(sign.length() == 1 ? 25 : sign.length() <= 4 ? 13 : 9);
        coinName.setText(selectedCoin.name);
        for (Map.Entry<String, TextView> entry : coinButtons.entrySet()) {
            styleSelectorButton(entry.getValue(), entry.getKey().equals(selectedCoin.id));
        }
    }

    /** Never leaves the chart of another coin or currency under the new label. */
    private void clearChart() {
        chartView.clear();
        lowText.setText(getString(R.string.low) + "\n—");
        highText.setText(getString(R.string.high) + "\n—");
    }

    private void selectCurrency(ChartCurrency currency) {
        if (selectedCurrency == currency) return;
        selectedCurrency = currency;
        updateCurrencyButtons();
        clearChart();
        renderStoredPrice();
        renderZoomWindow();
    }

    private void applyCurrencyPreference(CurrencyPreference preference) {
        currencyPreference = preference;
        store.saveCurrencyPreference(preference);
        if (currencyPreferenceText != null) {
            currencyPreferenceText.setText(currencyPreferenceLabel());
        }
        if (currencySelector != null) {
            currencySelector.setVisibility(preference == CurrencyPreference.BOTH
                    ? View.VISIBLE : View.GONE);
        }
        if (alternatePriceText != null) {
            alternatePriceText.setVisibility(preference == CurrencyPreference.BOTH
                    ? View.VISIBLE : View.GONE);
        }

        ChartCurrency target = preference == CurrencyPreference.USD
                ? ChartCurrency.USD : preference == CurrencyPreference.EUR
                ? ChartCurrency.EUR : selectedCurrency;
        selectCurrency(target);
        try {
            WidgetRenderer.renderAll(getApplicationContext());
        } catch (RuntimeException ignored) {
            // The preference is saved even if a launcher rejects an immediate redraw.
        }
    }

    private String currencyPreferenceLabel() {
        String value = currencyPreference == CurrencyPreference.BOTH
                ? getString(R.string.currency_both) : currencyPreference.name();
        return getString(R.string.currency_preference, value);
    }

    private void updateCurrencyButtons() {
        for (ChartCurrency currency : ChartCurrency.values()) {
            TextView button = currencyButtons.get(currency);
            if (button != null) styleSelectorButton(button, currency == selectedCurrency);
        }
    }

    private void styleSelectorButton(TextView button, boolean selected) {
        button.setTextColor(selected ? Color.rgb(20, 16, 12) : TEXT_MUTED);
        button.setBackground(selected
                ? ShapeFactory.roundedGradient(Color.rgb(255, 177, 66), BITCOIN, 11)
                : ShapeFactory.rounded(Color.TRANSPARENT, 11));
    }

    private static String chartKey(Coin coin, ChartCurrency currency, ChartRange range) {
        return coin.id + "/" + currency + "/" + range;
    }

    private String selectedChartKey() {
        return chartKey(selectedCoin, selectedCurrency, ChartZoom.sourceFor(zoomProgress));
    }

    private void loadSelectedChart() {
        ChartRange range = ChartZoom.sourceFor(zoomProgress);
        Coin coin = selectedCoin;
        ChartCurrency currency = selectedCurrency;
        String key = chartKey(coin, currency, range);
        if (charts.containsKey(key) || !loading.add(key)) return;
        Quote known = store.snapshot().quote(coin.id);
        new Thread(() -> {
            ChartSeries series = null;
            try {
                series = chartClient.fetch(range, coin, known, currency,
                        System.currentTimeMillis());
            } catch (Exception ignored) {
                // A calm inline error is more useful here than raw network details.
            }
            ChartSeries result = series;
            handler.post(() -> {
                loading.remove(key);
                if (isFinishing() || isDestroyed()) return;
                if (result != null) charts.put(key, result);
                if (!key.equals(selectedChartKey())) return;
                if (result != null) {
                    renderZoomWindow();
                } else {
                    progress.setVisibility(View.GONE);
                    chartView.showError();
                    footerText.setText(R.string.chart_unavailable);
                }
            });
        }, "chart-" + range.name().toLowerCase(Locale.US)).start();
    }

    private void renderZoomWindow() {
        handler.removeCallbacks(loadSelectedChart);
        ChartRange source = ChartZoom.sourceFor(zoomProgress);
        ChartSeries full = charts.get(selectedChartKey());
        if (full == null) {
            progress.setVisibility(View.VISIBLE);
            footerText.setText(R.string.chart_loading);
            updateZoomLabel(null, zoomDurationSeconds());
            // Waits a moment so that dragging the slider does not load every range.
            handler.postDelayed(loadSelectedChart, CHART_LOAD_DELAY_MS);
            return;
        }
        progress.setVisibility(View.GONE);
        renderFooter();
        long duration = zoomDurationSeconds();
        ChartSeries visible = ChartZoom.window(full, duration);
        chartView.setSeries(visible, source, selectedCurrency);
        showChartStats(visible);
        updateZoomLabel(visible, duration);
    }

    private long zoomDurationSeconds() {
        ChartSeries all = charts.get(chartKey(selectedCoin, selectedCurrency, ChartRange.ALL));
        long allTime = ChartZoom.ASSUMED_ALL_TIME_SECONDS;
        if (all != null && all.points.size() >= 2) {
            allTime = Math.max(28L * 24 * 60 * 60,
                    (all.points.get(all.points.size() - 1).timestampMillis
                            - all.points.get(0).timestampMillis) / 1000L);
        }
        return ChartZoom.durationSeconds(zoomProgress, allTime);
    }

    private void updateZoomLabel(ChartSeries visible, long durationSeconds) {
        String duration = formatZoomDuration(durationSeconds);
        if (visible == null || visible.points.size() < 2) {
            chartRangeText.setText(duration.toUpperCase(Locale.getDefault()));
            return;
        }
        long start = visible.points.get(0).timestampMillis;
        long end = visible.points.get(visible.points.size() - 1).timestampMillis;
        boolean german = Locale.GERMAN.getLanguage().equals(Locale.getDefault().getLanguage());
        String pattern = german ? "dd.MM.yy" : "MMM d, yy";
        SimpleDateFormat date = new SimpleDateFormat(pattern, Locale.getDefault());
        chartRangeText.setText((duration + "  ·  " + date.format(new Date(start))
                + " – " + date.format(new Date(end))).toUpperCase(Locale.getDefault()));
    }

    private String formatZoomDuration(long seconds) {
        if (zoomProgress == ChartZoom.MAX_PROGRESS) return getString(R.string.zoom_period_all);
        long hours = Math.max(1, Math.round(seconds / 3600.0));
        if (hours < 48) return getString(R.string.zoom_period_hours, hours);
        long days = Math.round(hours / 24.0);
        if (days < 14) return getString(R.string.zoom_period_days, days);
        if (days < 70) return getString(R.string.zoom_period_weeks, Math.round(days / 7.0));
        if (days < 730) return getString(R.string.zoom_period_months, Math.round(days / 30.44));
        return getString(R.string.zoom_period_years, Math.round(days / 365.25));
    }

    private void showChartStats(ChartSeries series) {
        lowText.setText(getString(R.string.low) + "\n" + selectedCurrency.format(series.minPrice()));
        lowText.setTextColor(Color.rgb(153, 163, 175));
        highText.setText(getString(R.string.high) + "\n" + selectedCurrency.format(series.maxPrice()));
        highText.setTextColor(Color.rgb(214, 220, 227));
    }

    private void refreshPriceInBackground() {
        Context appContext = getApplicationContext();
        new Thread(() -> {
            try {
                PriceUpdater.update(appContext, false);
            } catch (Throwable ignored) {
                // Cached prices and chart remain useful if the live refresh fails.
            }
        }, "price-refresh").start();
    }

    private void renderStoredPrice() {
        PriceSnapshot snapshot = store.snapshot();
        Quote quote = snapshot.quote(selectedCoin.id);
        double usd = quote == null ? Double.NaN : quote.usd;
        double eur = usd * snapshot.eurPerUsd;
        double change = quote == null ? Double.NaN : quote.changePercent;
        boolean showsEur = selectedCurrency == ChartCurrency.EUR;
        ChartCurrency alternate = showsEur ? ChartCurrency.USD : ChartCurrency.EUR;
        priceText.setText(selectedCurrency.format(showsEur ? eur : usd));
        alternatePriceText.setText(alternate.format(showsEur ? usd : eur));
        if (Double.isNaN(change)) {
            changeText.setText(getString(R.string.range_day) + "  —");
            changeText.setTextColor(TEXT_MUTED);
        } else {
            boolean positive = change >= 0;
            changeText.setText(getString(R.string.change_24_hours,
                    positive ? "▲" : "▼", Math.abs(change)));
            changeText.setTextColor(positive ? GREEN : RED);
            chartView.setDayChangePositive(positive);
        }
        Coin ratioCoin = coinList.ratioCoin(selectedCoin);
        ratioText.setVisibility(ratioCoin == null ? View.GONE : View.VISIBLE);
        if (ratioCoin != null) {
            ratioText.setText(ratioCoin.symbol + "/BTC  "
                    + Numbers.format(snapshot.btcRatio(ratioCoin.id), Locale.getDefault()));
        }
        renderFooter();
    }

    private void renderFooter() {
        Quote quote = store.snapshot().quote(selectedCoin.id);
        if (quote != null) {
            String time = new SimpleDateFormat("HH:mm", Locale.getDefault())
                    .format(new Date(quote.updatedAt));
            footerText.setText(getString(R.string.updated_market_data, time));
        }
    }

    private TextView text(String value, float sp, int color, int style) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sp);
        view.setTextColor(color);
        view.setTypeface(getResources().getFont(R.font.space_grotesk_bold), style);
        view.setIncludeFontPadding(false);
        return view;
    }

    private LinearLayout.LayoutParams wrapWrap() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams wrapMatch() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
