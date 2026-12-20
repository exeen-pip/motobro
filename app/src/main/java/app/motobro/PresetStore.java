package app.motobro;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class PresetStore {
    private static final String PREFS = "motobro_presets";
    private static final String KEY_PRESETS = "presets";

    public static class Preset {
        public final String name;
        public final List<Channel> channels;
        public final boolean builtIn;

        Preset(String name, List<Channel> channels, boolean builtIn) {
            this.name = name;
            this.channels = channels;
            this.builtIn = builtIn;
        }
    }

    private final Context context;
    private final SharedPreferences preferences;

    public PresetStore(Context context) {
        this.context = context.getApplicationContext();
        preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public List<Preset> list() {
        List<Preset> result = builtIns();
        try {
            JSONObject object = new JSONObject(preferences.getString(KEY_PRESETS, "{}"));
            Iterator<String> keys = object.keys();
            while (keys.hasNext()) {
                String name = keys.next();
                result.add(new Preset(name, readChannels(object.getJSONArray(name)), false));
            }
        } catch (JSONException ignored) {
        }
        return result;
    }

    public List<Channel> load(String name) throws JSONException {
        JSONObject object = new JSONObject(preferences.getString(KEY_PRESETS, "{}"));
        return readChannels(object.getJSONArray(name));
    }

    public void save(String name, List<Channel> channels) throws JSONException {
        JSONObject object = new JSONObject(preferences.getString(KEY_PRESETS, "{}"));
        JSONArray array = new JSONArray();
        for (Channel channel : channels) array.put(channel.toJson());
        object.put(name, array);
        preferences.edit().putString(KEY_PRESETS, object.toString()).apply();
    }

    public void delete(String name) {
        try {
            JSONObject object = new JSONObject(preferences.getString(KEY_PRESETS, "{}"));
            object.remove(name);
            preferences.edit().putString(KEY_PRESETS, object.toString()).apply();
        } catch (JSONException ignored) {
        }
    }

    private List<Channel> readChannels(JSONArray array) throws JSONException {
        List<Channel> result = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) result.add(Channel.fromJson(array.getJSONObject(i)));
        return result;
    }

    private List<Preset> builtIns() {
        List<Preset> result = new ArrayList<>();
        Channel voice = Channel.microphone(context.getString(R.string.preset_voice_channel));
        voice.setVolumeDb(-3);
        voice.threshold = 0.01f;
        List<Channel> voiceChannels = new ArrayList<>();
        voiceChannels.add(voice);
        result.add(new Preset(context.getString(R.string.preset_voice), voiceChannels, true));

        Channel ambience = Channel.microphone(context.getString(R.string.preset_ambience_channel));
        ambience.setVolumeDb(-12);
        ambience.threshold = 0.005f;
        ambience.eqHigh = -3;
        List<Channel> ambienceChannels = new ArrayList<>();
        ambienceChannels.add(ambience);
        result.add(new Preset(context.getString(R.string.preset_ambience), ambienceChannels, true));

        Channel whisper = Channel.microphone(context.getString(R.string.preset_whisper_channel));
        whisper.setVolumeDb(0);
        whisper.threshold = 0.08f;
        whisper.eqMid = 3;
        whisper.eqHigh = -2;
        List<Channel> whisperChannels = new ArrayList<>();
        whisperChannels.add(whisper);
        result.add(new Preset(context.getString(R.string.preset_whisper), whisperChannels, true));
        return result;
    }
}
