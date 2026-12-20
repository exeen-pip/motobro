package app.motobro;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.net.Uri;
import android.os.Build;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public class AudioEngine {
    public static final int SAMPLE_RATE = 48000;
    public static final int FRAMES = 480;

    public interface Listener {
        void onLevels(List<Channel> channels);
        void onError(String message);
        void onStateChanged(boolean running);
    }

    private final Context context;
    private final List<Channel> channels = new CopyOnWriteArrayList<>();
    private final Map<String, ChannelSource> sources = new ConcurrentHashMap<>();
    private final Map<String, ChannelDsp> processors = new ConcurrentHashMap<>();
    private volatile boolean running;
    private volatile Listener listener;
    private AudioTrack output;
    private Thread thread;
    private long lastLevelUpdate;
    private long lastErrorUpdate;

    public AudioEngine(Context context) {
        this.context = context.getApplicationContext();
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public boolean isRunning() {
        return running;
    }

    public synchronized void setChannels(List<Channel> newChannels) {
        boolean restart = running;
        stopInternal();
        channels.clear();
        channels.addAll(newChannels);
        if (restart) startInternal();
    }

    public List<Channel> getChannels() {
        return new ArrayList<>(channels);
    }

    public synchronized void start() {
        if (running) return;
        startInternal();
    }

    private void startInternal() {
        try {
            int minimum = AudioTrack.getMinBufferSize(SAMPLE_RATE,
                    android.media.AudioFormat.CHANNEL_OUT_STEREO,
                    android.media.AudioFormat.ENCODING_PCM_16BIT);
            output = new AudioTrack(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(), new android.media.AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(android.media.AudioFormat.CHANNEL_OUT_STEREO)
                    .setEncoding(android.media.AudioFormat.ENCODING_PCM_16BIT)
                    .build(), Math.max(minimum, FRAMES * 4 * 4), AudioTrack.MODE_STREAM,
                    AudioManager.AUDIO_SESSION_ID_GENERATE);
            if (output.getState() != AudioTrack.STATE_INITIALIZED) {
                throw new IllegalStateException("AudioTrack initialization failed");
            }
            sources.clear();
            processors.clear();
            for (Channel channel : channels) {
                ChannelSource source = createSource(channel);
                if (source == null) continue;
                source.start();
                sources.put(channel.id, source);
                processors.put(channel.id, new ChannelDsp());
            }
            running = true;
            output.play();
            thread = new Thread(this::run, "motobro-mixer");
            thread.start();
            if (listener != null) listener.onStateChanged(true);
        } catch (Exception exception) {
            running = false;
            for (ChannelSource source : sources.values()) source.stop();
            sources.clear();
            processors.clear();
            releaseOutput();
            notifyError(exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage());
        }
    }

    private ChannelSource createSource(Channel channel) {
        if (channel.type == Channel.Type.FILE) {
            if (channel.uri == null) {
                notifyError("File channel has no URI: " + channel.name);
                return null;
            }
            FileDecoder decoder = new FileDecoder(context, Uri.parse(channel.uri));
            decoder.setLoop(channel.loop);
            return decoder;
        }
        return new MicrophoneSource(context);
    }

    private void run() {
        byte[] bytes = new byte[FRAMES * 4];
        float[] mixLeft = new float[FRAMES];
        float[] mixRight = new float[FRAMES];
        while (running) {
            Arrays.fill(mixLeft, 0);
            Arrays.fill(mixRight, 0);
            float microphoneLevel = 0;
            for (Channel channel : channels) {
                ChannelDsp processor = processors.get(channel.id);
                ChannelSource source = sources.get(channel.id);
                if (processor == null || source == null) continue;
                Arrays.fill(processor.rawLeft, 0);
                Arrays.fill(processor.rawRight, 0);
                source.read(processor.rawLeft, processor.rawRight, FRAMES);
                float level = Math.max(Dsp.rms(processor.rawLeft), Dsp.rms(processor.rawRight));
                processor.rawLevel = level;
                if (channel.type == Channel.Type.MICROPHONE && channel.enabled) {
                    microphoneLevel = Math.max(microphoneLevel, level);
                }
            }
            for (Channel channel : channels) {
                ChannelDsp processor = processors.get(channel.id);
                if (processor == null || !sources.containsKey(channel.id)) continue;
                if (!channel.enabled) {
                    channel.level = 0;
                    continue;
                }
                float gate = 1;
                if (channel.type == Channel.Type.MICROPHONE) {
                    float target = processor.rawLevel >= channel.threshold ? 1 : 0;
                    processor.gate = Dsp.smooth(processor.gate, target, 0.35f);
                    gate = processor.gate;
                } else {
                    float duckTarget = 1 - channel.duckAmount * Math.min(1, microphoneLevel * 5);
                    processor.duck = Dsp.smooth(processor.duck, duckTarget, 0.08f);
                    gate = processor.duck;
                }
                processor.updateEq(channel);
                float left = processor.rawLeft.length == 0 ? 0 : processor.rawLeft[0];
                float right = processor.rawRight.length == 0 ? 0 : processor.rawRight[0];
                float channelPeak = 0;
                for (int i = 0; i < FRAMES; i++) {
                    left = processor.rawLeft[i] * gate * channel.volume * Dsp.leftPan(channel.pan);
                    right = processor.rawRight[i] * gate * channel.volume * Dsp.rightPan(channel.pan);
                    float[] delayed = processor.delay.process(left, right, channel.delayMs);
                    left = processor.eq[0].process(delayed[0]);
                    right = processor.eq[1].process(delayed[1]);
                    left = processor.eq[2].process(left);
                    right = processor.eq[3].process(right);
                    left = processor.eq[4].process(left);
                    right = processor.eq[5].process(right);
                    mixLeft[i] += left;
                    mixRight[i] += right;
                    channelPeak = Math.max(channelPeak, Math.max(Math.abs(left), Math.abs(right)));
                }
                channel.level = channelPeak;
            }
            ByteBuffer buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
            for (int i = 0; i < FRAMES; i++) {
                buffer.putShort((short) (Dsp.clip(mixLeft[i]) * Short.MAX_VALUE));
                buffer.putShort((short) (Dsp.clip(mixRight[i]) * Short.MAX_VALUE));
            }
            if (output != null) output.write(bytes, 0, bytes.length);
            long now = System.currentTimeMillis();
            if (now - lastLevelUpdate > 80) {
                lastLevelUpdate = now;
                if (listener != null) listener.onLevels(getChannels());
            }
            if (now - lastErrorUpdate > 1000) {
                lastErrorUpdate = now;
                for (ChannelSource source : sources.values()) {
                    if (source.getError() != null) notifyError(source.getError());
                }
            }
        }
    }

    public synchronized void stop() {
        stopInternal();
        if (listener != null) listener.onStateChanged(false);
    }

    private void stopInternal() {
        running = false;
        if (thread != null) {
            thread.interrupt();
            try {
                thread.join(150);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
            thread = null;
        }
        for (ChannelSource source : sources.values()) source.stop();
        sources.clear();
        processors.clear();
        releaseOutput();
    }

    private void releaseOutput() {
        if (output != null) {
            try {
                output.stop();
            } catch (Exception ignored) {
            }
            output.release();
            output = null;
        }
    }

    private void notifyError(String message) {
        if (listener != null && message != null) listener.onError(message);
    }

    public List<String> getOutputDevices() {
        return deviceNames(AudioManager.GET_DEVICES_OUTPUTS);
    }

    public List<String> getInputDevices() {
        return deviceNames(AudioManager.GET_DEVICES_INPUTS);
    }

    private List<String> deviceNames(int type) {
        List<String> result = new ArrayList<>();
        AudioManager manager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (manager == null) return result;
        for (AudioDeviceInfo device : manager.getDevices(type)) {
            String name = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                    ? String.valueOf(device.getProductName()) : "";
            result.add(name + " (" + device.getType() + ")");
        }
        return result;
    }

    private static class ChannelDsp {
        final float[] rawLeft = new float[FRAMES];
        final float[] rawRight = new float[FRAMES];
        final DelayLine delay = new DelayLine(SAMPLE_RATE, 500);
        final Biquad[] eq = {new Biquad(), new Biquad(), new Biquad(), new Biquad(), new Biquad(), new Biquad()};
        float rawLevel;
        float gate = 1;
        float duck = 1;
        float lastEqLow = Float.NaN;
        float lastEqMid = Float.NaN;
        float lastEqHigh = Float.NaN;

        void updateEq(Channel channel) {
            if (lastEqLow == channel.eqLow && lastEqMid == channel.eqMid && lastEqHigh == channel.eqHigh) return;
            lastEqLow = channel.eqLow;
            lastEqMid = channel.eqMid;
            lastEqHigh = channel.eqHigh;
            eq[0].setPeaking(180, channel.eqLow, 0.8f, SAMPLE_RATE);
            eq[1].setPeaking(180, channel.eqLow, 0.8f, SAMPLE_RATE);
            eq[2].setPeaking(2200, channel.eqMid, 0.9f, SAMPLE_RATE);
            eq[3].setPeaking(2200, channel.eqMid, 0.9f, SAMPLE_RATE);
            eq[4].setPeaking(9000, channel.eqHigh, 0.7f, SAMPLE_RATE);
            eq[5].setPeaking(9000, channel.eqHigh, 0.7f, SAMPLE_RATE);
        }
    }
}
