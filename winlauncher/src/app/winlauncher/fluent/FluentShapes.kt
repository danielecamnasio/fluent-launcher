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

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * WinUI 3 corner radii: 4dp for controls (buttons, text boxes, list items),
 * 8dp for overlays and containers (cards, flyouts, dialogs, windows).
 * Bigger Material sizes are capped so nothing looks "pill shaped".
 */
object FluentRadius {
    val Control = 4.dp
    val Overlay = 8.dp
    val Large = 12.dp
}

val FluentShapes = Shapes(
    extraSmall = RoundedCornerShape(FluentRadius.Control),
    small = RoundedCornerShape(FluentRadius.Control),
    medium = RoundedCornerShape(FluentRadius.Overlay),
    large = RoundedCornerShape(FluentRadius.Overlay),
    largeIncreased = RoundedCornerShape(FluentRadius.Overlay),
    extraLarge = RoundedCornerShape(FluentRadius.Large),
    extraLargeIncreased = RoundedCornerShape(FluentRadius.Large),
    extraExtraLarge = RoundedCornerShape(FluentRadius.Large),
)
