package com.moonglass.launcher.reactor;

import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Locale;

/**
 * In-memory ring of the last reactor messages, read by Settings > Last crash. Nothing is
 * written to disk: a process death loses this log, which is the same event CrashLog covers.
 */
public final class ReactorLog {
    private static final int MAX = 30;
    private static final int MAX_CHARS = 400;
    private static final ArrayDeque<String> LINES = new ArrayDeque<>();
    private static final SimpleDateFormat STAMP =
            new SimpleDateFormat("HH:mm:ss", Locale.US);

    private static boolean loaded;
    private static int fps = -1;

    private ReactorLog() {}

    public static synchronized void reset() {
        loaded = false;
        fps = -1;
        LINES.clear();
    }

    public static synchronized void loaded() { loaded = true; }

    public static synchronized void fps(int value) {
        if (value >= 0 && value <= 240) fps = value;
    }

    public static synchronized void add(String level, String message) {
        if (message == null || message.isEmpty()) return;
        String text = message.replace('\r', ' ').replace('\n', ' ');
        if (text.length() > MAX_CHARS) text = text.substring(0, MAX_CHARS) + "…";
        String tag = level == null || level.isEmpty() ? "js" : level;
        LINES.addFirst(STAMP.format(new Date()) + " " + tag + ": " + text);
        while (LINES.size() > MAX) LINES.removeLast();
    }

    public static synchronized boolean isLoaded() { return loaded; }

    public static synchronized int fps() { return fps; }

    public static synchronized String report() {
        StringBuilder out = new StringBuilder();
        out.append("loaded: ").append(loaded ? "yes" : "no").append('\n');
        out.append("fps: ").append(fps >= 0 ? String.valueOf(fps) : "not measured")
                .append('\n');
        if (LINES.isEmpty()) {
            out.append("no messages.\n");
        } else {
            for (String line : LINES) out.append(line).append('\n');
        }
        return out.toString();
    }
}
