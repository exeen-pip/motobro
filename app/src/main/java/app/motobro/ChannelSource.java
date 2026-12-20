package app.motobro;

public interface ChannelSource {
    void start();
    int read(float[] left, float[] right, int frames);
    void stop();
    String getError();
}
