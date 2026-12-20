package app.motobro;

import android.annotation.SuppressLint;
import android.content.Context;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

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
    private final List<SeekBar> eqSliders = new ArrayList<>();
    private Button detailsButton;
    private boolean detailsVisible;

    public ChannelCard(Context context, Channel channel, int accent, Callback callback) {
        super(context);
        this.channel = channel;
        this.accent = accent;
        this.callback = callback;
        setOrientation(VERTICAL);
        setBackground(Ui.rounded(Ui.CARD, 22, context));
        int padding = Ui.dp(context, 18);
        setPadding(padding, padding, padding, padding);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cardParams.bottomMargin = Ui.dp(context, 14);
        setLayoutParams(cardParams);

        LinearLayout header = Ui.horizontal(context);
        LinearLayout names = Ui.vertical(context);
        TextView name = Ui.title(context, channel.name);
        name.setTextSize(19);
        name.setOnClickListener(view -> toggleDetails());
        names.addView(name, Ui.matchWidth());
        String type = context.getString(channel.type == Channel.Type.FILE ? R.string.channel_file : R.string.channel_mic);
        names.addView(Ui.subtitle(context, type), Ui.matchWidth());
        header.addView(names, Ui.weights(1));
        Switch enabled = Ui.toggle(context, accent);
        enabled.setChecked(channel.enabled);
        enabled.setContentDescription(context.getString(R.string.enabled));
        enabled.setOnCheckedChangeListener((buttonView, isChecked) -> channel.enabled = isChecked);
        header.addView(enabled);
        Button remove = Ui.secondaryButton(context, "×");
        remove.setContentDescription(context.getString(R.string.remove));
        remove.setOnClickListener(view -> callback.onRemove(channel));
        header.addView(remove);
        addView(header, Ui.matchWidth());

        detailsButton = Ui.secondaryButton(context, context.getString(R.string.details));
        detailsButton.setOnClickListener(view -> toggleDetails());
        LinearLayout.LayoutParams detailsButtonParams = Ui.matchWidth();
        detailsButtonParams.topMargin = Ui.dp(context, 12);
        addView(detailsButton, detailsButtonParams);

        levelBar = new LevelBarView(context);
        levelBar.setAccent(accent);
        LinearLayout.LayoutParams levelParams = Ui.matchWidth();
        levelParams.height = Ui.dp(context, 8);
        levelParams.topMargin = Ui.dp(context, 14);
        addView(levelBar, levelParams);

        addView(buildVolumeBlock(context), Ui.matchWidth());

        details = Ui.vertical(context);
        details.setVisibility(GONE);
        details.addView(buildDelayBlock(context), Ui.matchWidth());
        details.addView(buildPanBlock(context), Ui.matchWidth());
        if (channel.type == Channel.Type.MICROPHONE) {
            details.addView(buildThresholdBlock(context), Ui.matchWidth());
        } else {
            details.addView(buildDuckingBlock(context), Ui.matchWidth());
            details.addView(buildSwitchBlock(context, context.getString(R.string.loop), channel.loop,
                    isChecked -> {
                        channel.loop = isChecked;
                        callback.onRestart();
                    }), Ui.matchWidth());
        }
        details.addView(buildEqBlock(context), Ui.matchWidth());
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

    private LinearLayout buildVolumeBlock(Context context) {
        LinearLayout block = block(context);
        LinearLayout titleRow = Ui.horizontal(context);
        titleRow.addView(Ui.subtitle(context, context.getString(R.string.volume_db)), Ui.weights(1));
        EditText manual = Ui.number(context, formatDb(channel.volumeDb));
        manual.setHint(R.string.db_unit);
        manual.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                | InputType.TYPE_NUMBER_FLAG_SIGNED);
        LinearLayout.LayoutParams manualParams = new LinearLayout.LayoutParams(Ui.dp(context, 92), LinearLayout.LayoutParams.WRAP_CONTENT);
        titleRow.addView(manual, manualParams);
        block.addView(titleRow, Ui.matchWidth());
        SeekBar volume = Ui.seekBar(context, accent, 100);
        volume.setProgress(dbToProgress(channel.volumeDb));
        LinearLayout.LayoutParams volumeParams = Ui.matchWidth();
        volumeParams.height = Ui.dp(context, 48);
        block.addView(volume, volumeParams);
        block.addView(Ui.subtitle(context, context.getString(R.string.volume_db_hint)), Ui.matchWidth());
        volume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                channel.setVolumeDb(progress * 0.4f - 40);
                manual.setText(formatDb(channel.volumeDb));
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
        return block;
    }

    private int dbToProgress(float db) {
        return Math.max(0, Math.min(100, Math.round((db + 40) * 2.5f)));
    }

    private String formatDb(float db) {
        return String.format(Locale.US, "%.1f", db);
    }

    private void updateManualVolume(EditText manual) {
        try {
            float value = Float.parseFloat(manual.getText().toString().replace(',', '.'));
            channel.setVolumeDb(value);
        } catch (NumberFormatException ignored) {
        }
        manual.setText(formatDb(channel.volumeDb));
    }

    private LinearLayout buildDelayBlock(Context context) {
        SeekBar delay = Ui.seekBar(context, accent, 500);
        delay.setProgress(channel.delayMs);
        TextView value = Ui.text(context, context.getString(R.string.delay_value, channel.delayMs), 14, Ui.MUTED);
        delay.setOnSeekBarChangeListener(change(progress -> {
            channel.delayMs = progress;
            value.setText(context.getString(R.string.delay_value, progress));
        }));
        return sliderBlock(context, context.getString(R.string.delay_ms), value, delay);
    }

    private LinearLayout buildPanBlock(Context context) {
        SeekBar pan = Ui.seekBar(context, accent, 100);
        pan.setProgress(Math.round((channel.pan + 1) * 50));
        TextView value = Ui.text(context, panText(channel.pan), 14, Ui.MUTED);
        pan.setOnSeekBarChangeListener(change(progress -> {
            channel.pan = progress / 50.0f - 1;
            value.setText(panText(channel.pan));
        }));
        return sliderBlock(context, context.getString(R.string.pan), value, pan);
    }

    private String panText(float pan) {
        int left = Math.round((1 - pan) * 50);
        int right = Math.round((1 + pan) * 50);
        return getContext().getString(R.string.pan_value, left, right);
    }

    private LinearLayout buildThresholdBlock(Context context) {
        SeekBar threshold = Ui.seekBar(context, accent, 50);
        threshold.setProgress(Math.round(channel.threshold * 100));
        TextView value = Ui.text(context, context.getString(R.string.threshold_value, Math.round(channel.threshold * 100)), 14, Ui.MUTED);
        threshold.setOnSeekBarChangeListener(change(progress -> {
            channel.threshold = progress / 100.0f;
            value.setText(context.getString(R.string.threshold_value, progress));
        }));
        LinearLayout block = sliderBlock(context, context.getString(R.string.noise_gate), value, threshold);
        block.addView(Ui.subtitle(context, context.getString(R.string.threshold)), Ui.matchWidth());
        return block;
    }

    private LinearLayout buildDuckingBlock(Context context) {
        LinearLayout block = block(context);
        block.addView(buildSwitchBlock(context, context.getString(R.string.ducking), channel.duckAmount > 0,
                isChecked -> {
                    if (!isChecked) channel.duckAmount = 0;
                    else if (channel.duckAmount == 0) channel.duckAmount = 0.5f;
                }), Ui.matchWidth());
        SeekBar amount = Ui.seekBar(context, accent, 100);
        amount.setProgress(Math.round(channel.duckAmount * 100));
        TextView value = Ui.text(context, context.getString(R.string.duck_value, Math.round(channel.duckAmount * 100)), 14, Ui.MUTED);
        amount.setOnSeekBarChangeListener(change(progress -> {
            channel.duckAmount = progress / 100.0f;
            value.setText(context.getString(R.string.duck_value, progress));
        }));
        block.addView(sliderBlock(context, context.getString(R.string.ducking_amount), value, amount), Ui.matchWidth());
        return block;
    }

    private LinearLayout buildEqBlock(Context context) {
        LinearLayout block = block(context);
        eqSliders.clear();
        block.addView(Ui.subtitle(context, context.getString(R.string.eq)), Ui.matchWidth());
        block.addView(eqRow(context, context.getString(R.string.eq_low), channel.eqLow, value -> channel.eqLow = value), Ui.matchWidth());
        block.addView(eqRow(context, context.getString(R.string.eq_mid), channel.eqMid, value -> channel.eqMid = value), Ui.matchWidth());
        block.addView(eqRow(context, context.getString(R.string.eq_high), channel.eqHigh, value -> channel.eqHigh = value), Ui.matchWidth());
        Button reset = Ui.secondaryButton(context, context.getString(R.string.eq_reset));
        reset.setOnClickListener(view -> {
            channel.eqLow = 0;
            channel.eqMid = 0;
            channel.eqHigh = 0;
            for (SeekBar slider : eqSliders) slider.setProgress(12);
            callback.onRestart();
        });
        block.addView(reset, Ui.matchWidth());
        return block;
    }

    private LinearLayout eqRow(Context context, String label, float value, IntChange change) {
        SeekBar seekBar = Ui.seekBar(context, accent, 24);
        seekBar.setProgress(Math.round(value + 12));
        eqSliders.add(seekBar);
        TextView valueLabel = Ui.text(context, String.format(Locale.US, "%+.0f dB", value), 14, Ui.MUTED);
        seekBar.setOnSeekBarChangeListener(change(progress -> {
            int db = progress - 12;
            change.changed(db);
            valueLabel.setText(String.format(Locale.US, "%+.0f dB", db));
        }));
        return sliderBlock(context, label, valueLabel, seekBar);
    }

    private LinearLayout buildSwitchBlock(Context context, String label, boolean checked, BoolChange change) {
        LinearLayout row = Ui.horizontal(context);
        row.setPadding(0, Ui.dp(context, 8), 0, Ui.dp(context, 8));
        row.addView(Ui.subtitle(context, label), Ui.weights(1));
        Switch toggle = Ui.toggle(context, accent);
        toggle.setChecked(checked);
        toggle.setOnCheckedChangeListener((buttonView, isChecked) -> change.changed(isChecked));
        row.addView(toggle);
        return row;
    }

    private interface BoolChange {
        void changed(boolean value);
    }

    private LinearLayout sliderBlock(Context context, String label, TextView value, SeekBar slider) {
        LinearLayout block = block(context);
        LinearLayout titleRow = Ui.horizontal(context);
        titleRow.addView(Ui.subtitle(context, label), Ui.weights(1));
        value.setGravity(Gravity.END);
        titleRow.addView(value);
        block.addView(titleRow, Ui.matchWidth());
        LinearLayout.LayoutParams sliderParams = Ui.matchWidth();
        sliderParams.height = Ui.dp(context, 48);
        block.addView(slider, sliderParams);
        return block;
    }

    private LinearLayout block(Context context) {
        LinearLayout block = Ui.vertical(context);
        block.setPadding(0, Ui.dp(context, 12), 0, Ui.dp(context, 12));
        return block;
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
