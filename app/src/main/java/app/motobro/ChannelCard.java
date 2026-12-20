package app.motobro;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Color;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

@SuppressLint("ViewConstructor")
public class ChannelCard extends LinearLayout {
    public interface Callback {
        void onRemove(Channel channel);
        void onRestart();
    }

    private interface IntChange {
        void changed(int value);
    }

    private final Channel channel;
    private final int accent;
    private final Callback callback;
    private final LevelBarView levelBar;
    private final LinearLayout details;
    private Button detailsButton;
    private final List<SeekBar> eqSliders = new ArrayList<>();
    private boolean detailsVisible;

    public ChannelCard(Context context, Channel channel, int accent, Callback callback) {
        super(context);
        this.channel = channel;
        this.accent = accent;
        this.callback = callback;
        setOrientation(VERTICAL);
        setBackground(Ui.rounded(Ui.CARD, 20, context));
        int padding = Ui.dp(context, 16);
        setPadding(padding, padding, padding, padding);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cardParams.setMargins(0, 0, 0, Ui.dp(context, 12));
        setLayoutParams(cardParams);

        LinearLayout header = Ui.horizontal(context);
        TextView name = Ui.title(context, channel.name);
        name.setTextSize(18);
        name.setOnClickListener(view -> toggleDetails());
        header.addView(name, Ui.weights(1));
        Switch enabled = Ui.toggle(context, accent);
        enabled.setChecked(channel.enabled);
        enabled.setOnCheckedChangeListener((buttonView, isChecked) -> channel.enabled = isChecked);
        header.addView(enabled);
        Button remove = Ui.secondaryButton(context, "×");
        remove.setContentDescription(context.getString(R.string.remove));
        remove.setOnClickListener(view -> callback.onRemove(channel));
        header.addView(remove);
        addView(header, Ui.matchWidth());

        detailsButton = Ui.secondaryButton(context, context.getString(R.string.details));
        detailsButton.setOnClickListener(view -> toggleDetails());
        addView(detailsButton, Ui.matchWidth());

        levelBar = new LevelBarView(context);
        levelBar.setAccent(accent);
        LinearLayout.LayoutParams levelParams = Ui.matchWidth();
        levelParams.height = Ui.dp(context, 8);
        levelParams.topMargin = Ui.dp(context, 12);
        addView(levelBar, levelParams);

        LinearLayout.LayoutParams volumeParams = Ui.matchWidth();
        volumeParams.topMargin = Ui.dp(context, 12);
        addView(buildVolumeRow(context), volumeParams);

        details = Ui.vertical(context);
        details.setVisibility(GONE);
        details.addView(buildDelayRow(context), Ui.matchWidth());
        details.addView(buildPanRow(context), Ui.matchWidth());
        if (channel.type == Channel.Type.MICROPHONE) {
            details.addView(buildThresholdRow(context), Ui.matchWidth());
        } else {
            details.addView(buildDuckingRows(context), Ui.matchWidth());
            details.addView(buildLoopRow(context), Ui.matchWidth());
        }
        details.addView(buildEqRows(context), Ui.matchWidth());
        addView(details, Ui.matchWidth());
    }

    private void toggleDetails() {
        detailsVisible = !detailsVisible;
        details.setVisibility(detailsVisible ? VISIBLE : GONE);
        detailsButton.setText(detailsVisible ? R.string.hide_details : R.string.details);
    }

    public void setLevel(float level) {
        levelBar.setLevel(level);
    }

