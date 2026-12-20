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
    public void legacyLinearVolumeIsConvertedToDb() {
        Channel channel = Channel.microphone("test");
        channel.setLegacyVolume(0.5f);
        assertEquals(-6.02, channel.volumeDb, 0.02);
        assertEquals(0.5, channel.gain(), 0.01);
    }

    @Test
    public void peakingEqHasExpectedGainAtCenterFrequency() {
        Biquad filter = new Biquad();
        filter.setPeaking(2200, 6, 0.9f, 48000);
        double inputEnergy = 0;
        double outputEnergy = 0;
        int samples = 4800;
        for (int i = 0; i < samples; i++) {
            float input = (float) (0.1 * Math.sin(2 * Math.PI * 2200 * i / 48000));
            float output = filter.process(input);
            if (i >= 1200) {
                inputEnergy += input * input;
                outputEnergy += output * output;
            }
        }
        double ratio = Math.sqrt(outputEnergy / inputEnergy);
        assertEquals(2.0, ratio, 0.15);
    }

    @Test
    public void equalizerDoesNotProduceNaN() {
        Biquad filter = new Biquad();
        filter.setPeaking(2200, 6, 0.9f, 48000);
        float output = filter.process(0.25f);
        assertTrue(Float.isFinite(output));
    }
}
