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

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

@Composable
fun FluentSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
) {
    val colors = MaterialTheme.colorScheme
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val dark = colors.surface.luminance() < 0.5f
    val track = if (checked) {
        colors.primary
    } else if (dark) {
        colors.surface
    } else {
        colors.surfaceContainerHigh
    }
    val outline = if (checked) colors.primary else colors.onSurfaceVariant
    val thumb = if (checked) colors.onPrimary else colors.onSurfaceVariant
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(52.dp, 48.dp)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = null,
                onValueChange = onCheckedChange,
            )
            .alpha(if (enabled) 1f else 0.45f),
    ) {
        Canvas(Modifier.size(42.dp, 22.dp)) {
            val radius = size.height / 2
            drawRoundRect(track, cornerRadius = CornerRadius(radius))
            val border = 1.dp.toPx()
            drawRoundRect(
                color = outline,
                topLeft = Offset(border / 2, border / 2),
                size = Size(size.width - border, size.height - border),
                cornerRadius = CornerRadius(radius - border / 2),
                style = Stroke(border),
            )
            val centerX = if (checked != rtl) size.width - radius else radius
            drawCircle(thumb, radius = 7.dp.toPx(), center = Offset(centerX, radius))
        }
    }
}

@Composable
fun FluentSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val active = colors.primary.copy(alpha = if (enabled) 1f else 0.38f)
    val dark = colors.surface.luminance() < 0.5f
    val inactive = colors.onSurfaceVariant.copy(alpha = if (enabled) 0.65f else 0.2f)
    val thumbRim = if (dark) colors.surfaceContainerHighest else colors.surfaceContainer
    val fraction = if (valueRange.endInclusive > valueRange.start) {
        ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start)).coerceIn(0f, 1f)
    } else {
        0f
    }
    val sliderState = remember(steps) {
        SliderState(value = fraction, steps = steps)
    }
    SideEffect {
        sliderState.value = fraction
    }
    Slider(
        state = sliderState,
        onValueChange = { position ->
            onValueChange(valueRange.start + position * (valueRange.endInclusive - valueRange.start))
        },
        modifier = modifier,
        enabled = enabled,
        onValueChangeFinished = onValueChangeFinished,
        thumb = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(22.dp)
                    .background(thumbRim, CircleShape)
                    .border(1.dp, inactive, CircleShape),
            ) {
                Box(Modifier.size(12.dp).background(active, CircleShape))
            }
        },
        track = {
            Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                val y = size.height / 2
                val start = if (rtl) size.width else 0f
                val end = if (rtl) 0f else size.width
                val progress = start + (end - start) * fraction
                drawLine(inactive, Offset(start, y), Offset(end, y), size.height, StrokeCap.Round)
                drawLine(active, Offset(start, y), Offset(progress, y), size.height, StrokeCap.Round)
            }
        },
    )
}
