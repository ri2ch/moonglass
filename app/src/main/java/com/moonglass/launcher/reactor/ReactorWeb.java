package com.moonglass.launcher.reactor;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.graphics.Color;
import android.view.MotionEvent;
import android.view.View;
import android.webkit.WebSettings;
import android.webkit.WebView;

/** Builds the locked-down, non-interactive WebView that renders the reactor page. */
final class ReactorWeb {
    private ReactorWeb() {}

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    static WebView create(Activity activity, ReactorBridge bridge, String bridgeName) {
        WebView view = new WebView(activity) {
            @Override public boolean onTouchEvent(MotionEvent event) { return false; }
        };
        view.setBackgroundColor(Color.BLACK);
        view.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        view.setVerticalScrollBarEnabled(false);
        view.setHorizontalScrollBarEnabled(false);
        view.setOverScrollMode(View.OVER_SCROLL_NEVER);
        view.setFocusable(false);
        view.setClickable(false);
        view.setLongClickable(false);

        WebSettings s = view.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(false);
        s.setDefaultTextEncodingName("UTF-8");

        view.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, true);
        view.addJavascriptInterface(bridge, bridgeName);
        return view;
    }
}
