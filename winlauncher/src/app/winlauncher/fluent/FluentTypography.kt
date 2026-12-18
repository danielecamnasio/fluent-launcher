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

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.android.launcher3.R

/**
 * Fluent type ramp (Caption, Body, Body Strong, Subtitle, Title, Title Large, Display).
 * Segoe UI cannot be redistributed, so we ship Open Sans (SIL OFL 1.1), a humanist sans
 * with very similar proportions.
 */
@OptIn(ExperimentalTextApi::class)
private fun openSans(weight: FontWeight) = Font(
    R.font.opensans_variable,
    weight = weight,
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight.weight),
        FontVariation.width(100f),
    ),
)

val FluentFontFamily = FontFamily(
    openSans(FontWeight.Light),
    openSans(FontWeight.Normal),
    openSans(FontWeight.Medium),
    openSans(FontWeight.SemiBold),
    openSans(FontWeight.Bold),
)

private fun style(size: TextUnit, lineHeight: TextUnit, weight: FontWeight) = TextStyle(
    fontFamily = FluentFontFamily,
    fontWeight = weight,
    fontSize = size,
    lineHeight = lineHeight,
    letterSpacing = 0.sp,
)

object FluentType {
    val Caption = style(12.sp, 16.sp, FontWeight.Normal)
    val Body = style(14.sp, 20.sp, FontWeight.Normal)
    val BodyStrong = style(14.sp, 20.sp, FontWeight.SemiBold)
    val BodyLarge = style(18.sp, 24.sp, FontWeight.Normal)
    val Subtitle = style(20.sp, 28.sp, FontWeight.SemiBold)
    val Title = style(28.sp, 36.sp, FontWeight.SemiBold)
    val TitleLarge = style(40.sp, 52.sp, FontWeight.SemiBold)
    val Display = style(68.sp, 92.sp, FontWeight.SemiBold)
}

private fun TextStyle.strong() = copy(fontWeight = FontWeight.SemiBold)

private val base = Typography(
    displayLarge = FluentType.Display,
    displayMedium = FluentType.TitleLarge,
    displaySmall = FluentType.Title,
    headlineLarge = FluentType.Title,
    headlineMedium = style(24.sp, 32.sp, FontWeight.SemiBold),
    headlineSmall = FluentType.Subtitle,
    titleLarge = FluentType.Subtitle,
    titleMedium = style(16.sp, 22.sp, FontWeight.SemiBold),
    titleSmall = FluentType.BodyStrong,
    // Android touch targets are larger than desktop ones: body text is bumped to 16sp.
    bodyLarge = style(16.sp, 22.sp, FontWeight.Normal),
    bodyMedium = FluentType.Body,
    bodySmall = FluentType.Caption,
    labelLarge = FluentType.Body,
    labelMedium = FluentType.Caption,
    labelSmall = style(11.sp, 14.sp, FontWeight.Normal),
)

val FluentTypography = base.copy(
    displayLargeEmphasized = base.displayLarge.copy(fontWeight = FontWeight.Bold),
    displayMediumEmphasized = base.displayMedium.copy(fontWeight = FontWeight.Bold),
    displaySmallEmphasized = base.displaySmall.copy(fontWeight = FontWeight.Bold),
    headlineLargeEmphasized = base.headlineLarge.copy(fontWeight = FontWeight.Bold),
    headlineMediumEmphasized = base.headlineMedium.copy(fontWeight = FontWeight.Bold),
    headlineSmallEmphasized = base.headlineSmall.copy(fontWeight = FontWeight.Bold),
    titleLargeEmphasized = base.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMediumEmphasized = base.titleMedium.copy(fontWeight = FontWeight.Bold),
    titleSmallEmphasized = base.titleSmall.copy(fontWeight = FontWeight.Bold),
    bodyLargeEmphasized = base.bodyLarge.strong(),
    bodyMediumEmphasized = base.bodyMedium.strong(),
    bodySmallEmphasized = base.bodySmall.strong(),
    labelLargeEmphasized = base.labelLarge.strong(),
    labelMediumEmphasized = base.labelMedium.strong(),
    labelSmallEmphasized = base.labelSmall.strong(),
)
