package app.motobro;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class AudioProcessingTest {
    @Test
    public void delayLineDelaysByRequestedFrames() {
        DelayLine delay = new DelayLine(48000, 500);
        float[] first = delay.process(1, 0.5f, 10).clone();
        assertEquals(0, first[0], 0.0001);
        float[] last = new float[2];
        for (int i = 0; i < 480; i++) last = delay.process(0, 0, 10).clone();
        assertEquals(1, last[0], 0.0001);
        assertEquals(0.5f, last[1], 0.0001);
    }

    @Test
    public void resamplerConvertsMono44100ToStereo48000() {
        Resampler resampler = new Resampler(48000);
        float[] input = new float[441];
        for (int i = 0; i < input.length; i++) input[i] = i / 441.0f;
        float[] output = resampler.push(input, 1, 44100);
        assertNotNull(output);
        assertTrue(output.length > 0);
        assertEquals(0, output[0], 0.0001);
        assertEquals(output[0], output[1], 0.0001);
    }

    @Test
    public void equalizerDoesNotProduceNaN() {
        Biquad filter = new Biquad();
        filter.setPeaking(2200, 6, 0.9f, 48000);
        float output = filter.process(0.25f);
        assertTrue(Float.isFinite(output));
    }
}
