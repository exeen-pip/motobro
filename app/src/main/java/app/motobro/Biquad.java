package app.motobro;

public class Biquad {
    private float b0 = 1;
    private float b1;
    private float b2;
    private float a1;
    private float a2;
    private float z1;
    private float z2;

    public void setPeaking(float frequency, float gainDb, float q, float sampleRate) {
        float a = (float) Math.pow(10, gainDb / 40.0);
        float omega = (float) (2 * Math.PI * frequency / sampleRate);
        float sin = (float) Math.sin(omega);
        float cos = (float) Math.cos(omega);
        float alpha = sin / (2 * q);
        float a0 = 1 + alpha / a;
        b0 = (1 + alpha * a) / a0;
        b1 = -2 * cos / a0;
        b2 = (1 - alpha * a) / a0;
        a1 = -2 * cos / a0;
        a2 = (1 - alpha / a) / a0;
        z1 = 0;
        z2 = 0;
    }

    public float process(float input) {
        float output = b0 * input + z1;
        z1 = b1 * input - a1 * output + z2;
        z2 = b2 * input - a2 * output;
        return output;
    }
}
