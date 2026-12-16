package com.moonglass.launcher.data;

import android.content.ComponentCallbacks2;
import android.graphics.Bitmap;
import android.util.LruCache;

/**
 * Styled-icon cache bounded to a fraction of the heap. Before Phase 1B the launcher kept
 * every raw and styled bitmap alive for the whole session; with 300 apps that could reach
 * tens of megabytes. This cache evicts least-recently-used icons and trims on memory pressure.
 */
public final class IconCache extends LruCache<String, Bitmap> {
    public IconCache() {
        super(maxSizeBytes());
    }

    private static int maxSizeBytes() {
        long eighth = Runtime.getRuntime().maxMemory() / 8L;
        long clamped = Math.max(4L * 1024L * 1024L, Math.min(Integer.MAX_VALUE, eighth));
        return (int) clamped;
    }

    @Override protected int sizeOf(String key, Bitmap bitmap) {
        return bitmap.getByteCount();
    }

    /** Drops icons when Android reports memory pressure. */
    public void trim(int level) {
        if (level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE) {
            evictAll();
        } else if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            trimToSize(maxSize() / 2);
        } else {
            trimToSize((int) (maxSize() * 0.6f));
        }
    }
}
