package app.motobro;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MainActivity extends Activity {
    private static final int REQUEST_FILES = 201;
    private static final int REQUEST_PERMISSIONS = 200;

    private final List<Channel> channels = new ArrayList<>();
    private final Map<String, ChannelCard> cards = new HashMap<>();
    private AppPreferences preferences;
    private PresetStore presetStore;
    private int accent;
    private LinearLayout channelsContainer;
    private TextView emptyText;
    private TextView statusText;
    private TextView outputText;
    private MixerVisualView visual;
    private Button startButton;
    private MixerService service;
    private boolean bound;
    private boolean pendingStart;
    private String pendingMicrophoneName;
    private long lastError;

    private final ServiceConnection connection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            service = ((MixerService.LocalBinder) binder).getService();
            bound = true;
            if (!service.isRunning()) {
                service.setChannels(channels);
            } else if (channels.isEmpty() && !service.getChannels().isEmpty()) {
                channels.addAll(service.getChannels());
                rebuildChannels();
            }
            service.getEngine().setListener(engineListener);
            refreshDevices();
            updateState(service.isRunning());
            if (pendingStart) {
                pendingStart = false;
                startService();
            }
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            bound = false;
            service = null;
        }
    };

    private final AudioEngine.Listener engineListener = new AudioEngine.Listener() {
        @Override
        public void onLevels(List<Channel> updated) {
            runOnUiThread(() -> {
                for (Channel channel : updated) {
                    ChannelCard card = cards.get(channel.id);
                    if (card != null) card.setLevel(channel.level);
                }
                visual.setLevels(updated);
            });
        }

        @Override
        public void onError(String message) {
            long now = System.currentTimeMillis();
            if (now - lastError < 3000) return;
            lastError = now;
            runOnUiThread(() -> Toast.makeText(MainActivity.this,
                    getString(R.string.audio_error) + ": " + message, Toast.LENGTH_LONG).show());
        }

        @Override
        public void onStateChanged(boolean running) {
            runOnUiThread(() -> updateState(running));
        }
    };

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleManager.attach(base));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        preferences = new AppPreferences(this);
        presetStore = new PresetStore(this);
        accent = preferences.getAccentColor();
        buildInterface();
    }

    @Override
    protected void onStart() {
        super.onStart();
        bindService(new Intent(this, MixerService.class), connection, Context.BIND_AUTO_CREATE);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshDevices();
    }

    @Override
    protected void onStop() {
        if (bound) {
            if (service != null && service.getEngine() != null) service.getEngine().setListener(null);
            unbindService(connection);
            bound = false;
            service = null;
        }
        super.onStop();
    }

    private void buildInterface() {
        LinearLayout root = Ui.vertical(this);
        int padding = Ui.dp(this, 16);
        root.setPadding(padding, padding, padding, padding);
        root.setBackgroundColor(Ui.BACKGROUND);

        LinearLayout header = Ui.horizontal(this);
        LinearLayout titles = Ui.vertical(this);
        titles.addView(Ui.title(this, getString(R.string.app_name)), Ui.matchWidth());
        titles.addView(Ui.subtitle(this, getString(R.string.app_tagline)), Ui.matchWidth());
        header.addView(titles, Ui.weights(1));
        Button settings = Ui.secondaryButton(this, getString(R.string.settings));
        settings.setOnClickListener(view -> startActivity(new Intent(this, SettingsActivity.class)));
        header.addView(settings);
        root.addView(header, Ui.matchWidth());

        visual = new MixerVisualView(this);
        visual.setAccent(accent);
        LinearLayout.LayoutParams visualParams = Ui.matchWidth();
        visualParams.height = Ui.dp(this, 104);
        visualParams.topMargin = Ui.dp(this, 16);
        visualParams.bottomMargin = Ui.dp(this, 12);
        visual.setBackground(Ui.rounded(Ui.CARD, 20, this));
        root.addView(visual, visualParams);

        LinearLayout statusRow = Ui.horizontal(this);
        statusText = Ui.subtitle(this, getString(R.string.status_stopped));
        statusRow.addView(statusText, Ui.weights(1));
        startButton = Ui.button(this, getString(R.string.start), accent);
        startButton.setOnClickListener(view -> toggleMixing());
        statusRow.addView(startButton);
        root.addView(statusRow, Ui.matchWidth());

        outputText = Ui.subtitle(this, getString(R.string.output_auto));
        outputText.setOnClickListener(view -> showInfo(getString(R.string.output), getString(R.string.unsupported_routing)));
        LinearLayout.LayoutParams outputParams = Ui.matchWidth();
        outputParams.topMargin = Ui.dp(this, 8);
        outputParams.bottomMargin = Ui.dp(this, 8);
        root.addView(outputText, outputParams);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout scrollContent = Ui.vertical(this);
        emptyText = Ui.subtitle(this, getString(R.string.no_channels) + "\n" + getString(R.string.add_first_channel));
        emptyText.setGravity(android.view.Gravity.CENTER);
        emptyText.setPadding(0, Ui.dp(this, 48), 0, Ui.dp(this, 24));
        scrollContent.addView(emptyText, Ui.matchWidth());
        channelsContainer = Ui.vertical(this);
        scrollContent.addView(channelsContainer, Ui.matchWidth());
        scroll.addView(scrollContent, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1);
        root.addView(scroll, scrollParams);

        LinearLayout actions = Ui.horizontal(this);
        Button add = Ui.button(this, getString(R.string.add_source), accent);
        add.setOnClickListener(view -> showSourceDialog());
        Button presets = Ui.secondaryButton(this, getString(R.string.presets));
        presets.setOnClickListener(view -> showPresets());
        Button playlist = Ui.secondaryButton(this, getString(R.string.playlist));
        playlist.setOnClickListener(view -> addPlaylist());
        actions.addView(add, Ui.weights(1.3f));
        actions.addView(presets, Ui.weights(1));
        actions.addView(playlist, Ui.weights(1));
        LinearLayout.LayoutParams actionsParams = Ui.matchWidth();
        actionsParams.topMargin = Ui.dp(this, 12);
        root.addView(actions, actionsParams);
        TextView backgroundNote = Ui.subtitle(this, getString(R.string.background_note));
        LinearLayout.LayoutParams noteParams = Ui.matchWidth();
        noteParams.topMargin = Ui.dp(this, 8);
        root.addView(backgroundNote, noteParams);
        setContentView(root);
        rebuildChannels();
    }

    private void showSourceDialog() {
        String[] items = {getString(R.string.source_files), getString(R.string.source_phone_mic),
                getString(R.string.source_ambience), getString(R.string.source_external_mic),
                getString(R.string.source_other_apps), getString(R.string.source_second_phone)};
        new AlertDialog.Builder(this)
                .setTitle(R.string.source_title)
                .setItems(items, (dialog, which) -> {
                    switch (which) {
                        case 0:
                            openFilePicker();
                            break;
                        case 1:
                            addMicrophone(getString(R.string.channel_mic));
                            break;
                        case 2:
                            addMicrophone(getString(R.string.channel_ambience));
                            break;
                        case 3:
                            new AlertDialog.Builder(this)
                                    .setTitle(R.string.source_external_mic)
                                    .setMessage(R.string.source_external_mic_text)
                                    .setPositiveButton(R.string.add, (dialogInterface, result) ->
                                            addMicrophone(getString(R.string.source_external_mic)))
                                    .setNegativeButton(R.string.cancel, null)
                                    .show();
                            break;
                        case 4:
                            showInfo(getString(R.string.source_other_apps), getString(R.string.unsupported_other_apps));
                            break;
                        case 5:
                            showInfo(getString(R.string.source_second_phone), getString(R.string.unsupported_second_phone));
                            break;
                    }
                })
                .show();
    }

    private void openFilePicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("audio/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(intent, REQUEST_FILES);
    }

    private void addMicrophone(String name) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            pendingMicrophoneName = name;
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_PERMISSIONS);
            return;
        }
        channels.add(Channel.microphone(name));
        rebuildChannels();
        syncService();
        Toast.makeText(this, R.string.channel_added, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_FILES || resultCode != RESULT_OK || data == null) return;
        List<Channel> added = new ArrayList<>();
        if (data.getClipData() != null) {
            for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                added.add(fileChannel(data.getClipData().getItemAt(i).getUri()));
            }
        } else if (data.getData() != null) {
            added.add(fileChannel(data.getData()));
        }
        if (!added.isEmpty()) {
            channels.addAll(added);
            rebuildChannels();
            syncService();
            Toast.makeText(this, R.string.channel_added, Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, R.string.file_picker_error, Toast.LENGTH_SHORT).show();
        }
    }

    private Channel fileChannel(Uri uri) {
        try {
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException ignored) {
        }
        String segment = uri.getLastPathSegment();
        String name = segment == null ? getString(R.string.channel_file) : segment;
        return Channel.file(name, uri.toString());
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQUEST_PERMISSIONS) return;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            if (pendingMicrophoneName != null) {
                String name = pendingMicrophoneName;
                pendingMicrophoneName = null;
                addMicrophone(name);
            }
            Toast.makeText(this, R.string.permission_granted, Toast.LENGTH_SHORT).show();
        } else {
            pendingMicrophoneName = null;
            Toast.makeText(this, R.string.permission_denied, Toast.LENGTH_SHORT).show();
        }
    }

    private void rebuildChannels() {
        channelsContainer.removeAllViews();
        cards.clear();
        emptyText.setVisibility(channels.isEmpty() ? TextView.VISIBLE : TextView.GONE);
        for (Channel channel : channels) {
            ChannelCard card = new ChannelCard(this, channel, accent, new ChannelCard.Callback() {
                @Override
                public void onRemove(Channel removed) {
                    channels.remove(removed);
                    rebuildChannels();
                    syncService();
                    Toast.makeText(MainActivity.this, R.string.channel_removed, Toast.LENGTH_SHORT).show();
                }

                @Override
                public void onRestart() {
                    syncService();
                }
            });
            cards.put(channel.id, card);
            channelsContainer.addView(card, Ui.matchWidth());
        }
    }

    private void syncService() {
        if (bound && service != null) service.setChannels(channels);
    }

    private void toggleMixing() {
        if (!bound || service == null) {
            pendingStart = true;
            bindService(new Intent(this, MixerService.class), connection, Context.BIND_AUTO_CREATE);
            return;
        }
        if (service.isRunning()) {
            service.stopMixing();
            updateState(false);
        } else {
            startService();
        }
    }

    private void startService() {
        if (bound && service != null) service.setChannels(channels);
        pendingStart = false;
        startForegroundService(new Intent(this, MixerService.class));
    }

    private void updateState(boolean running) {
        if (startButton == null) return;
        startButton.setText(running ? R.string.stop : R.string.start);
        statusText.setText(running ? R.string.status_running : R.string.status_stopped);
        visual.setRunning(running);
    }

    private void refreshDevices() {
        if (service == null) return;
        StringBuilder value = new StringBuilder(getString(R.string.output_auto));
        appendDevices(value, service.getOutputDevices());
        value.append('\n').append(getString(R.string.microphone_access));
        appendDevices(value, service.getInputDevices());
        outputText.setText(value.toString());
    }

    private void appendDevices(StringBuilder value, List<String> devices) {
        if (devices.isEmpty()) {
            value.append('\n').append(getString(R.string.no_devices));
            return;
        }
        for (String device : devices) value.append('\n').append(device);
    }

    private void showPresets() {
        List<PresetStore.Preset> presets = presetStore.list();
        List<String> items = new ArrayList<>();
        items.add(getString(R.string.save_preset));
        for (PresetStore.Preset preset : presets) {
            items.add(preset.name + " · " + getString(preset.builtIn ? R.string.preset_builtin : R.string.preset_user));
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.presets)
                .setItems(items.toArray(new String[0]), (dialog, which) -> {
                    if (which == 0) {
                        showSavePreset();
                    } else {
                        PresetStore.Preset preset = presets.get(which - 1);
                        try {
                            channels.clear();
                            channels.addAll(preset.builtIn ? preset.channels : presetStore.load(preset.name));
                            rebuildChannels();
                            syncService();
                        } catch (Exception exception) {
                            Toast.makeText(this, R.string.preset_load_error, Toast.LENGTH_LONG).show();
                        }
                    }
                })
                .setNeutralButton(R.string.delete_preset, (dialog, which) -> showDeletePreset())
                .show();
    }

    private void showSavePreset() {
        EditText input = new EditText(this);
        input.setHint(R.string.preset_name);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setTextColor(Ui.TEXT);
        new AlertDialog.Builder(this)
                .setTitle(R.string.save_preset)
                .setView(input)
                .setPositiveButton(R.string.save, (dialog, which) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) return;
                    try {
                        presetStore.save(name, channels);
                        Toast.makeText(this, R.string.preset_saved, Toast.LENGTH_SHORT).show();
                    } catch (Exception exception) {
                        Toast.makeText(this, R.string.preset_load_error, Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showDeletePreset() {
        List<PresetStore.Preset> presets = presetStore.list();
        List<PresetStore.Preset> userPresets = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (PresetStore.Preset preset : presets) {
            if (!preset.builtIn) {
                userPresets.add(preset);
                names.add(preset.name);
            }
        }
        if (names.isEmpty()) return;
        new AlertDialog.Builder(this)
                .setTitle(R.string.delete_preset)
                .setItems(names.toArray(new String[0]), (dialog, which) -> {
                    presetStore.delete(userPresets.get(which).name);
                    showPresets();
                })
                .show();
    }

    private void addPlaylist() {
        List<String> uris = preferences.getPlaylist();
        if (uris.isEmpty()) {
            Toast.makeText(this, R.string.playlist_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        for (String uri : uris) channels.add(fileChannel(Uri.parse(uri)));
        rebuildChannels();
        syncService();
        Toast.makeText(this, R.string.playlist_added, Toast.LENGTH_SHORT).show();
    }

    private void showInfo(String title, String message) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(R.string.close, null)
                .show();
    }
}
