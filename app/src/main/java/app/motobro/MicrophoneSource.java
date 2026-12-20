package app.motobro;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioRecord;
import android.media.MediaRecorder;

import java.util.Arrays;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;

public class MicrophoneSource implements ChannelSource {
    private static final int SAMPLE_RATE = 48000;
    private static final int FRAMES = 480;

    private final Context context;
    private final ArrayBlockingQueue<float[]> queue = new ArrayBlockingQueue<>(12);
    private volatile boolean running;
    private volatile String error;
    private Thread thread;
    private AudioRecord record;
    private float[] current;
    private int currentOffset;

    public MicrophoneSource(Context context) {
        this.context = context.getApplicationContext();
    }

    @Override
    public void start() {
        if (running) return;
        running = true;
        error = null;
        thread = new Thread(this::run, "motobro-microphone");
        thread.start();
    }

    private void run() {
        try {
            if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                error = "Microphone permission not granted";
                return;
            }
            int minimum = AudioRecord.getMinBufferSize(SAMPLE_RATE,
                    android.media.AudioFormat.CHANNEL_IN_MONO,
                    android.media.AudioFormat.ENCODING_PCM_16BIT);
            int bufferSize = Math.max(minimum, FRAMES * 2 * 2);
            record = new AudioRecord(MediaRecorder.AudioSource.DEFAULT, SAMPLE_RATE,
                    android.media.AudioFormat.CHANNEL_IN_MONO,
                    android.media.AudioFormat.ENCODING_PCM_16BIT, bufferSize);
            if (record.getState() != AudioRecord.STATE_INITIALIZED) {
                throw new IllegalStateException("AudioRecord initialization failed");
            }
            record.startRecording();
            short[] samples = new short[FRAMES];
            while (running) {
                int count = record.read(samples, 0, samples.length);
                if (count < 0) {
                    error = "Microphone read error " + count;
                    break;
                }
                float[] mono = new float[count];
                for (int i = 0; i < count; i++) mono[i] = samples[i] / 32768.0f;
                if (!queue.offer(mono)) {
                    queue.poll();
                    queue.offer(mono);
                }
            }
        } catch (Exception exception) {
            error = exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
        } finally {
            release();
        }
    }

    @Override
    public int read(float[] left, float[] right, int frames) {
        Arrays.fill(left, 0, frames, 0);
        Arrays.fill(right, 0, frames, 0);
        int written = 0;
        while (written < frames) {
            if (current == null || currentOffset >= current.length) {
                try {
                    current = queue.poll(2, TimeUnit.MILLISECONDS);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    return written;
                }
                currentOffset = 0;
                if (current == null) break;
            }
            int count = Math.min(frames - written, current.length - currentOffset);
            for (int i = 0; i < count; i++) {
                left[written + i] = current[currentOffset + i];
                right[written + i] = current[currentOffset + i];
            }
            currentOffset += count;
            written += count;
        }
        return written;
    }

    @Override
    public void stop() {
        running = false;
        if (thread != null) thread.interrupt();
        release();
        queue.clear();
    }

    private synchronized void release() {
        if (record != null) {
            try {
                if (record.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) record.stop();
            } catch (Exception ignored) {
            }
            record.release();
            record = null;
        }
    }

    @Override
    public String getError() {
        return error;
    }
}
