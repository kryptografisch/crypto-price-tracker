package biz.kryptografische.cryptopricetracker;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.function.Consumer;

/** Colours and building blocks shared by the screens. */
final class Ui {
    static final int BACKGROUND = Color.rgb(8, 11, 15);
    static final int SURFACE = Color.rgb(17, 22, 29);
    static final int BORDER = Color.rgb(40, 48, 59);
    static final int TEXT_PRIMARY = Color.rgb(247, 248, 250);
    static final int TEXT_MUTED = Color.rgb(135, 145, 158);
    static final int ACCENT = Color.rgb(247, 147, 26);
    static final int GREEN = Color.rgb(64, 201, 137);
    static final int RED = Color.rgb(244, 99, 109);
    private static final int TEXT_ON_ACCENT = Color.rgb(20, 16, 12);

    private Ui() {}

    static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    static TextView text(Context context, String value, float sp, int color, int style) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(sp);
        view.setTextColor(color);
        view.setTypeface(context.getResources().getFont(R.font.space_grotesk_bold), style);
        view.setIncludeFontPadding(false);
        return view;
    }

    static LinearLayout row(Context context) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    /** Full-screen column that keeps clear of the system bars and the keyboard. */
    static void stylePage(View page) {
        Context context = page.getContext();
        int side = dp(context, 20);
        int top = dp(context, 19);
        int bottom = dp(context, 16);
        page.setPadding(side, top, side, bottom);
        page.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(side, top + insets.getSystemWindowInsetTop(),
                    side, bottom + insets.getSystemWindowInsetBottom());
            return insets;
        });
        page.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Color.rgb(30, 22, 14), BACKGROUND, Color.rgb(8, 13, 19)}));
    }

    /** Back button and title of a screen that is opened from another one. */
    static View header(Activity activity, int titleResource) {
        LinearLayout row = row(activity);
        TextView back = iconButton(activity, "←", activity.getString(R.string.back));
        back.setOnClickListener(view -> activity.finish());
        int size = dp(activity, 46);
        row.addView(back, new LinearLayout.LayoutParams(size, size));
        TextView title = text(activity, activity.getString(titleResource), 20,
                TEXT_PRIMARY, Typeface.BOLD);
        title.setPadding(dp(activity, 12), 0, 0, 0);
        row.addView(title);
        return row;
    }

    /** Shows the content as a scrolling page. */
    static void setPage(Activity activity, View content) {
        activity.getWindow().setStatusBarColor(BACKGROUND);
        activity.getWindow().setNavigationBarColor(BACKGROUND);
        ScrollView page = new ScrollView(activity);
        stylePage(page);
        page.setClipToPadding(false);
        page.addView(content);
        activity.setContentView(page);
    }

    static LinearLayout column(Context context) {
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    /** Box around rows made of a label and actions. */
    static LinearLayout card(Context context) {
        LinearLayout card = column(context);
        card.setPadding(dp(context, 14), dp(context, 4), dp(context, 6), dp(context, 4));
        card.setBackground(ShapeFactory.roundedBorder(SURFACE, BORDER, 18, 1));
        return card;
    }

    /** Adds a title with a smaller line below it, which takes all free width. */
    static void addLabel(LinearLayout row, String title, int titleColor, String detail) {
        Context context = row.getContext();
        LinearLayout label = column(context);
        TextView titleView = text(context, title, 14, titleColor, Typeface.BOLD);
        TextView detailView = text(context, detail, 11, TEXT_MUTED, Typeface.NORMAL);
        for (TextView view : new TextView[]{titleView, detailView}) {
            view.setSingleLine(true);
            view.setEllipsize(TextUtils.TruncateAt.END);
        }
        label.addView(titleView);
        label.addView(detailView, margins(context, 3, 0));
        row.addView(label, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
    }

    /** Adds a symbol that can be tapped. */
    static void addAction(LinearLayout row, String symbol, String description,
                          boolean enabled, Runnable action) {
        Context context = row.getContext();
        TextView button = text(context, symbol, 16, TEXT_PRIMARY, Typeface.BOLD);
        button.setGravity(Gravity.CENTER);
        button.setContentDescription(description);
        button.setAlpha(enabled ? 1f : 0.25f);
        if (enabled) button.setOnClickListener(view -> action.run());
        row.addView(button, new LinearLayout.LayoutParams(dp(context, 40), dp(context, 52)));
    }

    /** Line between the rows of a card. */
    static void addLine(LinearLayout card) {
        Context context = card.getContext();
        View line = new View(context);
        line.setBackgroundColor(BORDER);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(context, 1));
        // Cards have less padding on this side.
        params.rightMargin = dp(context, 8);
        card.addView(line, params);
    }

    /** Small explanation below a setting. */
    static TextView hint(Context context, int textResource) {
        TextView hint = text(context, context.getString(textResource), 11,
                TEXT_MUTED, Typeface.NORMAL);
        hint.setLineSpacing(dp(context, 3), 1f);
        return hint;
    }

    /** Text field without its own padding or line. */
    static EditText inputField(Context context) {
        EditText field = new EditText(context);
        field.setHintTextColor(TEXT_MUTED);
        field.setTextColor(TEXT_PRIMARY);
        field.setTextSize(14);
        field.setBackground(null);
        field.setPadding(0, 0, 0, 0);
        return field;
    }

    static void addTextButton(LinearLayout row, int textResource, Runnable action) {
        Context context = row.getContext();
        TextView button = text(context, context.getString(textResource), 12,
                ACCENT, Typeface.BOLD);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(context, 12), 0, dp(context, 12), 0);
        button.setOnClickListener(view -> action.run());
        row.addView(button, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(context, 46)));
    }

    static void hideKeyboard(View field) {
        field.getContext().getSystemService(InputMethodManager.class)
                .hideSoftInputFromWindow(field.getWindowToken(), 0);
    }

    /**
     * Buttons of which one is selected.
     *
     * @param colors one for each choice, or none for the usual colour
     */
    static <T> LinearLayout choices(Context context, String[] labels, T[] values, T selected,
                                    Consumer<T> onSelected, int... colors) {
        LinearLayout row = row(context);
        int padding = dp(context, 3);
        row.setPadding(padding, padding, padding, padding);
        row.setBackground(controlBackground());
        TextView[] buttons = new TextView[labels.length];
        for (int index = 0; index < labels.length; index++) {
            T value = values[index];
            int color = colors.length == 0 ? ACCENT : colors[index];
            TextView button = text(context, labels[index], 12, TEXT_MUTED, Typeface.BOLD);
            buttons[index] = button;
            button.setGravity(Gravity.CENTER);
            button.setSingleLine(true);
            styleChoice(button, value.equals(selected), color);
            button.setOnClickListener(view -> {
                for (TextView other : buttons) styleChoice(other, other == button, color);
                onSelected.accept(value);
            });
            row.addView(button, new LinearLayout.LayoutParams(0, dp(context, 40), 1f));
        }
        return row;
    }

    static Drawable controlBackground() {
        return ShapeFactory.roundedBorder(SURFACE, BORDER, 14, 1);
    }

    /** Full width, with space above and below. */
    static LinearLayout.LayoutParams margins(Context context, int top, int bottom) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(context, top);
        params.bottomMargin = dp(context, bottom);
        return params;
    }

    static void styleChoice(TextView button, boolean selected, int color) {
        button.setTextColor(selected ? TEXT_ON_ACCENT : TEXT_MUTED);
        button.setBackground(selected
                ? ShapeFactory.roundedGradient(blend(color, Color.WHITE, 0.75f), color, 11)
                : ShapeFactory.rounded(Color.TRANSPARENT, 11));
    }

    /** @param share how much of the colour is used, from 0 to 1 */
    static int blend(int color, int base, float share) {
        return Color.rgb(
                Math.round(Color.red(base) + (Color.red(color) - Color.red(base)) * share),
                Math.round(Color.green(base) + (Color.green(color) - Color.green(base)) * share),
                Math.round(Color.blue(base) + (Color.blue(color) - Color.blue(base)) * share));
    }

    /** Square button with a border, showing a single symbol. */
    static TextView iconButton(Context context, String symbol, String description) {
        TextView button = text(context, symbol, 20, ACCENT, Typeface.BOLD);
        button.setGravity(Gravity.CENTER);
        button.setContentDescription(description);
        button.setBackground(ShapeFactory.roundedBorder(Color.rgb(29, 23, 17),
                Color.rgb(82, 55, 25), 14, 1));
        return button;
    }
}
