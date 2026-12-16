package com.moonglass.launcher.search;

import com.moonglass.launcher.data.AppInfo;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;

/** Starts apps and web searches, reporting failures instead of crashing. */
public final class AppLauncher {
    public interface Host {
        void toast(String message);
        void afterLaunch();
    }

    private final Activity activity;
    private final Host host;

    public AppLauncher(Activity activity, Host host) {
        this.activity = activity;
        this.host = host;
    }

    public void launch(AppInfo app, Runnable onLaunched) {
        Intent intent = new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(app.component())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try {
            activity.startActivity(intent);
            onLaunched.run();
        } catch (Exception e) {
            host.toast("Can't open " + app.label);
        }
        host.afterLaunch();
    }

    public void webSearch(String query) {
        if (query.isEmpty()) return;
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://www.google.com/search?q=" + Uri.encode(query)))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            host.toast("No browser found");
        }
        host.afterLaunch();
    }
}
