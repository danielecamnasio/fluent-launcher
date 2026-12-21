package com.jasonkung.launcher3;

import android.app.WallpaperManager;
import android.app.role.RoleManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import java.io.InputStream;
import java.util.concurrent.atomic.AtomicBoolean;

/** Applies the bundled default to the home screen once, without changing later user choices. */
final class FluentDefaultWallpaper {
    private static final String TAG = "FluentWallpaper";
    private static final String PREFS = "fluent_default_wallpaper";
    private static final String APPLIED = "initial_wallpaper_home_lock_applied";
    private static final AtomicBoolean running = new AtomicBoolean(false);

    private FluentDefaultWallpaper() {}

    static void applyOnceWhenDefault(Context activity) {
        final Context context = activity.getApplicationContext();
        RoleManager roles = context.getSystemService(RoleManager.class);
        if (roles == null || !roles.isRoleAvailable(RoleManager.ROLE_HOME)
                || !roles.isRoleHeld(RoleManager.ROLE_HOME)) return;
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (prefs.getBoolean(APPLIED, false) || !running.compareAndSet(false, true)) return;

        new Thread(() -> {
            try {
                WallpaperManager manager = WallpaperManager.getInstance(context);
                if (!manager.isWallpaperSupported() || !manager.isSetWallpaperAllowed()) return;
                // Recheck the role in case it changed while the worker was starting.
                if (!roles.isRoleHeld(RoleManager.ROLE_HOME)) return;
                try (InputStream stream = context.getResources().openRawResource(R.drawable.fluent_default_wallpaper)) {
                    manager.setStream(stream, null, true, WallpaperManager.FLAG_SYSTEM);
                }
                try (InputStream stream = context.getResources().openRawResource(R.drawable.fluent_default_wallpaper)) {
                    manager.setStream(stream, null, true, WallpaperManager.FLAG_LOCK);
                }
                prefs.edit().putBoolean(APPLIED, true).commit();
                Log.i(TAG, "Bundled home and lock wallpaper applied");
            } catch (Exception e) {
                Log.w(TAG, "Could not apply bundled home wallpaper", e);
            } finally {
                running.set(false);
            }
        }, "FluentDefaultWallpaper").start();
    }
}
