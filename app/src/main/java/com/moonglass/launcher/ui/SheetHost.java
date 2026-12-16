package com.moonglass.launcher.ui;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;

/**
 * Hosts one bottom sheet at a time inside a dimmed layer. The rest of the launcher asks
 * this class to show or hide a finished sheet view; it owns no feature logic.
 */
public final class SheetHost {
    private final Activity activity;
    private final FrameLayout layer;
    private boolean open;

    public SheetHost(Activity activity, FrameLayout layer) {
        this.activity = activity;
        this.layer = layer;
        layer.setOnClickListener(v -> hide());
    }

    public boolean isOpen() { return open; }

    public FrameLayout layer() { return layer; }

    public void show(View content) {
        layer.removeAllViews();
        layer.setVisibility(View.VISIBLE);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2);
        lp.gravity = Gravity.BOTTOM;
        content.setClickable(true);
        layer.addView(content, lp);
        if (!open) {
            layer.setAlpha(0f);
            content.setTranslationY(Ui.dp(activity, 50));
            layer.animate().alpha(1f).setDuration(160).start();
            content.animate().translationY(0f).setDuration(220)
                    .setInterpolator(new DecelerateInterpolator(1.5f)).start();
        } else {
            layer.setAlpha(1f);
        }
        open = true;
    }

    public void hide() {
        if (!open) return;
        open = false;
        layer.animate().cancel();
        layer.animate().alpha(0f).setDuration(140)
                .withEndAction(() -> {
                    layer.setVisibility(View.GONE);
                    layer.removeAllViews();
                }).start();
    }
}
