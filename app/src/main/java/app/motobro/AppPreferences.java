package app.motobro;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.List;

public class AppPreferences {
    private static final String PREFS = "motobro_preferences";
    private static final String KEY_LANGUAGE = "language";
    private static final String KEY_ACCENT = "accent";
    private static final String KEY_PLAYLIST = "playlist";

    private final SharedPreferences preferences;

    public AppPreferences(Context context) {
        preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public String getLanguage() {
        return preferences.getString(KEY_LANGUAGE, "ru");
    }

    public void setLanguage(String language) {
        preferences.edit().putString(KEY_LANGUAGE, language).apply();
    }

    public int getAccentColor() {
        return preferences.getInt(KEY_ACCENT, 0xFF8B5CF6);
    }

    public void setAccentColor(int color) {
        preferences.edit().putInt(KEY_ACCENT, color).apply();
    }

    public List<String> getPlaylist() {
        List<String> result = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(preferences.getString(KEY_PLAYLIST, "[]"));
            for (int i = 0; i < array.length(); i++) result.add(array.getString(i));
        } catch (JSONException ignored) {
        }
        return result;
    }

    public void setPlaylist(List<String> uris) {
        JSONArray array = new JSONArray();
        for (String uri : uris) array.put(uri);
        preferences.edit().putString(KEY_PLAYLIST, array.toString()).apply();
    }
}
