package app.motobro;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.graphics.drawable.GradientDrawable;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class SettingsActivity extends Activity {
    private static final int REQUEST_FILES = 202;
    private static final int REQUEST_PERMISSIONS = 203;

    private AppPreferences preferences;
    private int accent;
    private TextView playlistCount;
    private TextView playlistNames;
    private TextView microphoneStatus;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LocaleManager.attach(base));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        preferences = new AppPreferences(this);
        accent = preferences.getAccentColor();
        LinearLayout content = Ui.vertical(this);
        int padding = Ui.dp(this, 20);
        content.setPadding(padding, padding, padding, padding);
        content.setBackgroundColor(Ui.BACKGROUND);

        LinearLayout header = Ui.horizontal(this);
        Button back = Ui.secondaryButton(this, "←");
        back.setOnClickListener(view -> finish());
        header.addView(back);
        header.addView(Ui.title(this, getString(R.string.settings_title)), Ui.weights(1));
        content.addView(header, Ui.matchWidth());

        content.addView(sectionTitle(getString(R.string.language)), Ui.matchWidth());
        LinearLayout languageCard = card();
        LinearLayout languages = Ui.horizontal(this);
        Button russian = Ui.secondaryButton(this, getString(R.string.language_ru));
        russian.setOnClickListener(view -> changeLanguage("ru"));
        Button english = Ui.secondaryButton(this, getString(R.string.language_en));
        english.setOnClickListener(view -> changeLanguage("en"));
        languages.addView(russian, Ui.weights(1));
        languages.addView(english, Ui.weights(1));
        languageCard.addView(languages, Ui.matchWidth());
        content.addView(languageCard, cardParams());

        content.addView(sectionTitle(getString(R.string.accent_color)), Ui.matchWidth());
        LinearLayout colorsCard = card();
        LinearLayout colors = Ui.vertical(this);
        int[] colorValues = {0xFF8B5CF6, 0xFF14B8A6, 0xFFF97316, 0xFFEC4899};
        String[] colorNames = {getString(R.string.accent_purple), getString(R.string.accent_teal),
                getString(R.string.accent_orange), getString(R.string.accent_pink)};
        for (int i = 0; i < colorValues.length; i++) {
            if (i % 2 == 0) {
                LinearLayout row = Ui.horizontal(this);
                colors.addView(row, Ui.matchWidth());
            }
            final int color = colorValues[i];
            Button colorButton = Ui.button(this, colorNames[i], color);
            colorButton.setOnClickListener(view -> {
                preferences.setAccentColor(color);
                recreate();
            });
            LinearLayout row = (LinearLayout) colors.getChildAt(colors.getChildCount() - 1);
            row.addView(colorButton, Ui.weights(1));
        }
        colorsCard.addView(colors, Ui.matchWidth());
        content.addView(colorsCard, cardParams());

        content.addView(sectionTitle(getString(R.string.microphone_access)), Ui.matchWidth());
        LinearLayout microphoneCard = card();
        microphoneStatus = Ui.subtitle(this, "");
        microphoneCard.addView(microphoneStatus, Ui.matchWidth());
        microphoneCard.addView(Ui.subtitle(this, getString(R.string.microphone_access_text)), Ui.matchWidth());
        Button grant = Ui.button(this, getString(R.string.grant_permission), accent);
        grant.setOnClickListener(view -> requestPermissions());
        microphoneCard.addView(grant, Ui.matchWidth());
        content.addView(microphoneCard, cardParams());

        content.addView(sectionTitle(getString(R.string.playlist)), Ui.matchWidth());
        LinearLayout playlistCard = card();
        playlistCount = Ui.title(this, "");
        playlistCount.setTextSize(18);
        playlistCard.addView(playlistCount, Ui.matchWidth());
        playlistNames = Ui.subtitle(this, "");
        playlistCard.addView(playlistNames, Ui.matchWidth());
        playlistCard.addView(Ui.subtitle(this, getString(R.string.playlist_help)), Ui.matchWidth());
        LinearLayout playlistButtons = Ui.horizontal(this);
        Button addFiles = Ui.button(this, getString(R.string.playlist_add), accent);
        addFiles.setOnClickListener(view -> openFilePicker());
        Button clear = Ui.secondaryButton(this, getString(R.string.playlist_clear));
        clear.setOnClickListener(view -> {
            preferences.setPlaylist(new ArrayList<>());
            refreshPlaylist();
        });
        playlistButtons.addView(addFiles, Ui.weights(1));
        playlistButtons.addView(clear, Ui.weights(1));
        playlistCard.addView(playlistButtons, Ui.matchWidth());
        content.addView(playlistCard, cardParams());

        content.addView(sectionTitle(getString(R.string.mini_instruction_title)), Ui.matchWidth());
        LinearLayout instructionCard = card();
        instructionCard.addView(Ui.subtitle(this, getString(R.string.mini_instruction)), Ui.matchWidth());
        content.addView(instructionCard, cardParams());

        content.addView(sectionTitle(getString(R.string.about)), Ui.matchWidth());
        LinearLayout aboutCard = card();
        aboutCard.addView(Ui.subtitle(this, getString(R.string.version, versionName())), Ui.matchWidth());
        aboutCard.addView(Ui.subtitle(this, getString(R.string.limitations_title)), Ui.matchWidth());
        aboutCard.addView(Ui.subtitle(this, getString(R.string.limitations_text)), Ui.matchWidth());
        content.addView(aboutCard, cardParams());

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(content, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);
        refreshPlaylist();
        refreshMicrophoneStatus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (microphoneStatus != null) refreshMicrophoneStatus();
    }

    private void changeLanguage(String language) {
        preferences.setLanguage(language);
        recreate();
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException exception) {
            return "0.2.1";
        }
    }

    private void requestPermissions() {
        List<String> permissions = new ArrayList<>();
        permissions.add(Manifest.permission.RECORD_AUDIO);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) permissions.add(Manifest.permission.POST_NOTIFICATIONS);
        requestPermissions(permissions.toArray(new String[0]), REQUEST_PERMISSIONS);
    }

    private void refreshMicrophoneStatus() {
        boolean granted = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
        microphoneStatus.setText(granted ? R.string.permission_granted : R.string.mic_permission_required);
    }

    private void openFilePicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("audio/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(intent, REQUEST_FILES);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_FILES || resultCode != RESULT_OK || data == null) return;
        List<String> uris = new ArrayList<>(preferences.getPlaylist());
        if (data.getClipData() != null) {
            for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                Uri uri = data.getClipData().getItemAt(i).getUri();
                takePersistablePermission(uri);
                if (!uris.contains(uri.toString())) uris.add(uri.toString());
            }
        } else if (data.getData() != null) {
            Uri uri = data.getData();
            takePersistablePermission(uri);
            if (!uris.contains(uri.toString())) uris.add(uri.toString());
        }
        preferences.setPlaylist(uris);
        refreshPlaylist();
    }

    private void takePersistablePermission(Uri uri) {
        try {
            getContentResolver().takePersistableUriPermission(uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException ignored) {
        }
    }

    private void refreshPlaylist() {
        List<String> uris = preferences.getPlaylist();
        playlistCount.setText(getString(R.string.playlist_count, uris.size()));
        if (uris.isEmpty()) {
            playlistNames.setText(R.string.playlist_empty);
        } else {
            StringBuilder names = new StringBuilder();
            for (String uri : uris) {
                if (names.length() > 0) names.append('\n');
                names.append(Uri.parse(uri).getLastPathSegment());
            }
            playlistNames.setText(names.toString());
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_PERMISSIONS) {
            refreshMicrophoneStatus();
            Toast.makeText(this, checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    ? R.string.permission_granted : R.string.permission_denied, Toast.LENGTH_SHORT).show();
        }
    }

    private TextView sectionTitle(String value) {
        TextView title = Ui.title(this, value);
        title.setTextSize(18);
        title.setPadding(0, Ui.dp(this, 20), 0, Ui.dp(this, 8));
        return title;
    }

    private LinearLayout card() {
        LinearLayout card = Ui.vertical(this);
        int padding = Ui.dp(this, 16);
        card.setPadding(padding, padding, padding, padding);
        card.setBackground(Ui.rounded(Ui.CARD, 20, this));
        GradientDrawable divider = Ui.rounded(Ui.CARD_LIGHT, 0, this);
        divider.setSize(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 1));
        card.setDividerDrawable(divider);
        card.setShowDividers(LinearLayout.SHOW_DIVIDER_MIDDLE);
        card.setDividerPadding(Ui.dp(this, 8));
        return card;
    }

    private LinearLayout.LayoutParams cardParams() {
        LinearLayout.LayoutParams params = Ui.matchWidth();
        params.bottomMargin = Ui.dp(this, 12);
        return params;
    }
}
