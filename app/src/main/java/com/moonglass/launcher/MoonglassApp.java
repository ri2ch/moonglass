package com.moonglass.launcher;

import android.app.Application;

import com.moonglass.launcher.data.CrashLog;

/** Installs the local crash recorder before any activity starts. */
public final class MoonglassApp extends Application {
    @Override public void onCreate() {
        super.onCreate();
        CrashLog.install(this);
    }
}
