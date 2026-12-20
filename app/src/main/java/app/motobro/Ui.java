package app.motobro;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

public final class Ui {
    public static final int BACKGROUND = Color.rgb(9, 9, 11);
    public static final int CARD = Color.rgb(24, 24, 27);
    public static final int CARD_LIGHT = Color.rgb(39, 39, 42);
    public static final int TEXT = Color.rgb(244, 244, 245);
    public static final int MUTED = Color.rgb(199, 199, 207);

    private Ui() {
    }

    public static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    public static GradientDrawable rounded(int color, int radiusDp, Context context) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(context, radiusDp));
        return drawable;
    }

    public static TextView text(Context context, String value, float size, int color) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setPadding(0, 0, 0, 0);
        return view;
    }

    public static TextView title(Context context, String value) {
        TextView view = text(context, value, 22, TEXT);
        view.setTypeface(view.getTypeface(), android.graphics.Typeface.BOLD);
        return view;
    }

    public static TextView subtitle(Context context, String value) {
        return text(context, value, 14, MUTED);
    }

    public static Button button(Context context, String value, int accent) {
        Button button = new Button(context);
        button.setText(value);
        button.setTextColor(Color.WHITE);
        button.setTextSize(15);
        button.setAllCaps(false);
        button.setBackground(rounded(accent, 14, context));
        button.setMinHeight(dp(context, 48));
        button.setPadding(dp(context, 16), dp(context, 8), dp(context, 16), dp(context, 8));
        return button;
    }

    public static Button secondaryButton(Context context, String value) {
        Button button = new Button(context);
        button.setText(value);
        button.setTextColor(TEXT);
        button.setTextSize(14);
        button.setAllCaps(false);
        button.setBackground(rounded(CARD_LIGHT, 14, context));
        button.setMinHeight(dp(context, 44));
        button.setPadding(dp(context, 14), dp(context, 6), dp(context, 14), dp(context, 6));
        return button;
    }

    public static EditText number(Context context, String value) {
        EditText edit = new EditText(context);
        edit.setText(value);
        edit.setTextColor(TEXT);
        edit.setTextSize(14);
        edit.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        edit.setSelectAllOnFocus(true);
        edit.setBackground(rounded(CARD_LIGHT, 10, context));
        edit.setPadding(dp(context, 10), dp(context, 6), dp(context, 10), dp(context, 6));
        return edit;
    }

    public static SeekBar seekBar(Context context, int accent, int max) {
        SeekBar seekBar = new SeekBar(context);
        seekBar.setMax(max);
        seekBar.setProgressTintList(ColorStateList.valueOf(accent));
        seekBar.setThumbTintList(ColorStateList.valueOf(accent));
        return seekBar;
    }

    public static Switch toggle(Context context, int accent) {
        Switch toggle = new Switch(context);
        toggle.setThumbTintList(ColorStateList.valueOf(accent));
        toggle.setTrackTintList(ColorStateList.valueOf(accent));
        return toggle;
    }

    public static LinearLayout vertical(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    public static LinearLayout horizontal(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    public static void pad(View view, int left, int top, int right, int bottom) {
        view.setPadding(left, top, right, bottom);
    }

    public static void margins(View view, int left, int top, int right, int bottom) {
        ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) view.getLayoutParams();
        if (params != null) params.setMargins(left, top, right, bottom);
    }

    public static LinearLayout.LayoutParams weights(float weight) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight);
    }

    public static LinearLayout.LayoutParams matchWidth() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }
}
