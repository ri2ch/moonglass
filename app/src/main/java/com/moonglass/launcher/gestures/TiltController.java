package com.moonglass.launcher.gestures;

import com.moonglass.launcher.data.Store;
import com.moonglass.launcher.ui.BackgroundView;
import com.moonglass.launcher.ui.MoonView;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;

/** Smoothed accelerometer parallax for the moon and background. */
public final class TiltController implements SensorEventListener {
    private final SensorManager sensorManager;
    private final Sensor accelerometer;
    private final Store store;
    private final MoonView moon;
    private final BackgroundView background;

    private float tiltX, tiltY;
    private boolean drawerOpen;

    public TiltController(Context context, Store store, MoonView moon, BackgroundView background) {
        this.store = store;
        this.moon = moon;
        this.background = background;
        sensorManager = (SensorManager) context.getSystemService(Context.SENSOR_SERVICE);
        accelerometer = sensorManager == null
                ? null : sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
    }

    public void setDrawerOpen(boolean open) { drawerOpen = open; }

    /** Applies the stored toggle: listens when enabled, otherwise resets to neutral. */
    public void refresh() {
        if (store.tilt()) {
            if (sensorManager != null && accelerometer != null) {
                sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI);
            }
        } else {
            stop();
            moon.setTilt(0, 0);
            background.setTilt(0, 0);
        }
    }

    public void stop() {
        if (sensorManager != null) sensorManager.unregisterListener(this);
    }

    @Override public void onSensorChanged(SensorEvent e) {
        float targetX = Math.max(-1f, Math.min(1f, -e.values[0] / 5f));
        float targetY = Math.max(-1f, Math.min(1f, (7.5f - e.values[1]) / 4f));
        tiltX += (targetX - tiltX) * 0.12f;
        tiltY += (targetY - tiltY) * 0.12f;
        moon.setTilt(tiltX, tiltY);
        if (!drawerOpen) background.setTilt(tiltX, tiltY);
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) { }
}
