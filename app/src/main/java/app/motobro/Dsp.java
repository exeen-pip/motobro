package app.motobro;

public final class Dsp {
    private Dsp() {
    }

    public static float rms(float[] samples) {
        if (samples.length == 0) return 0;
        double sum = 0;
        for (float sample : samples) sum += sample * sample;
        return (float) Math.sqrt(sum / samples.length);
    }

    public static float clip(float sample) {
        if (sample > 1) return 1;
        if (sample < -1) return -1;
        return sample;
    }

    public static float smooth(float current, float target, float coefficient) {
        return current + (target - current) * coefficient;
    }

    public static float dbToGain(float db) {
        return (float) Math.pow(10, db / 20.0);
    }

    public static float leftPan(float pan) {
        return pan <= 0 ? 1 : Math.max(0, 1 - pan);
    }

    public static float rightPan(float pan) {
        return pan >= 0 ? 1 : Math.max(0, 1 + pan);
    }
}
