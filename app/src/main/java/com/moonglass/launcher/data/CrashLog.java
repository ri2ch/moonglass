package com.moonglass.launcher.data;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Saves the last uncaught stack trace to app-private storage, then lets the previous handler
 * finish the crash. Writes are best-effort: a failure here must never replace the original
 * crash or loop forever.
 */
public final class CrashLog {
    private static final String FILE = "last-crash.txt";
    private static final int MAX_BYTES = 48 * 1024;

    private CrashLog() {}

    public static void install(final Context context) {
        final Context app = context.getApplicationContext();
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            try {
                write(app, thread, throwable);
            } catch (Throwable ignored) { }
            if (previous != null) {
                previous.uncaughtException(thread, throwable);
            } else {
                android.os.Process.killProcess(android.os.Process.myPid());
                System.exit(10);
            }
        });
    }

    private static void write(Context context, Thread thread, Throwable throwable) {
        StringWriter text = new StringWriter();
        try (PrintWriter out = new PrintWriter(text)) {
            String time = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
            out.println("time: " + time);
            out.println("thread: " + thread.getName());
            out.println();
            throwable.printStackTrace(out);
            out.flush();
        }
        byte[] bytes = text.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        File file = new File(context.getFilesDir(), FILE);
        try (FileOutputStream fos = new FileOutputStream(file)) {
            fos.write(bytes, 0, Math.min(bytes.length, MAX_BYTES));
            fos.flush();
        } catch (Throwable ignored) { }
    }

    public static boolean has(Context context) {
        return new File(context.getFilesDir(), FILE).isFile();
    }

    public static String read(Context context) {
        File file = new File(context.getFilesDir(), FILE);
        if (!file.isFile()) return "";
        try (FileInputStream in = new FileInputStream(file)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int n;
            while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
            return out.toString("UTF-8");
        } catch (Throwable t) {
            return "";
        }
    }

    public static void clear(Context context) {
        try {
            new File(context.getFilesDir(), FILE).delete();
        } catch (Throwable ignored) { }
    }
}
