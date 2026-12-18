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

package app.winlauncher.fluent

import androidx.compose.ui.graphics.Color

/** Bright accent palette used for the round icon badges of the settings categories. */
object FluentCategoryColors {
    private val palette = listOf(
        Color(0xFF2F8CFF), // blue
        Color(0xFFE8505B), // red
        Color(0xFFF7A21B), // orange
        Color(0xFFA463F2), // purple
        Color(0xFF4B6BFB), // indigo
        Color(0xFFF2C12E), // yellow
        Color(0xFF4CC38A), // green
        Color(0xFFE85AAD), // pink
        Color(0xFF26B5C9), // teal
    )

    /** Stable colour for a category, picked from its key (for example its icon resource). */
    fun forKey(key: Int): Color = palette[Math.floorMod(key, palette.size)]
}
