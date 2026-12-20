package app.motobro;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

public class LevelBarView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int accent = 0xFF8B5CF6;
    private float level;

    public LevelBarView(Context context) {
        super(context);
    }

    public LevelBarView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void setAccent(int accent) {
        this.accent = accent;
        invalidate();
    }

    public void setLevel(float level) {
        this.level = Math.max(0, Math.min(1, level * 2.5f));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float radius = getHeight() / 2.0f;
        paint.setColor(0xFF27272A);
        canvas.drawRoundRect(0, 0, getWidth(), getHeight(), radius, radius, paint);
        paint.setColor(accent);
        canvas.drawRoundRect(0, 0, getWidth() * level, getHeight(), radius, radius, paint);
    }
}
