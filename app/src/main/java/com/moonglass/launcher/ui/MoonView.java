package com.moonglass.launcher.ui;

import com.moonglass.launcher.sky.TimeRing;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.BatteryManager;
import android.view.View;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Random;

/**
 * The moon: a procedural lunar-rock sphere inside a glass shell, ringed by alien instrumentation
 * that tells the time (minute ticks, sweeping arc, hour runes) and battery. Doubles as the radial
 * launcher: press-and-hold, slide to a glyph, release.
 */
public final class MoonView extends View {
    private static final float[] COS = new float[60], SIN = new float[60];
    static {
        for (int i = 0; i < 60; i++) {
            double a = Math.toRadians(i * 6 - 90);
            COS[i] = (float) Math.cos(a);
            SIN[i] = (float) Math.sin(a);
        }
    }

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bmpP = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();
    private final Path band = new Path();
    private final RectF rect = new RectF();
    private final Calendar cal = Calendar.getInstance();
    private final long t0 = System.currentTimeMillis();
    private final float dp;

    private Bitmap rock;
    private RadialGradient halo, shade, fresnel;
    private float R, cx, cy, tx, ty;
    private boolean running = true;
    private int battery = 100;
    private long batteryAt = 0;

    private final List<Bitmap> items = new ArrayList<>();
    private final List<String> names = new ArrayList<>();
    private boolean radial;
    private float radialT;
    private int hover = -1;

    public MoonView(Context c) {
        super(c);
        dp = c.getResources().getDisplayMetrics().density;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        text.setTypeface(Ui.mono());
        text.setTextAlign(Paint.Align.CENTER);
    }

    // ---- public API -------------------------------------------------------------------------

    public void setTilt(float x, float y) { tx = x; ty = y; }

    public void setRunning(boolean r) {
        running = r;
        if (r) postInvalidateOnAnimation();
    }

    public boolean contains(float x, float y) {
        float dx = x - cx, dy = y - cy;
        return dx * dx + dy * dy <= (R * 1.7f) * (R * 1.7f);
    }

    public void beginRadial(List<Bitmap> icons, List<String> labels) {
        items.clear();
        names.clear();
        items.addAll(icons);
        names.addAll(labels);
        radial = true;
        hover = -1;
        postInvalidateOnAnimation();
    }

    public void endRadial() { radial = false; hover = -1; postInvalidateOnAnimation(); }
    public int getHover() { return hover; }
    public boolean isRadial() { return radial; }

    /** Returns true if the hovered item changed. */
    public boolean setHoverAt(float x, float y) {
        int n = items.size();
        int found = -1;
        if (n > 0) {
            float dx = x - cx, dy = y - cy;
            if (dx * dx + dy * dy > (R * 0.5f) * (R * 0.5f)) {
                float ang = (float) Math.toDegrees(Math.atan2(dy, dx));
                float best = 360f;
                for (int i = 0; i < n; i++) {
                    float a = -90f + 360f * i / n;
                    float d = Math.abs(((ang - a + 540f) % 360f) - 180f);
                    if (d < best) { best = d; found = i; }
                }
                if (best > 180f / n + 8f) found = -1;
            }
        }
        boolean changed = found != hover;
        hover = found;
        return changed;
    }

