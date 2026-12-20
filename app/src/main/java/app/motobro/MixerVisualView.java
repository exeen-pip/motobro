package app.motobro;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import java.util.List;

public class MixerVisualView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int accent = 0xFF8B5CF6;
    private boolean running;
    private float[] levels = new float[8];
    private long started = System.currentTimeMillis();

    public MixerVisualView(Context context) {
        super(context);
    }

    public MixerVisualView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void setAccent(int accent) {
        this.accent = accent;
        invalidate();
    }

    public void setRunning(boolean running) {
        this.running = running;
        started = System.currentTimeMillis();
        invalidate();
    }

    public void setLevels(List<Channel> channels) {
        levels = new float[Math.max(8, channels.size())];
        for (int i = 0; i < channels.size() && i < levels.length; i++) levels[i] = channels.get(i).level;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float time = (System.currentTimeMillis() - started) / 1000.0f;
        float width = getWidth();
        float height = getHeight();
        paint.setColor(accent);
        paint.setStyle(Paint.Style.FILL);
        int bars = Math.max(8, Math.min(32, levels.length));
        float gap = width / (bars * 2.0f);
        for (int i = 0; i < bars; i++) {
            float wave = (float) (0.25 + 0.75 * Math.abs(Math.sin(time * 2.2 + i * 0.63)));
            float level = i < levels.length ? Math.min(1, levels[i] * 2.5f) : 0;
            float barHeight = height * (running ? 0.12f + 0.65f * Math.max(wave * 0.35f, level) : 0.08f + wave * 0.08f);
            float x = gap + i * gap * 2;
            canvas.drawRoundRect(x, height / 2 - barHeight / 2, x + gap, height / 2 + barHeight / 2,
                    gap / 2, gap / 2, paint);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Ui.dp(getContext(), 1));
        paint.setColor(0x33FFFFFF);
        canvas.drawCircle(width - Ui.dp(getContext(), 24), Ui.dp(getContext(), 22), Ui.dp(getContext(), 5), paint);
        postInvalidateOnAnimation();
    }
}
