package com.moonglass.launcher.gestures;

import com.moonglass.launcher.data.AppInfo;
import com.moonglass.launcher.data.IconProvider;
import com.moonglass.launcher.ui.MoonView;

import android.graphics.Bitmap;

import java.util.ArrayList;
import java.util.List;

/** Opens the moon's radial ring for the current dock pins. */
public final class RadialController {
    private final MoonView moon;
    private final IconProvider icons;

    public RadialController(MoonView moon, IconProvider icons) {
        this.moon = moon;
        this.icons = icons;
    }

    /** Returns true when the ring opened; false when there is nothing to show. */
    public boolean open(List<AppInfo> pins) {
        if (pins.isEmpty()) return false;
        List<Bitmap> bitmaps = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (AppInfo app : pins) {
            bitmaps.add(icons.icon(app));
            names.add(app.label);
        }
        moon.beginRadial(bitmaps, names);
        return true;
    }
}