    // ---- layout / assets --------------------------------------------------------------------

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        if (w <= 0 || h <= 0) return;
        R = Math.min(w * 0.275f, h * 0.2f);
        cx = w / 2f;
        cy = h * 0.46f;
        clip.reset();
        clip.addCircle(cx, cy, R, Path.Direction.CW);
        halo = new RadialGradient(cx, cy, R * 2.2f,
                new int[]{0x40A8FFF0, 0x187FE8DA, 0x00000000}, new float[]{0.45f, 0.7f, 1f}, Shader.TileMode.CLAMP);
        shade = new RadialGradient(cx - R * 0.38f, cy - R * 0.42f, R * 1.75f,
                new int[]{0x2AFFFFFF, 0x00000000, 0x99000008, 0xF0000005},
                new float[]{0f, 0.38f, 0.82f, 1f}, Shader.TileMode.CLAMP);
        fresnel = new RadialGradient(cx, cy, R * 1.02f,
                new int[]{0x00FFFFFF, 0x00FFFFFF, 0x30BFEFFF, 0x90EAFBFF},
                new float[]{0f, 0.74f, 0.94f, 1f}, Shader.TileMode.CLAMP);
        buildRock();
    }

    private void buildRock() {
        int s = Math.max(64, (int) (R * 2.4f));
        rock = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(rock);
        c.drawColor(0xFF9EA0AC);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Random r = new Random(1969);
        // maria: big soft dark basalt seas
        for (int i = 0; i < 5; i++) {
            float x = r.nextFloat() * s, y = r.nextFloat() * s, rad = s * (0.12f + r.nextFloat() * 0.2f);
            p.setShader(new RadialGradient(x, y, rad, new int[]{0x66333644, 0x00333644}, null, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, rad, p);
        }
        // craters: shadowed bowl, lit rim on the far side
        for (int i = 0; i < 54; i++) {
            float x = r.nextFloat() * s, y = r.nextFloat() * s;
            float rad = s * (0.012f + 0.1f * r.nextFloat() * r.nextFloat() * r.nextFloat());
            p.setStyle(Paint.Style.FILL);
            p.setShader(new RadialGradient(x - rad * 0.3f, y - rad * 0.3f, rad * 1.3f,
                    new int[]{0x66000000, 0x30000000, 0x00000000}, new float[]{0f, 0.7f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, rad, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1f, rad * 0.14f));
            p.setColor(0x55FFFFFF);
            rect.set(x - rad, y - rad, x + rad, y + rad);
            c.drawArc(rect, -25, 135, false, p);
        }
        p.setStyle(Paint.Style.FILL);
        p.setShader(null);
        for (int i = 0; i < 2600; i++) {
            p.setColor(r.nextBoolean() ? 0x16FFFFFF : 0x18000000);
            c.drawCircle(r.nextFloat() * s, r.nextFloat() * s, 0.6f + r.nextFloat() * 1.1f, p);
        }
    }

    // ---- drawing ----------------------------------------------------------------------------

    private static float ease(float t) { return t * t * (3f - 2f * t); }

    @Override protected void onDraw(Canvas canvas) {
        if (rock == null) return;
        long now = System.currentTimeMillis();
        cal.setTimeInMillis(now);
        int hour = cal.get(Calendar.HOUR);
        int min = cal.get(Calendar.MINUTE);
        int sec = cal.get(Calendar.SECOND);
        int ms = cal.get(Calendar.MILLISECOND);
        float tsec = (now - t0) / 1000f;

        radialT += radial ? 0.13f : -0.13f;
        radialT = Math.max(0f, Math.min(1f, radialT));
        float rt = ease(radialT);
        float ringA = 1f - 0.7f * rt;

        if (now - batteryAt > 20000) {
            batteryAt = now;
            try {
                BatteryManager bm = (BatteryManager) getContext().getSystemService(Context.BATTERY_SERVICE);
                int v = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
                if (v > 0 && v <= 100) battery = v;
            } catch (Throwable ignored) { }
        }

        // halo (breathing)
        float breathe = 0.72f + 0.28f * (float) Math.sin(tsec * 0.9f);
        fill.setShader(halo);
        fill.setAlpha((int) (255 * breathe * (1f - 0.4f * rt)));
        canvas.drawCircle(cx, cy, R * 2.2f, fill);
        fill.setShader(null);
        fill.setAlpha(255);

        // rock + sphere shading
        canvas.save();
        canvas.clipPath(clip);
        float rs = R * 2.4f;
        float ox = cx - rs / 2f + tx * R * 0.075f, oy = cy - rs / 2f + ty * R * 0.075f;
        rect.set(ox, oy, ox + rs, oy + rs);
        canvas.drawBitmap(rock, null, rect, bmpP);
        fill.setShader(shade);
        canvas.drawCircle(cx, cy, R, fill);
        fill.setShader(null);
        // glass refraction bands, sliding opposite to the rock for depth
        fill.setColor(0x0DFFFFFF);
        for (int k = 0; k < 2; k++) {
            float x0 = cx - R * 0.95f + k * R * 0.75f - tx * R * 0.12f;
            band.reset();
            band.moveTo(x0, cy - R);
            band.lineTo(x0 + R * 0.2f, cy - R);
            band.lineTo(x0 + R * 0.2f - R * 0.6f, cy + R);
            band.lineTo(x0 - R * 0.6f, cy + R);
            band.close();
            canvas.drawPath(band, fill);
        }
        canvas.restore();

        // glass shell
        fill.setShader(fresnel);
        canvas.drawCircle(cx, cy, R * 1.02f, fill);
        fill.setShader(null);
        line.setColor(0x70FFFFFF);
        line.setStrokeWidth(1.2f * dp);
        canvas.drawCircle(cx, cy, R, line);
        line.setColor(0x18FFFFFF);
        canvas.drawCircle(cx, cy, R * 1.04f, line);
        rect.set(cx - R * 0.88f, cy - R * 0.88f, cx + R * 0.88f, cy + R * 0.88f);
        line.setStrokeWidth(R * 0.05f);
        line.setColor(0x88FFFFFF);
        canvas.drawArc(rect, 205, 46, false, line);
        line.setStrokeWidth(R * 0.025f);
        line.setColor(0x44FFFFFF);
        canvas.drawArc(rect, 172, 20, false, line);
        line.setColor(0x38AEEFFF);
        canvas.drawArc(rect, 18, 34, false, line);

        // ---- alien instrumentation ----
        int aAccent = (int) (255 * ringA);
        float rr = R * 1.22f;
        line.setStrokeWidth(1f * dp);
        line.setColor(Color.argb((int) (46 * ringA), 255, 255, 255));
        canvas.drawCircle(cx, cy, rr, line);

        for (int i = 0; i < 60; i++) {
            boolean major = i % 5 == 0;
            float len = R * (major ? 0.075f : 0.04f);
            int a = TimeRing.tickAlpha(i, min, ringA);
            line.setColor(Color.argb(a, 0x8F, 0xF5, 0xE4));
            line.setStrokeWidth((major ? 1.6f : 1f) * dp);
            canvas.drawLine(cx + COS[i] * rr, cy + SIN[i] * rr, cx + COS[i] * (rr + len), cy + SIN[i] * (rr + len), line);
        }
        // sweeping minute arc
        rect.set(cx - rr + R * 0.045f, cy - rr + R * 0.045f, cx + rr - R * 0.045f, cy + rr - R * 0.045f);
        line.setStrokeWidth(2.4f * dp);
        line.setColor(Color.argb(aAccent, 0x8F, 0xF5, 0xE4));
        canvas.drawArc(rect, -90, TimeRing.minuteSweep(min, sec, ms), false, line);

        // slow rotating outer arcs
        float ro = R * 1.46f;
        rect.set(cx - ro, cy - ro, cx + ro, cy + ro);
        line.setStrokeWidth(1.2f * dp);
        line.setColor(Color.argb((int) (30 * ringA), 255, 255, 255));
        canvas.drawCircle(cx, cy, ro, line);
        line.setColor(Color.argb((int) (120 * ringA), 255, 255, 255));
        float rot = TimeRing.outerArcRotation(tsec);
        for (int k = 0; k < 3; k++) canvas.drawArc(rect, rot + k * 120f, 54f, false, line);
        // counter-rotating dot ring
        float rd = R * 1.35f;
        fill.setColor(Color.argb((int) (80 * ringA), 200, 230, 255));
        float rot2 = (float) Math.toRadians(TimeRing.dotRingAngle(tsec));
        for (int k = 0; k < 24; k++) {
            double a = rot2 + k * Math.PI / 12.0;
            canvas.drawCircle(cx + (float) Math.cos(a) * rd, cy + (float) Math.sin(a) * rd, 1.1f * dp, fill);
        }

        // hour runes
        float rh = R * 1.68f;
        for (int i = 0; i < 12; i++) {
            double a = Math.toRadians(TimeRing.hourRuneAngle(i));
            float x = cx + (float) Math.cos(a) * rh, y = cy + (float) Math.sin(a) * rh;
            boolean cur = (i == hour);
            float sz = TimeRing.hourRuneSize(R, cur);
            line.setStrokeWidth((cur ? 1.9f : 1.2f) * dp);
            line.setColor(cur ? Color.argb(aAccent, 0x8F, 0xF5, 0xE4) : Color.argb((int) (130 * ringA), 0xC9, 0xCC, 0xD6));
            Runes.draw(canvas, i + 1, x, y, sz, line);
            if (cur) {
                line.setStrokeWidth(1f * dp);
                line.setColor(Color.argb((int) (110 * ringA), 0x8F, 0xF5, 0xE4));
                canvas.drawCircle(x, y, sz * 0.95f, line);
            }
        }

        // battery arc hugging the moon (left side)
        float rb = R * 1.095f;
        rect.set(cx - rb, cy - rb, cx + rb, cy + rb);
        line.setStrokeWidth(2f * dp);
        line.setColor(Color.argb((int) (50 * ringA), 255, 255, 255));
        canvas.drawArc(rect, TimeRing.BATTERY_ARC_START, TimeRing.BATTERY_ARC_SWEEP, false, line);
        int bc = battery > 20 ? 0x8FF5E4 : 0xFFC27A;
        line.setColor(Color.argb(aAccent, (bc >> 16) & 255, (bc >> 8) & 255, bc & 255));
        canvas.drawArc(rect, TimeRing.batteryStart(battery), TimeRing.batterySweep(battery), false, line);

        // ---- radial launcher overlay ----
        if (radialT > 0.01f) {
            fill.setColor(Color.argb((int) (120 * rt), 0, 0, 6));
            canvas.drawRect(0, 0, getWidth(), getHeight(), fill);
            int n = items.size();
            float rad = R * (0.9f + 0.6f * rt);
            float base = R * 0.36f;
            for (int i = 0; i < n; i++) {
                double a = Math.toRadians(-90 + 360.0 * i / n);
                float ix = cx + (float) Math.cos(a) * rad, iy = cy + (float) Math.sin(a) * rad;
                boolean h = i == hover;
                float s = base * (h ? 1.38f : 1f) * (0.4f + 0.6f * rt);
                fill.setColor(h ? 0x55FFFFFF : 0x2CFFFFFF);
                canvas.drawCircle(ix, iy, s * 0.72f, fill);
                line.setStrokeWidth((h ? 2f : 1f) * dp);
                line.setColor(h ? Ui.ACCENT : 0x55FFFFFF);
                canvas.drawCircle(ix, iy, s * 0.72f, line);
                rect.set(ix - s / 2f, iy - s / 2f, ix + s / 2f, iy + s / 2f);
                bmpP.setAlpha((int) (255 * rt));
                canvas.drawBitmap(items.get(i), null, rect, bmpP);
                bmpP.setAlpha(255);
                if (h) {
                    line.setColor(0x88_8FF5E4);
                    line.setStrokeWidth(1f * dp);
                    canvas.drawLine(cx, cy, ix, iy, line);
                }
            }
            text.setColor(Color.argb((int) (255 * rt), 233, 236, 244));
            text.setTextSize(15f * dp);
            if (n == 0) {
                text.setTextSize(12f * dp);
                canvas.drawText("pin apps from the drawer", cx, cy, text);
            } else if (hover >= 0) {
                canvas.drawText(names.get(hover), cx, cy + 5f * dp, text);
            } else {
                text.setTextSize(11f * dp);
                text.setColor(Color.argb((int) (190 * rt), 143, 245, 228));
                canvas.drawText("SLIDE · RELEASE", cx, cy + 4f * dp, text);
            }
        }

        if (running || radialT > 0f || radial) postInvalidateOnAnimation();
    }
}
