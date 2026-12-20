package app.motobro;

import java.util.ArrayList;
import java.util.Arrays;

final class Resampler {
    private final int outputRate;
    private final ArrayList<Frame> frames = new ArrayList<>();
    private double cursor;

    Resampler(int outputRate) {
        this.outputRate = outputRate;
    }

    float[] push(float[] pcm, int channels, int inputRate) {
        if (pcm.length == 0) return null;
        int count = pcm.length / Math.max(1, channels);
        for (int i = 0; i < count; i++) {
            float left = pcm[i * channels];
            float right = channels > 1 ? pcm[i * channels + 1] : left;
            frames.add(new Frame(left, right));
        }
        if (frames.size() < 2) return null;
        double step = (double) inputRate / outputRate;
        int maximum = Math.max(0, (int) Math.floor((frames.size() - 1 - cursor) / step) + 1);
        float[] output = new float[maximum * 2];
        int written = 0;
        while (cursor + 1 < frames.size()) {
            int index = (int) cursor;
            float fraction = (float) (cursor - index);
            Frame first = frames.get(index);
            Frame second = frames.get(index + 1);
            output[written++] = first.left + (second.left - first.left) * fraction;
            output[written++] = first.right + (second.right - first.right) * fraction;
            cursor += step;
        }
        int drop = (int) Math.floor(cursor);
        if (drop > 0) {
            frames.subList(0, Math.min(drop, frames.size())).clear();
            cursor -= drop;
        }
        return written == 0 ? null : Arrays.copyOf(output, written);
    }

    private static class Frame {
        final float left;
        final float right;

        Frame(float left, float right) {
            this.left = left;
            this.right = right;
        }
    }
}
