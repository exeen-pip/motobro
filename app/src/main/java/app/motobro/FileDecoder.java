package app.motobro;

import android.content.Context;
import android.media.AudioFormat;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import java.util.Arrays;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;

public class FileDecoder implements ChannelSource {
    private static final int OUTPUT_RATE = 48000;

    private final Context context;
    private final Uri uri;
    private final ArrayBlockingQueue<float[]> queue = new ArrayBlockingQueue<>(64);
    private volatile boolean running;
    private volatile boolean loop = true;
    private volatile String error;
    private Thread thread;
    private MediaCodec codec;
    private MediaExtractor extractor;
    private Resampler resampler = new Resampler(OUTPUT_RATE);
    private int inputChannels = 1;
    private int inputRate = OUTPUT_RATE;
    private int inputEncoding = AudioFormat.ENCODING_PCM_16BIT;
    private float[] current;
    private int currentOffset;

    public FileDecoder(Context context, Uri uri) {
        this.context = context.getApplicationContext();
        this.uri = uri;
    }

    public void setLoop(boolean loop) {
        this.loop = loop;
    }

    @Override
    public void start() {
        if (running) return;
        running = true;
        error = null;
        thread = new Thread(this::run, "motobro-file-decoder");
        thread.start();
    }

    private void run() {
        try {
            extractor = new MediaExtractor();
            extractor.setDataSource(context, uri, null);
            int track = selectAudioTrack(extractor);
            if (track < 0) throw new IllegalStateException("No audio track");
            extractor.selectTrack(track);
            MediaFormat format = extractor.getTrackFormat(track);
            String mime = format.getString(MediaFormat.KEY_MIME);
            codec = MediaCodec.createDecoderByType(mime);
            codec.configure(format, null, null, 0);
            codec.start();
            updateFormat(format);
            boolean inputEnded = false;
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            while (running) {
                if (!inputEnded) {
                    int inputIndex = codec.dequeueInputBuffer(10000);
                    if (inputIndex >= 0) {
                        ByteBuffer input = codec.getInputBuffer(inputIndex);
                        if (input == null) continue;
                        input.clear();
                        int size = extractor.readSampleData(input, 0);
                        if (size < 0) {
                            codec.queueInputBuffer(inputIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputEnded = true;
                        } else {
                            codec.queueInputBuffer(inputIndex, 0, size, extractor.getSampleTime(), 0);
                            extractor.advance();
                        }
                    }
                }
                int outputIndex = codec.dequeueOutputBuffer(info, 10000);
                if (outputIndex >= 0) {
                    if ((info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && info.size > 0) {
                        ByteBuffer output = codec.getOutputBuffer(outputIndex);
                        if (output != null) {
                            output.position(info.offset);
                            output.limit(info.offset + info.size);
                            float[] pcm = decode(output, inputEncoding);
                            float[] stereo = resampler.push(pcm, inputChannels, inputRate);
                            if (stereo != null && stereo.length > 0) {
                                if (!queue.offer(stereo)) {
                                    queue.poll();
                                    queue.offer(stereo);
                                }
                            }
                        }
                    }
                    codec.releaseOutputBuffer(outputIndex, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        if (loop && running) {
                            extractor.seekTo(0, MediaExtractor.SEEK_TO_CLOSEST_SYNC);
                            codec.flush();
                            inputEnded = false;
                        } else {
                            running = false;
                        }
                    }
                } else if (outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    updateFormat(codec.getOutputFormat());
                }
            }
        } catch (Exception exception) {
            error = exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
        } finally {
            release();
        }
    }

    private int selectAudioTrack(MediaExtractor extractor) {
        for (int i = 0; i < extractor.getTrackCount(); i++) {
            MediaFormat format = extractor.getTrackFormat(i);
            String mime = format.getString(MediaFormat.KEY_MIME);
            if (mime != null && mime.startsWith("audio/")) return i;
        }
        return -1;
    }

    private void updateFormat(MediaFormat format) {
        inputRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE);
        inputChannels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
        inputEncoding = format.containsKey(MediaFormat.KEY_PCM_ENCODING)
                ? format.getInteger(MediaFormat.KEY_PCM_ENCODING)
                : AudioFormat.ENCODING_PCM_16BIT;
        resampler = new Resampler(OUTPUT_RATE);
    }

    private float[] decode(ByteBuffer buffer, int encoding) {
        return decodePcm(buffer, encoding);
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
            int count = Math.min(frames - written, (current.length - currentOffset) / 2);
            for (int i = 0; i < count; i++) {
                left[written + i] = current[currentOffset + i * 2];
                right[written + i] = current[currentOffset + i * 2 + 1];
            }
            currentOffset += count * 2;
            written += count;
        }
        return written;
    }

    @Override
    public void stop() {
        running = false;
        if (thread != null) {
            thread.interrupt();
            if (thread != Thread.currentThread()) {
                try {
                    thread.join(300);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }
            }
        }
        release();
        queue.clear();
    }

    private synchronized void release() {
        if (codec != null) {
            try {
                codec.stop();
            } catch (Exception ignored) {
            }
            codec.release();
            codec = null;
        }
        if (extractor != null) {
            extractor.release();
            extractor = null;
        }
    }

    @Override
    public String getError() {
        return error;
    }

    private static float[] decodePcm(ByteBuffer buffer, int encoding) {
        buffer = buffer.slice().order(ByteOrder.LITTLE_ENDIAN);
        if (encoding == AudioFormat.ENCODING_PCM_FLOAT) {
            float[] result = new float[buffer.remaining() / 4];
            buffer.asFloatBuffer().get(result);
            return result;
        }
        ShortBuffer shorts = buffer.asShortBuffer();
        short[] values = new short[shorts.remaining()];
        shorts.get(values);
        float[] result = new float[values.length];
        for (int i = 0; i < values.length; i++) result[i] = values[i] / 32768.0f;
        return result;
    }

}
