package com.moonglass.launcher.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

/** Alphabet rail whose letters bow toward the finger like a magnetic wave. */
public final class GlyphRail extends View {
    public interface Listener { void onScrub(int letter, boolean active); }

    public static final String LETTERS = "#ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final boolean[] has = new boolean[27];
    private final String[] glyphs = new String[27];
    private final float dp;
    private float touchY = -1f;
    private int active = -1;
    private Listener listener;

    public GlyphRail(Context c) {
        super(c);
        dp = c.getResources().getDisplayMetrics().density;
        p.setTypeface(Ui.mono());
        p.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < 27; i++) {
            has[i] = true;
            glyphs[i] = String.valueOf(LETTERS.charAt(i));
        }
    }

    public void setListener(Listener l) { listener = l; }

    public String glyph(int index) { return glyphs[index]; }

    public void setAvailable(boolean[] h) {
        for (int i = 0; i < 27; i++) has[i] = h[i];
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float step = getHeight() / 27f;
        for (int i = 0; i < 27; i++) {
            float y = step * (i + 0.5f);
            float d = touchY < 0 ? 9f : Math.abs(y - touchY) / step;
            float wave = d < 3.2f ? 0.5f * (1f + (float) Math.cos(d / 3.2f * Math.PI)) : 0f;
            float x = getWidth() - 14f * dp - wave * 26f * dp;
            p.setTextSize((9.5f + 8f * wave) * dp);
            if (i == active) p.setColor(Ui.ACCENT);
            else p.setColor(has[i] ? (wave > 0.05f ? 0xFFFFFFFF : 0xB0C9CCD6) : 0x40C9CCD6);
            c.drawText(glyphs[i], x, y + p.getTextSize() * 0.35f, p);
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE: {
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                touchY = e.getY();
                int idx = (int) (touchY / (getHeight() / 27f));
                idx = Math.max(0, Math.min(26, idx));
                if (idx != active) {
                    active = idx;
                    performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
                    if (listener != null) listener.onScrub(idx, true);
                }
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                touchY = -1f;
                active = -1;
                if (listener != null) listener.onScrub(-1, false);
                invalidate();
                return true;
        }
        return true;
    }
}
