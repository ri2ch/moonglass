package com.moonglass.launcher.data;

import android.graphics.Bitmap;

/** Supplies the styled icon for an app; implemented by the repository and its cache. */
public interface IconProvider {
    Bitmap icon(AppInfo app);
}
