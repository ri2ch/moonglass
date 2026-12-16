package com.moonglass.launcher.reactor;

/** Pure URL and quality rules for the reactor layer; unit tested without Android. */
public final class ReactorConfig {
    public static final String LITE = "lite";
    public static final String BALANCED = "balanced";
    public static final String FULL = "full";

    private static final String PAGE =
            "file:///android_asset/reactor/index.html?fast&q=";

    private ReactorConfig() {}

    /** Unknown or missing values fall back to Lite; never trust the prefs file. */
    public static String normalize(String quality) {
        if (BALANCED.equals(quality)) return BALANCED;
        if (FULL.equals(quality)) return FULL;
        return LITE;
    }

    public static String url(String quality) {
        return url(quality, false);
    }

    public static String url(String quality, boolean wipe) {
        return PAGE + normalize(quality) + (wipe ? "&wipe=1" : "");
    }

    public static String next(String quality) {
        String q = normalize(quality);
        if (LITE.equals(q)) return BALANCED;
        if (BALANCED.equals(q)) return FULL;
        return LITE;
    }
}
