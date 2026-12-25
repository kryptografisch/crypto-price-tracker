package biz.kryptografische.cryptopricetracker;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Colours and building blocks shared by the screens. */
final class Ui {
    static final int BACKGROUND = Color.rgb(8, 11, 15);
    static final int SURFACE = Color.rgb(17, 22, 29);
    static final int BORDER = Color.rgb(40, 48, 59);
    static final int TEXT_PRIMARY = Color.rgb(247, 248, 250);
    static final int TEXT_MUTED = Color.rgb(135, 145, 158);
    static final int ACCENT = Color.rgb(247, 147, 26);
    private static final int ACCENT_LIGHT = Color.rgb(255, 177, 66);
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

    static void styleChoice(TextView button, boolean selected) {
        styleChoice(button, selected, ACCENT_LIGHT, ACCENT);
    }

    /** Like the other choices, but in the colour of the coin. */
    static void styleCoinChoice(TextView button, boolean selected, int coinColor) {
        styleChoice(button, selected, blend(coinColor, Color.WHITE, 0.75f), coinColor);
    }

    private static void styleChoice(TextView button, boolean selected,
                                    int startColor, int endColor) {
        button.setTextColor(selected ? TEXT_ON_ACCENT : TEXT_MUTED);
        button.setBackground(selected
                ? ShapeFactory.roundedGradient(startColor, endColor, 11)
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
        TextView button = text(context, symbol, 20, ACCENT, android.graphics.Typeface.BOLD);
        button.setGravity(Gravity.CENTER);
        button.setContentDescription(description);
        button.setBackground(ShapeFactory.roundedBorder(Color.rgb(29, 23, 17),
                Color.rgb(82, 55, 25), 14, 1));
        return button;
    }
}
