/*
 * Copyright 2026, Win Launcher contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package app.winlauncher

import android.app.WallpaperManager
import android.content.Context
import android.util.Log
import com.android.launcher3.R
import java.util.concurrent.Executors

/**
 * Win Launcher's own default wallpaper (an original dark "glass petals" artwork made for
 * this project). It is applied once, the first time the launcher starts.
 */
object DefaultWallpaper {
    private const val PREFS = "wl_first_run"
    private const val KEY_APPLIED = "default_wallpaper_applied"

    fun applyOnce(context: Context) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_APPLIED, false)) return
        prefs.edit().putBoolean(KEY_APPLIED, true).apply()
        Executors.newSingleThreadExecutor().execute { apply(app) }
    }

    fun apply(context: Context) {
        runCatching {
            context.resources.openRawResource(R.drawable.wl_default_wallpaper).use { stream ->
                WallpaperManager.getInstance(context).setStream(stream, null, true, WallpaperManager.FLAG_SYSTEM)
            }
        }.onFailure { Log.w("WinLauncher", "Could not set the default wallpaper", it) }
    }
}
