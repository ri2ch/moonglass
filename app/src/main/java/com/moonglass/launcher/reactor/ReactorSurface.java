package com.moonglass.launcher.reactor;

import com.moonglass.launcher.data.Store;
import com.moonglass.launcher.ui.BackgroundView;
import com.moonglass.launcher.ui.DrawerController;
import com.moonglass.launcher.ui.MoonView;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.view.View;
import android.widget.FrameLayout;

/**
 * Owns the reactor layer and the native fallback swap. The native background and moon stay
 * visible until the page reports ready, and any failure fades them back in.
 */
public final class ReactorSurface implements ReactorLayer.Host {
    private final Activity activity;
    private final Store store;
    private final BackgroundView bg;
    private final MoonView moon;
    private final DrawerController drawer;
    private final ReactorLayer layer;

    private boolean shown;
    private boolean resumed;
    private boolean screenRegistered;

    public ReactorSurface(Activity activity, Store store, FrameLayout root, BackgroundView bg,
                          MoonView moon, DrawerController drawer) {
        this.activity = activity;
        this.store = store;
        this.bg = bg;
        this.moon = moon;
        this.drawer = drawer;
        layer = new ReactorLayer(activity, this);
        root.addView(layer.view(), 0, new FrameLayout.LayoutParams(-1, -1));
    }

    public boolean isShown() { return shown; }

    /** Starts, reloads or stops the reactor to match the current settings. */
    public void sync() {
        boolean want = store.reactor() && !store.classicMoon();
        if (!want) {
            setShown(false);
            layer.stop();
            return;
        }
        String quality = ReactorConfig.normalize(store.reactorQuality());
        if (layer.isLoadedWith(quality)) {
            setShown(layer.isReady());
            if (resumed) layer.resume();
            return;
        }
        setShown(false);
        layer.startOrReload(quality);
    }

    public void onResume() {
        resumed = true;
        registerScreenReceiver();
        if (store.reactor() && !store.classicMoon()) layer.resume();
        moon.setRunning(!drawer.isOpen() && !shown);
    }

    public void onPause() {
        resumed = false;
        unregisterScreenReceiver();
        layer.pause();
        moon.setRunning(false);
    }

    public void onDrawerChanged() { moon.setRunning(!drawer.isOpen() && !shown); }

    /** Clears web storage and reloads the reactor so its in-memory state is gone too. */
    public void clearStorage() {
        try { android.webkit.WebStorage.getInstance().deleteAllData(); }
        catch (Throwable ignored) { }
        if (store.reactor() && !store.classicMoon()) {
            setShown(false);
            layer.wipe(ReactorConfig.normalize(store.reactorQuality()));
        } else {
            layer.stop();
            layer.markWipe();
        }
    }

    public void destroy() {
        unregisterScreenReceiver();
        layer.destroy();
    }

    @Override public void onReactorReady() { setShown(true); }

    @Override public void onReactorFailed(String reason) { setShown(false); }

    private void setShown(boolean value) {
        boolean changed = shown != value;
        shown = value;
        if (!changed) {
            moon.setRunning(!value && !drawer.isOpen());
            return;
        }
        float alpha = value ? 0f : 1f;
        if (!value) bg.setVisibility(View.VISIBLE);
        bg.animate().alpha(alpha).setDuration(650).withEndAction(() -> {
            if (value) bg.setVisibility(View.INVISIBLE);
        }).start();
        moon.animate().alpha(alpha).setDuration(650).start();
        moon.setRunning(!value && !drawer.isOpen());
    }

    private void registerScreenReceiver() {
        if (screenRegistered) return;
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                activity.registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
            } else {
                activity.registerReceiver(screenReceiver, filter);
            }
            screenRegistered = true;
        } catch (Throwable ignored) { }
    }

    private void unregisterScreenReceiver() {
        if (!screenRegistered) return;
        screenRegistered = false;
        try { activity.unregisterReceiver(screenReceiver); } catch (Throwable ignored) { }
    }

    private final BroadcastReceiver screenReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                layer.pause();
            } else if (Intent.ACTION_SCREEN_ON.equals(action)) {
                if (resumed) layer.resume();
            }
        }
    };
}
