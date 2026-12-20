package app.motobro;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class DspTest {
    @Test
    public void rmsOfSilenceIsZero() {
        assertEquals(0, Dsp.rms(new float[32]), 0.0001);
    }

    @Test
    public void panIsCenteredByDefault() {
        assertEquals(1, Dsp.leftPan(0), 0.0001);
        assertEquals(1, Dsp.rightPan(0), 0.0001);
    }

    @Test
    public void panAttenuatesOppositeSide() {
        assertEquals(0, Dsp.leftPan(1), 0.0001);
        assertEquals(1, Dsp.rightPan(1), 0.0001);
        assertEquals(0, Dsp.rightPan(-1), 0.0001);
    }

    @Test
    public void negativeSixDbIsApproximatelyHalfGain() {
        assertEquals(0.5, Dsp.dbToGain(-6), 0.01);
    }

    @Test
    public void clippingIsBounded() {
        assertEquals(1, Dsp.clip(4), 0.0001);
        assertEquals(-1, Dsp.clip(-4), 0.0001);
    }
}
