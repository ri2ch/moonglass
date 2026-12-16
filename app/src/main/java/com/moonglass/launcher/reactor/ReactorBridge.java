package com.moonglass.launcher.reactor;

import android.webkit.JavascriptInterface;

/**
 * Narrow JS -> native surface for the reactor page. Methods are called on the WebView's
 * JavaScript thread; {@link ReactorLayer} posts the ones that touch views or the host.
 */
public final class ReactorBridge {
    public interface Sink {
        void ready(String info);
        void fail(String reason);
        void fps(int value);
        void message(String level, String text);
    }

    private final Sink sink;

    ReactorBridge(Sink sink) { this.sink = sink; }

    @JavascriptInterface public void ready(String info) { sink.ready(info); }

    @JavascriptInterface public void fail(String reason) { sink.fail(reason); }

    @JavascriptInterface public void fps(int value) { sink.fps(value); }

    @JavascriptInterface public void log(String level, String text) { sink.message(level, text); }
}
