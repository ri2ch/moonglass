package com.moonglass.launcher.data;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;

public final class IconStyler {
    private IconStyler() {}

    public static Bitmap raw(Drawable d, int px) {
        Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        if (d instanceof AdaptiveIconDrawable) {
            d.setBounds(0, 0, px, px);
        } else {
            int i = Math.round(px * 0.1f);
            d.setBounds(i, i, px - i, px - i);
        }
        d.draw(c);
        return b;
    }

    public static Bitmap style(Bitmap raw, int style) {
        if (style == Store.STYLE_ORIGINAL) return raw;
        int px = raw.getWidth();
        Bitmap out = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        if (style == Store.STYLE_RELIC) {
            // Moonstone: a glass tile holding a desaturated, cool-tinted glyph.
            RectF r = new RectF(px * 0.03f, px * 0.03f, px * 0.97f, px * 0.97f);
            float rad = px * 0.3f;
            p.setShader(new LinearGradient(0, 0, px, px, 0x55FFFFFF, 0x12FFFFFF, Shader.TileMode.CLAMP));
            c.drawRoundRect(r, rad, rad, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(px * 0.025f);
            p.setColor(0x66FFFFFF);
            c.drawRoundRect(r, rad, rad, p);
            p.setStyle(Paint.Style.FILL);
            ColorMatrix cm = new ColorMatrix();
            cm.setSaturation(0f);
            cm.postConcat(new ColorMatrix(new float[]{
                    0.92f, 0, 0, 0, 6,
                    0, 1.0f, 0, 0, 8,
                    0, 0, 1.06f, 0, 14,
                    0, 0, 0, 1, 0}));
            Paint ip = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            ip.setColorFilter(new ColorMatrixColorFilter(cm));
            float s = px * 0.68f, o = (px - s) / 2f;
            c.drawBitmap(raw, null, new RectF(o, o, o + s, o + s), ip);
        } else {
            // Orb: the original icon inside a glass sphere.
            Path circle = new Path();
            circle.addCircle(px / 2f, px / 2f, px * 0.47f, Path.Direction.CW);
            c.save();
            c.clipPath(circle);
            c.drawBitmap(raw, null, new RectF(px * 0.03f, px * 0.03f, px * 0.97f, px * 0.97f), p);
            p.setShader(new RadialGradient(px / 2f, px / 2f, px * 0.47f,
                    new int[]{0x00FFFFFF, 0x00FFFFFF, 0x55D8FFF8, 0xAAFFFFFF},
                    new float[]{0f, 0.7f, 0.93f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(px / 2f, px / 2f, px * 0.47f, p);
            p.setShader(null);
            c.restore();
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(px * 0.025f);
            p.setColor(0x80FFFFFF);
            c.drawCircle(px / 2f, px / 2f, px * 0.47f, p);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(px * 0.045f);
            p.setColor(0xB0FFFFFF);
            RectF arc = new RectF(px * 0.2f, px * 0.2f, px * 0.8f, px * 0.8f);
            c.drawArc(arc, 205, 40, false, p);
        }
        return out;
    }
}
