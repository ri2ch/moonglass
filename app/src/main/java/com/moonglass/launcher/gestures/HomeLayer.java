package com.moonglass.launcher.gestures;

import com.moonglass.launcher.ui.MoonView;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

/** Home surface gestures: swipe up = drawer, swipe down = shade, hold moon = radial, hold space = settings. */
public final class HomeLayer extends FrameLayout {
    public interface Listener {
        void onOpenDrawer();
        void onOpenShade();
        void onSettings();
        boolean onRadialStart();          // return true if the radial ring opened
        void onRadialRelease(int index);  // index may be -1
    }

    private final MoonView moon;
    private final int slop;
    private final float dp;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Listener listener;
    private android.view.View noLongPress;

    private float x0, y0;
    private long downTime = -1;
    private boolean swiped, radial, longFired;
    private VelocityTracker vt;

    private final Runnable longPress = new Runnable() {
        @Override public void run() {
            if (swiped || listener == null) return;
            if (moon.contains(x0, y0) && listener.onRadialStart()) {
                radial = true;
                longFired = true;
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
            } else if (!moon.contains(x0, y0)) {
                longFired = true;
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                listener.onSettings();
            } else {
                longFired = true;
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                listener.onSettings();
            }
        }
    };

    public HomeLayer(Context c, MoonView moon) {
        super(c);
        this.moon = moon;
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        dp = c.getResources().getDisplayMetrics().density;
        addView(moon, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    public void setListener(Listener l) { listener = l; }

    /** Touches starting on this view never trigger the hold-for-settings gesture (e.g. the dock). */
    public void setNoLongPressView(android.view.View v) { noLongPress = v; }

    private void begin(MotionEvent e) {
        downTime = e.getDownTime();
        x0 = e.getX();
        y0 = e.getY();
        swiped = false;
        radial = false;
        longFired = false;
        if (vt != null) vt.recycle();
        vt = VelocityTracker.obtain();
        vt.addMovement(e);
        handler.removeCallbacks(longPress);
        boolean onDock = noLongPress != null && noLongPress.getVisibility() == VISIBLE
                && x0 >= noLongPress.getLeft() && x0 <= noLongPress.getRight()
                && y0 >= noLongPress.getTop() && y0 <= noLongPress.getBottom();
        if (!onDock) handler.postDelayed(longPress, 380);
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                begin(e);
                return false;
            case MotionEvent.ACTION_MOVE:
                if (vt != null) vt.addMovement(e);
                if (radial) return true;
                if (!swiped && (Math.abs(e.getY() - y0) > slop * 2 || Math.abs(e.getX() - x0) > slop * 2)) {
                    swiped = true;
                    handler.removeCallbacks(longPress);
                    return true;
                }
                return false;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                handler.removeCallbacks(longPress);
                return false;
        }
        return false;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            if (downTime != e.getDownTime()) begin(e);
            return true;
        }
        if (vt != null && a != MotionEvent.ACTION_DOWN) vt.addMovement(e);
        switch (a) {
            case MotionEvent.ACTION_MOVE:
                if (radial) {
                    if (moon.setHoverAt(e.getX(), e.getY())) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                } else if (!swiped && (Math.abs(e.getY() - y0) > slop * 2 || Math.abs(e.getX() - x0) > slop * 2)) {
                    swiped = true;
                    handler.removeCallbacks(longPress);
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                handler.removeCallbacks(longPress);
                boolean up = a == MotionEvent.ACTION_UP;
                if (radial) {
                    int idx = moon.getHover();
                    radial = false;
                    if (listener != null) listener.onRadialRelease(up ? idx : -1);
                } else if (up && listener != null && !longFired) {
                    float dy = e.getY() - y0;
                    float vy = 0f;
                    if (vt != null) { vt.computeCurrentVelocity(1000); vy = vt.getYVelocity(); }
                    if (dy < -70 * dp || (vy < -1200f && dy < -30 * dp)) listener.onOpenDrawer();
                    else if (dy > 70 * dp || (vy > 1200f && dy > 30 * dp)) listener.onOpenShade();
                    else if (!swiped && moon.contains(x0, y0)) listener.onOpenDrawer();
                }
                if (vt != null) { vt.recycle(); vt = null; }
                downTime = -1;
                return true;
        }
        return true;
    }
}