    private LinearLayout buildVolumeRow(Context context) {
        LinearLayout row = Ui.horizontal(context);
        TextView label = Ui.subtitle(context, context.getString(R.string.volume));
        row.addView(label, Ui.weights(1));
        SeekBar volume = Ui.seekBar(context, accent, 100);
        volume.setProgress(Math.round(channel.volume * 100));
        EditText manual = Ui.number(context, String.format(java.util.Locale.US, "%.2f", channel.volume));
        manual.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        LinearLayout.LayoutParams manualParams = new LinearLayout.LayoutParams(Ui.dp(context, 72), LinearLayout.LayoutParams.WRAP_CONTENT);
        manualParams.leftMargin = Ui.dp(context, 8);
        row.addView(volume, Ui.weights(2));
        row.addView(manual, manualParams);
        volume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                channel.volume = progress / 100.0f;
                manual.setText(String.format(java.util.Locale.US, "%.2f", channel.volume));
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });
        manual.setOnEditorActionListener((view, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE || event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER) {
                updateManualVolume(manual);
                return true;
            }
            return false;
        });
        manual.setOnFocusChangeListener((view, hasFocus) -> {
            if (!hasFocus) updateManualVolume(manual);
        });
        return row;
    }

    private void updateManualVolume(EditText manual) {
        try {
            float value = Float.parseFloat(manual.getText().toString().replace(',', '.'));
            channel.volume = Math.max(0, Math.min(1, value));
            manual.setText(String.format(java.util.Locale.US, "%.2f", channel.volume));
        } catch (NumberFormatException ignored) {
            manual.setText(String.format(java.util.Locale.US, "%.2f", channel.volume));
        }
    }

    private LinearLayout buildDelayRow(Context context) {
        LinearLayout row = Ui.horizontal(context);
        row.addView(Ui.subtitle(context, context.getString(R.string.delay_ms)), Ui.weights(1));
        SeekBar delay = Ui.seekBar(context, accent, 500);
        delay.setProgress(channel.delayMs);
        TextView value = Ui.text(context, context.getString(R.string.delay_value, channel.delayMs), 13, Ui.MUTED);
        value.setGravity(Gravity.END);
        row.addView(delay, Ui.weights(2));
        row.addView(value);
        delay.setOnSeekBarChangeListener(change(progress -> {
            channel.delayMs = progress;
            value.setText(context.getString(R.string.delay_value, progress));
        }));
        return row;
    }

    private LinearLayout buildPanRow(Context context) {
        LinearLayout row = Ui.horizontal(context);
        row.addView(Ui.subtitle(context, context.getString(R.string.pan)), Ui.weights(1));
        SeekBar pan = Ui.seekBar(context, accent, 100);
        pan.setProgress(Math.round((channel.pan + 1) * 50));
        TextView value = Ui.text(context, panText(channel.pan), 13, Ui.MUTED);
        row.addView(pan, Ui.weights(2));
        row.addView(value);
        pan.setOnSeekBarChangeListener(change(progress -> {
            channel.pan = progress / 50.0f - 1;
            value.setText(panText(channel.pan));
        }));
        return row;
    }

    private String panText(float pan) {
        int left = Math.round((1 - pan) * 50);
        int right = Math.round((1 + pan) * 50);
        return getContext().getString(R.string.pan_value, left, right);
    }

    private LinearLayout buildThresholdRow(Context context) {
        LinearLayout container = Ui.vertical(context);
        LinearLayout row = Ui.horizontal(context);
        row.addView(Ui.subtitle(context, context.getString(R.string.noise_gate)), Ui.weights(1));
        SeekBar threshold = Ui.seekBar(context, accent, 50);
        threshold.setProgress(Math.round(channel.threshold * 100));
        TextView value = Ui.text(context, context.getString(R.string.threshold_value, Math.round(channel.threshold * 100)), 13, Ui.MUTED);
        row.addView(threshold, Ui.weights(2));
        row.addView(value);
        threshold.setOnSeekBarChangeListener(change(progress -> {
            channel.threshold = progress / 100.0f;
            value.setText(context.getString(R.string.threshold_value, progress));
        }));
        container.addView(row, Ui.matchWidth());
        container.addView(Ui.subtitle(context, context.getString(R.string.threshold)), Ui.matchWidth());
        return container;
    }

    private LinearLayout buildDuckingRows(Context context) {
        LinearLayout container = Ui.vertical(context);
        LinearLayout switchRow = Ui.horizontal(context);
        switchRow.addView(Ui.subtitle(context, context.getString(R.string.ducking)), Ui.weights(1));
        Switch ducking = Ui.toggle(context, accent);
        ducking.setChecked(channel.duckAmount > 0);
        ducking.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (!isChecked) channel.duckAmount = 0;
            else if (channel.duckAmount == 0) channel.duckAmount = 0.5f;
        });
        switchRow.addView(ducking);
        container.addView(switchRow, Ui.matchWidth());
        LinearLayout amountRow = Ui.horizontal(context);
        amountRow.addView(Ui.subtitle(context, context.getString(R.string.ducking_amount)), Ui.weights(1));
        SeekBar amount = Ui.seekBar(context, accent, 100);
        amount.setProgress(Math.round(channel.duckAmount * 100));
        TextView value = Ui.text(context, context.getString(R.string.duck_value, Math.round(channel.duckAmount * 100)), 13, Ui.MUTED);
        amountRow.addView(amount, Ui.weights(2));
        amountRow.addView(value);
        amount.setOnSeekBarChangeListener(change(progress -> {
            channel.duckAmount = progress / 100.0f;
            ducking.setChecked(progress > 0);
            value.setText(context.getString(R.string.duck_value, progress));
        }));
        container.addView(amountRow, Ui.matchWidth());
        return container;
    }

    private LinearLayout buildLoopRow(Context context) {
        LinearLayout row = Ui.horizontal(context);
        row.addView(Ui.subtitle(context, context.getString(R.string.loop)), Ui.weights(1));
        Switch loop = Ui.toggle(context, accent);
        loop.setChecked(channel.loop);
        loop.setOnCheckedChangeListener((buttonView, isChecked) -> {
            channel.loop = isChecked;
            callback.onRestart();
        });
        row.addView(loop);
        return row;
    }

    private LinearLayout buildEqRows(Context context) {
        LinearLayout container = Ui.vertical(context);
        eqSliders.clear();
        container.addView(Ui.subtitle(context, context.getString(R.string.eq)), Ui.matchWidth());
        container.addView(eqRow(context, context.getString(R.string.eq_low), channel.eqLow, value -> channel.eqLow = value), Ui.matchWidth());
        container.addView(eqRow(context, context.getString(R.string.eq_mid), channel.eqMid, value -> channel.eqMid = value), Ui.matchWidth());
        container.addView(eqRow(context, context.getString(R.string.eq_high), channel.eqHigh, value -> channel.eqHigh = value), Ui.matchWidth());
        Button reset = Ui.secondaryButton(context, context.getString(R.string.eq_reset));
        reset.setOnClickListener(view -> {
            channel.eqLow = 0;
            channel.eqMid = 0;
            channel.eqHigh = 0;
            for (SeekBar slider : eqSliders) slider.setProgress(12);
            callback.onRestart();
        });
        container.addView(reset, Ui.matchWidth());
        return container;
    }

    private LinearLayout eqRow(Context context, String label, float value, IntChange change) {
        LinearLayout row = Ui.horizontal(context);
        row.addView(Ui.subtitle(context, label), Ui.weights(1));
        SeekBar seekBar = Ui.seekBar(context, accent, 24);
        seekBar.setProgress(Math.round(value + 12));
        eqSliders.add(seekBar);
        row.addView(seekBar, Ui.weights(2));
        seekBar.setOnSeekBarChangeListener(change(progress -> change.changed(progress - 12)));
        return row;
    }

    private SeekBar.OnSeekBarChangeListener change(IntChange change) {
        return new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) change.changed(progress);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        };
    }
}
