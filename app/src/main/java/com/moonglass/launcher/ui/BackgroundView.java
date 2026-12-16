package com.moonglass.launcher.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.Build;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import java.util.Random;

/** Deep-space void: seeded stars and two faint nebulae, rendered once, drifting slightly with tilt. */
public final class BackgroundView extends View {
    private Bitmap bmp;
    private float tx, ty;
    private boolean wallpaperMode;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private int margin;

    public BackgroundView(Context c) {
        super(c);
        margin = Ui.dp(c, 14);
    }

    public void setWallpaperMode(boolean w) { wallpaperMode = w; invalidate(); }

    /** Applies the window flags that match the current background mode. */
    public void applyWindowMode(boolean wallpaper) {
        setWallpaperMode(wallpaper);
        Window window = ((android.app.Activity) getContext()).getWindow();
        if (wallpaper) window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
        if (Build.VERSION.SDK_INT >= 31) window.setBackgroundBlurRadius(wallpaper ? 80 : 0);
    }

    public void setTilt(float x, float y) {
        tx = x;
        ty = y;
        if (!wallpaperMode) invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        if (w <= 0 || h <= 0) return;
        int bw = w + margin * 2, bh = h + margin * 2;
        bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(Ui.VOID);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        q.setShader(new RadialGradient(bw * 0.12f, bh * 0.22f, bw * 0.85f,
                new int[]{0x2A4B2FA8, 0x00000000}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, bw, bh, q);
        q.setShader(new RadialGradient(bw * 0.95f, bh * 0.78f, bw * 0.9f,
                new int[]{0x22128F86, 0x00000000}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, bw, bh, q);
        q.setShader(null);
        Random r = new Random(42);
        float d = getResources().getDisplayMetrics().density;
        for (int i = 0; i < 170; i++) {
            float x = r.nextFloat() * bw, y = r.nextFloat() * bh;
            float s = (0.4f + r.nextFloat() * r.nextFloat() * 1.4f) * d;
            int a = 70 + r.nextInt(150);
            int tint = r.nextInt(5);
            int col = tint == 0 ? 0xFFBFD8FF : (tint == 1 ? 0xFFFFE6C4 : 0xFFFFFFFF);
            q.setColor((a << 24) | (col & 0xFFFFFF));
            c.drawCircle(x, y, s, q);
        }
    }

    @Override protected void onDraw(Canvas c) {
        if (wallpaperMode) {
            c.drawColor(0x70060B1A);
            return;
        }
        if (bmp != null) c.drawBitmap(bmp, -margin + tx * margin * 0.8f, -margin + ty * margin * 0.8f, p);
        else c.drawColor(Ui.VOID);
    }
}
