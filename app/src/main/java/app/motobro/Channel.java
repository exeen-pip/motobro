package app.motobro;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.UUID;

public class Channel {
    public enum Type { FILE, MICROPHONE }

    public final String id;
    public String name;
    public Type type;
    public String uri;
    public float volume = Dsp.dbToGain(-6);
    public float volumeDb = -6;
    public boolean enabled = true;
    public int delayMs;
    public float pan;
    public float duckAmount;
    public float threshold = 0.015f;
    public float eqLow;
    public float eqMid;
    public float eqHigh;
    public boolean loop = true;
    public int inputDeviceId = -1;
    public transient float level;
    public transient boolean active = true;

    public Channel(Type type, String name) {
        this.id = UUID.randomUUID().toString();
        this.type = type;
        this.name = name;
    }

    public static Channel file(String name, String uri) {
        Channel channel = new Channel(Type.FILE, name);
        channel.uri = uri;
        return channel;
    }

    public static Channel microphone(String name) {
        return new Channel(Type.MICROPHONE, name);
    }

    public float gain() {
        return Dsp.dbToGain(volumeDb);
    }

    public void setVolumeDb(float db) {
        volumeDb = Math.max(-60, Math.min(6, db));
        volume = gain();
    }

    public void setLegacyVolume(float linear) {
        setVolumeDb(linear > 0 ? (float) (20 * Math.log10(linear)) : -60);
    }

    public JSONObject toJson() throws JSONException {
        JSONObject json = new JSONObject();
        json.put("id", id);
        json.put("name", name);
        json.put("type", type.name());
        json.put("uri", uri == null ? JSONObject.NULL : uri);
        json.put("volume", volume);
        json.put("volumeDb", volumeDb);
        json.put("enabled", enabled);
        json.put("delayMs", delayMs);
        json.put("pan", pan);
        json.put("duckAmount", duckAmount);
        json.put("threshold", threshold);
        json.put("eqLow", eqLow);
        json.put("eqMid", eqMid);
        json.put("eqHigh", eqHigh);
        json.put("loop", loop);
        json.put("inputDeviceId", inputDeviceId);
        return json;
    }

    public static Channel fromJson(JSONObject json) throws JSONException {
        Channel channel = new Channel(Type.valueOf(json.getString("type")), json.getString("name"));
        channel.uri = json.isNull("uri") ? null : json.getString("uri");
        if (json.has("volumeDb")) {
            channel.setVolumeDb((float) json.getDouble("volumeDb"));
        } else {
            channel.setLegacyVolume((float) json.optDouble("volume", 0.5));
        }
        channel.enabled = json.optBoolean("enabled", true);
        channel.delayMs = json.optInt("delayMs", 0);
        channel.pan = (float) json.optDouble("pan", 0);
        channel.duckAmount = (float) json.optDouble("duckAmount", 0);
        channel.threshold = (float) json.optDouble("threshold", 0.015);
        channel.eqLow = (float) json.optDouble("eqLow", 0);
        channel.eqMid = (float) json.optDouble("eqMid", 0);
        channel.eqHigh = (float) json.optDouble("eqHigh", 0);
        channel.loop = json.optBoolean("loop", true);
        channel.inputDeviceId = json.optInt("inputDeviceId", -1);
        return channel;
    }
}
