package biz.kryptografische.cryptopricetracker;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.text.method.DigitsKeyListener;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

/** All alerts with their current value, and a form to add one. */
public final class AlertsActivity extends Activity {
    private static final int CONTROL_HEIGHT = 46;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private PriceStore store;
    private TextView blockedNotice;
    private LinearLayout rows;
    private TextView addRow;
    private View form;
    private TextView coinButton;
    private FrameLayout units;
    private EditText limitField;

    /** Choices for the next alert. */
    private Coin coin;
    private boolean inBtc;
    private boolean above = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new PriceStore(this);

        LinearLayout content = Ui.column(this);
        content.addView(Ui.header(this, R.string.alerts_title));

        blockedNotice = Ui.hint(this, R.string.alerts_blocked);
        blockedNotice.setTextColor(Ui.ACCENT);
        blockedNotice.setOnClickListener(view -> startActivity(
                new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())));
        content.addView(blockedNotice, Ui.margins(this, 20, 0));

        LinearLayout card = Ui.card(this);
        rows = Ui.column(this);
        card.addView(rows);
        addRow = Ui.text(this, "", 14, Ui.TEXT_MUTED, Typeface.BOLD);
        addRow.setGravity(Gravity.CENTER_VERTICAL);
        addRow.setMinHeight(Ui.dp(this, 50));
        addRow.setOnClickListener(view -> showForm(form.getVisibility() != View.VISIBLE));
        card.addView(addRow);
        form = buildForm();
        card.addView(form);
        content.addView(card, Ui.margins(this, 20, 0));

        content.addView(Ui.hint(this, R.string.alerts_hint), Ui.margins(this, 10, 0));
        Ui.setPage(this, content);
        showForm(store.alerts().alerts.isEmpty());
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Also after the user has answered the permission request.
        renderAlerts();
        renderForm();
        WidgetScheduler.updatePeriodic(this);
    }

    private void renderAlerts() {
        PriceSnapshot snapshot = store.snapshot();
        CoinList coins = store.coins();
        List<Alert> alerts = store.alerts().alerts;
        blockedNotice.setVisibility(!alerts.isEmpty() && !AlertNotifier.isAllowed(this)
                ? View.VISIBLE : View.GONE);
        rows.removeAllViews();
        for (Alert alert : alerts) {
            String description = AlertNotifier.describe(this, alert);
            String value = AlertNotifier.describeValue(this, alert, snapshot);
            LinearLayout row = Ui.row(this);
            Ui.addLabel(row, description, coins.resolve(alert.coinId).color(),
                    alert.isReached(snapshot)
                            ? getString(R.string.alert_reached, value) : value);
            Ui.addAction(row, "✕", getString(R.string.remove_coin, description), true, () -> {
                AlertNotifier.change(this, list -> list.withRemoved(alert.key()));
                // Not directly, because the view that was tapped is replaced.
                handler.post(this::renderAlerts);
            });
            rows.addView(row);
        }
        if (!alerts.isEmpty()) Ui.addLine(rows);
    }

    private void showForm(boolean visible) {
        form.setVisibility(visible ? View.VISIBLE : View.GONE);
        addRow.setText((visible ? "−  " : "+  ") + getString(R.string.alerts_add));
        if (!visible) Ui.hideKeyboard(limitField);
    }

    /** First row: coin and unit. Second row: direction and limit. */
    private View buildForm() {
        LinearLayout column = Ui.column(this);
        // The card has less padding on the right.
        column.setPadding(0, 0, Ui.dp(this, 8), Ui.dp(this, 10));

        LinearLayout pairRow = Ui.row(this);
        coinButton = Ui.text(this, "", 14, Ui.TEXT_PRIMARY, Typeface.BOLD);
        coinButton.setGravity(Gravity.CENTER_VERTICAL);
        coinButton.setSingleLine(true);
        coinButton.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), 0);
        coinButton.setBackground(Ui.controlBackground());
        coinButton.setOnClickListener(view -> chooseCoin());
        units = new FrameLayout(this);
        pairRow.addView(coinButton, remainingWidth(0));
        LinearLayout.LayoutParams unitParams = fixedWidth(130);
        unitParams.leftMargin = Ui.dp(this, 8);
        pairRow.addView(units, unitParams);
        column.addView(pairRow);

        LinearLayout limitRow = Ui.row(this);
        LinearLayout directions = Ui.choices(this, new String[]{"▲", "▼"},
                new Boolean[]{true, false}, above, selected -> above = selected,
                Ui.GREEN, Ui.RED);
        directions.getChildAt(0).setContentDescription(getString(R.string.alert_choice_above));
        directions.getChildAt(1).setContentDescription(getString(R.string.alert_choice_below));
        limitRow.addView(directions, fixedWidth(96));

        LinearLayout input = Ui.row(this);
        input.setPadding(Ui.dp(this, 14), 0, 0, 0);
        input.setBackground(Ui.controlBackground());
        limitField = Ui.inputField(this);
        limitField.setKeyListener(DigitsKeyListener.getInstance("0123456789.,"));
        limitField.setRawInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        limitField.setImeOptions(EditorInfo.IME_ACTION_DONE);
        limitField.setOnEditorActionListener((view, actionId, event) -> {
            addAlert();
            return true;
        });
        input.addView(limitField, remainingWidth(0));
        Ui.addTextButton(input, R.string.alert_add, this::addAlert);
        limitRow.addView(input, remainingWidth(8));
        column.addView(limitRow, Ui.margins(this, 8, 0));
        return column;
    }

    private LinearLayout.LayoutParams fixedWidth(int width) {
        return new LinearLayout.LayoutParams(Ui.dp(this, width), Ui.dp(this, CONTROL_HEIGHT));
    }

    private LinearLayout.LayoutParams remainingWidth(int leftMargin) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                Ui.dp(this, CONTROL_HEIGHT), 1f);
        params.leftMargin = Ui.dp(this, leftMargin);
        return params;
    }

    private void renderForm() {
        coin = store.coins().resolve(coin == null ? null : coin.id);
        coinButton.setText(coin.symbol + "  ▾");
        coinButton.setTextColor(coin.color());
        // Bitcoin has no price in Bitcoin.
        if (coin.isBitcoin()) inBtc = false;
        units.removeAllViews();
        units.addView(Ui.choices(this,
                coin.isBitcoin() ? new String[]{"USD"} : new String[]{"USD", "BTC"},
                new Boolean[]{false, true}, inBtc, selected -> {
                    inBtc = selected;
                    showCurrentValue();
                }));
        showCurrentValue();
    }

    private void chooseCoin() {
        List<Coin> coins = store.coins().coins;
        PopupMenu menu = new PopupMenu(this, coinButton);
        for (int index = 0; index < coins.size(); index++) {
            Coin choice = coins.get(index);
            menu.getMenu().add(0, index, index, choice.symbol + "  ·  " + choice.name);
        }
        menu.setOnMenuItemClickListener(item -> {
            coin = coins.get(item.getItemId());
            renderForm();
            return true;
        });
        menu.show();
    }

    /** Shown in the empty field, because it helps to choose a limit. */
    private void showCurrentValue() {
        limitField.setHint(AlertNotifier.describeValue(this, newAlert(0), store.snapshot()));
        limitField.setError(null);
    }

    private Alert newAlert(double limit) {
        return new Alert(coin.id, coin.symbol, inBtc, above, limit, null);
    }

    private void addAlert() {
        double limit = Numbers.parse(limitField.getText().toString(), Locale.getDefault());
        // Also rejects NaN.
        if (!(limit > 0)) {
            limitField.setError(getString(R.string.alert_invalid));
            return;
        }
        // Checked right away, so that a limit already reached waits for the next crossing.
        Alert alert = newAlert(limit).checked(store.snapshot());
        AlertNotifier.change(this, list -> list.withAdded(alert));
        limitField.setText("");
        showForm(false);
        renderAlerts();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && !AlertNotifier.isAllowed(this)) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 0);
        }
    }
}
