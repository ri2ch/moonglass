package com.moonglass.launcher.ui;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import java.util.Random;

/** Procedural "alien script": every seed yields a stable glyph made of strokes on a 3x3 lattice. */
public final class Runes {
    private static final Path[] CACHE = new Path[128];

    private Runes() {}

    public static Path unit(int seed) {
        int k = ((seed % 128) + 128) % 128;
        if (CACHE[k] == null) {
            Random r = new Random(k * 7919L + 17);
            Path p = new Path();
            float[] g = {-0.5f, 0f, 0.5f};
            int px = r.nextInt(3), py = r.nextInt(3);
            p.moveTo(g[px], g[py]);
            int n = 3 + r.nextInt(3);
            for (int i = 0; i < n; i++) {
                int nx = r.nextInt(3), ny = r.nextInt(3);
                if (nx == px && ny == py) nx = (nx + 1) % 3;
                if (r.nextInt(4) == 0) p.moveTo(g[nx], g[ny]); else p.lineTo(g[nx], g[ny]);
                px = nx;
                py = ny;
            }
            if (r.nextBoolean()) {
                p.moveTo(-0.16f, -0.68f);
                p.lineTo(0.16f, -0.68f);
            }
            if (r.nextBoolean()) {
                p.moveTo(0f, 0.62f);
                p.lineTo(0f, 0.72f);
            }
            CACHE[k] = p;
        }
        return CACHE[k];
    }

    /** Paint must be STROKE style. strokeWidth is in pixels. */
    public static void draw(Canvas c, int seed, float cx, float cy, float size, Paint p) {
        float sw = p.getStrokeWidth();
        c.save();
        c.translate(cx, cy);
        c.scale(size, size);
        p.setStrokeWidth(sw / size);
        c.drawPath(unit(seed), p);
        p.setStrokeWidth(sw);
        c.restore();
    }
}
