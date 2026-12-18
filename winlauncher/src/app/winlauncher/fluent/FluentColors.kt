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

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/**
 * Neutral colour tokens modelled on the public WinUI 3 / Fluent 2 design guidance.
 * Values are plain colours (no assets) so they can be used both from Compose and Views.
 */
object FluentColors {
    /** Default Fluent accent, used when the user has not picked one. */
    val DefaultAccent = Color(0xFF0078D4)
    val DefaultDarkAccent = Color(0xFF62C4ED)

    object Light {
        val MicaBase = Color(0xFFF3F3F3)
        val MicaAlt = Color(0xFFDADADA)
        val AcrylicBase = Color(0xFFFCFCFC)
        val LayerFill = Color(0xFFF9F9F9)
        val Card = Color(0xFFFFFFFF)
        val CardSecondary = Color(0xFFF6F6F6)
        val SubtleFill = Color(0x0A000000)
        val StrokeCard = Color(0x0F000000)
        val StrokeControl = Color(0x29000000)
        val StrokeDivider = Color(0x14000000)
        val TextPrimary = Color(0xE4000000)
        val TextSecondary = Color(0x9E000000)
        val TextTertiary = Color(0x72000000)
        val TextDisabled = Color(0x5C000000)
        val Critical = Color(0xFFC42B1C)
        val CriticalBackground = Color(0xFFFDE7E9)
        val Success = Color(0xFF0F7B0F)
    }

    object Dark {
        val MicaBase = Color(0xFF202020)
        val MicaAlt = Color(0xFF0A0A0A)
        val AcrylicBase = Color(0xFF303030)
        val LayerFill = Color(0xFF282828)
        val Card = Color(0xFF2B2B2B)
        val CardSecondary = Color(0xFF323232)
        val SubtleFill = Color(0x0FFFFFFF)
        val StrokeCard = Color(0x19000000)
        val StrokeControl = Color(0x24FFFFFF)
        val StrokeDivider = Color(0x15FFFFFF)
        val TextPrimary = Color(0xFFFFFFFF)
        val TextSecondary = Color(0xD0FFFFFF)
        val TextTertiary = Color(0x87FFFFFF)
        val TextDisabled = Color(0x5DFFFFFF)
        val Critical = Color(0xFFFF99A4)
        val CriticalBackground = Color(0xFF442726)
        val Success = Color(0xFF6CCB5F)
    }

    /**
     * Fluent derives lighter and darker accent shades from a single accent colour.
     * Light theme uses "Accent Dark 1" for fills, dark theme uses "Accent Light 2".
     */
    fun accentForTheme(accent: Color, dark: Boolean): Color {
        if (dark && accent == DefaultAccent) return DefaultDarkAccent
        val target = if (dark) Color.White else Color.Black
        var shade = lerp(accent.copy(alpha = 1f), target, if (dark) 0.36f else 0.06f)
        repeat(24) {
            val luminance = shade.luminance()
            val contrast = if (dark) (luminance + 0.05f) / 0.05f else 1.05f / (luminance + 0.05f)
            if (contrast >= 4.5f) return shade
            shade = lerp(shade, target, 0.10f)
        }
        return shade
    }

    /** Text colour shown on top of an accent fill. */
    fun onAccent(dark: Boolean): Color = if (dark) Color.Black else Color.White
}

/**
 * Turns a Material colour scheme into a Fluent one: neutral grey surfaces (Mica / Acrylic /
 * card layers) instead of tinted Material You surfaces, and the accent used only for
 * primary actions, selection and focus.
 */
fun ColorScheme.toFluent(dark: Boolean, accent: Color = primary): ColorScheme {
    val accentShade = FluentColors.accentForTheme(accent, dark)
    val onAccent = FluentColors.onAccent(dark)
    return if (dark) {
        val n = FluentColors.Dark
        copy(
            primary = accentShade,
            onPrimary = onAccent,
            primaryContainer = lerp(n.Card, accentShade, 0.25f),
            onPrimaryContainer = n.TextPrimary,
            inversePrimary = FluentColors.accentForTheme(accent, false),
            secondary = accentShade,
            onSecondary = onAccent,
            tertiary = accentShade,
            onTertiary = onAccent,
            secondaryContainer = n.SubtleFill.compositeOver(n.Card),
            onSecondaryContainer = n.TextPrimary,
            tertiaryContainer = n.SubtleFill.compositeOver(n.Card),
            onTertiaryContainer = n.TextPrimary,
            background = n.MicaBase,
            onBackground = n.TextPrimary,
            surface = n.MicaBase,
            onSurface = n.TextPrimary,
            surfaceVariant = n.CardSecondary,
            onSurfaceVariant = n.TextSecondary,
            surfaceTint = Color.Transparent,
            surfaceBright = n.Card,
            surfaceDim = n.MicaAlt,
            surfaceContainerLowest = n.MicaAlt,
            surfaceContainerLow = n.LayerFill,
            surfaceContainer = n.Card,
            surfaceContainerHigh = n.CardSecondary,
            surfaceContainerHighest = n.AcrylicBase,
            outline = n.StrokeControl.compositeOver(n.Card),
            outlineVariant = n.StrokeDivider.compositeOver(n.MicaBase),
            error = n.Critical,
            onError = Color.Black,
            errorContainer = n.CriticalBackground,
            onErrorContainer = n.TextPrimary,
        )
    } else {
        val n = FluentColors.Light
        copy(
            primary = accentShade,
            onPrimary = onAccent,
            primaryContainer = lerp(n.Card, accentShade, 0.12f),
            onPrimaryContainer = n.TextPrimary,
            inversePrimary = FluentColors.accentForTheme(accent, true),
            secondary = accentShade,
            onSecondary = onAccent,
            tertiary = accentShade,
            onTertiary = onAccent,
            secondaryContainer = n.SubtleFill.compositeOver(n.Card),
            onSecondaryContainer = n.TextPrimary,
            tertiaryContainer = n.SubtleFill.compositeOver(n.Card),
            onTertiaryContainer = n.TextPrimary,
            background = n.MicaBase,
            onBackground = n.TextPrimary,
            surface = n.MicaBase,
            onSurface = n.TextPrimary,
            surfaceVariant = n.CardSecondary,
            onSurfaceVariant = n.TextSecondary,
            surfaceTint = Color.Transparent,
            surfaceBright = n.Card,
            surfaceDim = n.MicaAlt,
            surfaceContainerLowest = n.Card,
            surfaceContainerLow = n.LayerFill,
            surfaceContainer = n.Card,
            surfaceContainerHigh = n.CardSecondary,
            surfaceContainerHighest = n.AcrylicBase,
            outline = n.StrokeControl.compositeOver(n.Card),
            outlineVariant = n.StrokeDivider.compositeOver(n.MicaBase),
            error = n.Critical,
            onError = Color.White,
            errorContainer = n.CriticalBackground,
            onErrorContainer = n.TextPrimary,
        )
    }
}
