package com.moonglass.launcher.gestures;

import android.content.Context;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;

/** Drawer container: pull down (when the list is at its top) to dismiss. */
public final class PullDownLayout extends FrameLayout {
    public interface Callback { void onDismiss(); }

    private final int slop;
    private View scrollTarget;
    private Callback cb;
    private float downY;
    private boolean dragging;
    private VelocityTracker vt;

    public PullDownLayout(Context c) {
        super(c);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
    }

    public void setScrollTarget(View v) { scrollTarget = v; }
    public void setCallback(Callback c) { cb = c; }

    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downY = e.getRawY();
                dragging = false;
                if (vt != null) vt.recycle();
                vt = VelocityTracker.obtain();
                vt.addMovement(e);
                return false;
            case MotionEvent.ACTION_MOVE:
                if (vt != null) vt.addMovement(e);
                float dy = e.getRawY() - downY;
                if (dy > slop * 2 && (scrollTarget == null || !scrollTarget.canScrollVertically(-1))) {
                    dragging = true;
                    return true;
                }
                return false;
        }
        return false;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (vt != null) vt.addMovement(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downY = e.getRawY();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragging) setTranslationY(Math.max(0f, e.getRawY() - downY));
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (dragging) {
                    float dy = e.getRawY() - downY;
                    float vy = 0f;
                    if (vt != null) { vt.computeCurrentVelocity(1000); vy = vt.getYVelocity(); }
                    dragging = false;
                    if (e.getActionMasked() == MotionEvent.ACTION_UP && (dy > getHeight() * 0.22f || vy > 1500f)) {
                        if (cb != null) cb.onDismiss();
                    } else {
                        animate().translationY(0f).setDuration(180).setInterpolator(new DecelerateInterpolator()).start();
                    }
                }
                return true;
        }
        return true;
    }
}
