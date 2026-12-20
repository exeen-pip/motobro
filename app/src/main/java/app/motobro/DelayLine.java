package app.motobro;

public class DelayLine {
    private final float[] left;
    private final float[] right;
    private final int size;
    private final int sampleRate;
    private int index;
    private final float[] output = new float[2];

    public DelayLine(int sampleRate, int maxDelayMs) {
        this.sampleRate = sampleRate;
        size = sampleRate * maxDelayMs / 1000 + 2;
        left = new float[size];
        right = new float[size];
    }

    public float[] process(float inputLeft, float inputRight, int delayMs) {
        int delayFrames = Math.max(0, Math.min(delayMs, (size - 2) * 1000 / sampleRate)) * sampleRate / 1000;
        if (delayFrames == 0) {
            output[0] = inputLeft;
            output[1] = inputRight;
        } else {
            int read = (index - delayFrames + size) % size;
            output[0] = left[read];
            output[1] = right[read];
        }
        left[index] = inputLeft;
        right[index] = inputRight;
        index = (index + 1) % size;
        return output;
    }
}
