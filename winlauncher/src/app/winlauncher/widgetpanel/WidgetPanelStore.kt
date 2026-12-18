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

package app.winlauncher.widgetpanel

import android.appwidget.AppWidgetHost
import android.content.Context
import android.content.SharedPreferences

/** A widget shown in the panel with independent dimensions, in dp. */
data class PanelWidget(val id: Int, val heightDp: Int, val widthDp: Int = 0)

/**
 * Keeps the ordered list of widgets of the widget panel. Widgets are bound to their own
 * [AppWidgetHost] ([HOST_ID]) so they never clash with the home screen widgets.
 */
class WidgetPanelStore private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val listeners = mutableSetOf<() -> Unit>()
    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == KEY_WIDGETS) listeners.toList().forEach { it() }
    }

    val host: AppWidgetHost by lazy { AppWidgetHost(appContext, HOST_ID) }

    init {
        prefs.registerOnSharedPreferenceChangeListener(prefListener)
    }

    fun load(): List<PanelWidget> = prefs.getString(KEY_WIDGETS, "").orEmpty()
        .split(',')
        .mapNotNull { entry ->
            val parts = entry.split(':')
            val id = parts.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
            val height = parts.getOrNull(1)?.toIntOrNull() ?: DEFAULT_HEIGHT_DP
            val width = parts.getOrNull(2)?.toIntOrNull() ?: 0
            PanelWidget(id, height.coerceIn(MIN_HEIGHT_DP, MAX_HEIGHT_DP), width.coerceIn(0, MAX_WIDTH_DP))
        }

    private fun save(widgets: List<PanelWidget>) {
        prefs.edit()
            .putString(KEY_WIDGETS, widgets.joinToString(",") { "${it.id}:${it.heightDp}:${it.widthDp}" })
            .apply()
    }

    fun add(id: Int, heightDp: Int, widthDp: Int) {
        val widgets = load().filter { it.id != id }
        save(widgets + PanelWidget(id, heightDp.coerceIn(MIN_HEIGHT_DP, MAX_HEIGHT_DP), widthDp.coerceIn(0, MAX_WIDTH_DP)))
    }

    fun remove(id: Int) {
        runCatching { host.deleteAppWidgetId(id) }
        save(load().filter { it.id != id })
    }

    fun move(id: Int, delta: Int) {
        val widgets = load().toMutableList()
        val index = widgets.indexOfFirst { it.id == id }
        val target = index + delta
        if (index < 0 || target !in widgets.indices) return
        val item = widgets.removeAt(index)
        widgets.add(target, item)
        save(widgets)
    }

    fun resize(id: Int, widthDp: Int, heightDp: Int) {
        save(
            load().map {
                if (it.id == id) {
                    it.copy(
                        heightDp = heightDp.coerceIn(MIN_HEIGHT_DP, MAX_HEIGHT_DP),
                        widthDp = widthDp.coerceIn(MIN_WIDTH_DP, MAX_WIDTH_DP),
                    )
                } else {
                    it
                }
            },
        )
    }

    fun addListener(listener: () -> Unit) {
        listeners += listener
    }

    fun removeListener(listener: () -> Unit) {
        listeners -= listener
    }

    companion object {
        const val HOST_ID = 2026
        const val MIN_HEIGHT_DP = 48
        const val MAX_HEIGHT_DP = 1200
        const val MIN_WIDTH_DP = 48
        const val MAX_WIDTH_DP = 1600
        const val DEFAULT_HEIGHT_DP = 180

        private const val PREFS_NAME = "wl_widget_panel"
        private const val KEY_WIDGETS = "widgets"

        @Volatile
        private var instance: WidgetPanelStore? = null

        fun get(context: Context): WidgetPanelStore = instance ?: synchronized(this) {
            instance ?: WidgetPanelStore(context).also { instance = it }
        }
    }
}
