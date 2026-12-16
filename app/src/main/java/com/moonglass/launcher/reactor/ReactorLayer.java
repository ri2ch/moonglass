package com.moonglass.launcher.reactor;

import android.app.Activity;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.ConsoleMessage;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

/**
 * Full-screen WebView hosting the patched CITADEL reactor behind the native home view.
 * The page reports ready over {@link ReactorBridge}; until then the native moon stays put.
 * Any failure or an eight second silence keeps the moon and is logged for Last crash.
 */
public final class ReactorLayer implements ReactorBridge.Sink {
    public interface Host {
        void onReactorReady();
        void onReactorFailed(String reason);
    }

    private static final long READY_TIMEOUT_MS = 8000L;
    private static final String BRIDGE_NAME = "CitadelNative";
    private static final String PAGE_PREFIX = "file:///android_asset/reactor/";

    private final Activity activity;
    private final Host host;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final FrameLayout container;
    private final Runnable timeout = () -> failOnMain("no ready signal after 8 s");

    private WebView web;
    private String loadedQuality;
    private boolean started;
    private boolean ready;
    private boolean failed;
    private boolean paused;
    private boolean wipePending;

    public ReactorLayer(Activity activity, Host host) {
        this.activity = activity;
        this.host = host;
        container = new FrameLayout(activity);
        container.setBackgroundColor(android.graphics.Color.BLACK);
        container.setAlpha(0f);
    }

    public View view() { return container; }

    public boolean isReady() { return ready; }

    public boolean isLoadedWith(String quality) {
        return started && !failed && ReactorConfig.normalize(quality).equals(loadedQuality);
    }

    /** Loads the page, or leaves the current one alone when it already matches. */
    public void startOrReload(String quality) {
        String q = ReactorConfig.normalize(quality);
        if (isLoadedWith(q)) {
            if (paused) resume();
            return;
        }
        unload();
        loadedQuality = q;
        started = true;
        ready = false;
        failed = false;
        paused = false;
        ReactorLog.reset();
        ReactorLog.add("page", "loading q=" + q);
        try {
            ensureWeb();
        } catch (Throwable t) {
            failOnMain("webview unavailable: " + t);
            return;
        }
        if (web == null) {
            failOnMain("could not create WebView");
            return;
        }
        container.animate().alpha(0f).setDuration(300).start();
        boolean wipe = wipePending;
        wipePending = false;
        try {
            web.loadUrl(ReactorConfig.url(q, wipe));
        } catch (Throwable t) {
            failOnMain("load failed: " + t);
            return;
        }
        main.removeCallbacks(timeout);
        main.postDelayed(timeout, READY_TIMEOUT_MS);
    }

    /** Stops the page and keeps the native moon on screen. */
    public void stop() {
        main.removeCallbacks(timeout);
        started = false;
        ready = false;
        failed = false;
        loadedQuality = null;
        ReactorLog.reset();
        ReactorLog.add("page", "reactor off");
        if (web != null) {
            web.stopLoading();
            web.loadUrl("about:blank");
            web.onPause();
            web.pauseTimers();
            paused = true;
        }
        container.animate().alpha(0f).setDuration(300).start();
    }

    /** Reloads the page with the last quality after clearing web storage. */
    public void wipe(String quality) {
        wipePending = true;
        unload();
        started = false;
        loadedQuality = null;
        startOrReload(quality);
    }

    /** Makes the next page load clear its web storage, even if it starts later. */
    public void markWipe() { wipePending = true; }

    public void pause() {
        if (web == null || paused) return;
        paused = true;
        web.onPause();
        web.pauseTimers();
    }

    public void resume() {
        if (web == null || !paused || failed) return;
        paused = false;
        web.resumeTimers();
        web.onResume();
    }

    public void destroy() {
        main.removeCallbacks(timeout);
        started = false;
        ready = false;
        failed = true;
        destroyWeb();
        if (container.getParent() instanceof ViewGroup) {
            ((ViewGroup) container.getParent()).removeView(container);
        }
    }

    // ---- bridge --------------------------------------------------------------------------

    @Override public void ready(final String info) {
        main.post(() -> {
            if (!started || ready) return;
            if (failed || web == null) {
                ReactorLog.add("page", "late ready ignored: " + info);
                return;
            }
            ready = true;
            main.removeCallbacks(timeout);
            ReactorLog.loaded();
            ReactorLog.add("page", "ready " + info);
            container.animate().alpha(1f).setDuration(650).start();
            host.onReactorReady();
        });
    }

    @Override public void fail(final String reason) {
        main.post(() -> failOnMain(reason));
    }

    @Override public void fps(int value) {
        ReactorLog.fps(value);
    }

    @Override public void message(String level, String text) {
        ReactorLog.add(level, text);
    }

    private void failOnMain(String reason) {
        if (failed || ready) return;
        failed = true;
        main.removeCallbacks(timeout);
        ReactorLog.add("fail", reason);
        if (web != null && !paused) {
            paused = true;
            web.onPause();
            web.pauseTimers();
        }
        container.animate().alpha(0f).setDuration(300).start();
        host.onReactorFailed(reason);
    }

    // ---- webview -------------------------------------------------------------------------

    private void ensureWeb() {
        if (web != null) return;
        WebView view = ReactorWeb.create(activity, new ReactorBridge(this), BRIDGE_NAME);
        view.setWebViewClient(new Client());
        view.setWebChromeClient(new Chrome());
        container.removeAllViews();
        container.addView(view, new FrameLayout.LayoutParams(-1, -1));
        web = view;
    }

    private void unload() {
        main.removeCallbacks(timeout);
        if (web == null) return;
        web.stopLoading();
        if (paused) {
            paused = false;
            web.resumeTimers();
            web.onResume();
        }
    }

    private void destroyWeb() {
        if (web == null) return;
        container.removeAllViews();
        try {
            web.removeJavascriptInterface(BRIDGE_NAME);
            web.stopLoading();
            web.loadUrl("about:blank");
            web.destroy();
        } catch (Throwable ignored) { }
        web = null;
    }

    private final class Client extends WebViewClient {
        @Override public void onPageStarted(WebView v, String url, Bitmap icon) {
            if (url != null && url.startsWith(PAGE_PREFIX)) {
                ReactorLog.add("page", "started");
            }
        }

        @Override public void onPageFinished(WebView v, String url) {
            if (url != null && url.startsWith(PAGE_PREFIX)) {
                ReactorLog.add("page", "finished, waiting for ready");
            }
        }

        @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
            String url = r.getUrl() == null ? "" : r.getUrl().toString();
            if (url.startsWith(PAGE_PREFIX)) return false;
            ReactorLog.add("page", "blocked navigation " + url);
            return true;
        }

        @Override public void onReceivedError(WebView v, WebResourceRequest r,
                                              WebResourceError e) {
            if (r.isForMainFrame()) {
                failOnMain("main frame error " + e.getErrorCode() + ": " + e.getDescription());
            }
        }

        @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
            ready = false;
            failed = false;
            destroyWeb();
            failOnMain("render process gone, didCrash=" + d.didCrash());
            return true;
        }
    }

    private final class Chrome extends WebChromeClient {
        @Override public boolean onConsoleMessage(ConsoleMessage m) {
            String level;
            switch (m.messageLevel()) {
                case ERROR: level = "error"; break;
                case WARNING: level = "warn"; break;
                default: level = "console"; break;
            }
            String src = m.sourceId() == null ? "" : m.sourceId();
            String where = src.isEmpty() ? "" : " (" + src + ":" + m.lineNumber() + ")";
            ReactorLog.add(level, m.message() + where);
            return true;
        }
    }
}
