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

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.view.View

/**
 * Acrylic-like dock background: a translucent, tinted rounded bar that hugs the dock icons
 * (it follows the view's padding, so it never sits behind the navigation bar), with the
 * thin light top edge used by Fluent acrylic surfaces.
 */
class FluentDockBackground(private val view: View, dark: Boolean) : Drawable() {

    private val density = view.resources.displayMetrics.density
    private val radius = 12f * density
    private val marginH = 10f * density
    private val marginV = 6f * density
    private val rect = RectF()

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (dark) 0xC0262626.toInt() else 0xC0F5F5F5.toInt()
    }
    private val luminosity = Paint(Paint.ANTI_ALIAS_FLAG)
    private val luminosityTop = if (dark) 0x14FFFFFF else 0x33FFFFFF
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = density.coerceAtLeast(1f)
        color = if (dark) 0x1FFFFFFF else 0x14000000
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        rect.set(
            (b.left + view.paddingLeft - marginH).coerceAtLeast(b.left + marginH),
            (b.top + view.paddingTop - marginV).coerceAtLeast(b.top.toFloat()),
            (b.right - view.paddingRight + marginH).coerceAtMost(b.right - marginH),
            (b.bottom - view.paddingBottom + marginV).coerceAtMost(b.bottom.toFloat()),
        )
        if (rect.width() <= 0 || rect.height() <= 0) return
        canvas.drawRoundRect(rect, radius, radius, fill)
        luminosity.shader = LinearGradient(
            0f,
            rect.top,
            0f,
            rect.bottom,
            luminosityTop,
            0x00FFFFFF,
            Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(rect, radius, radius, luminosity)
        val half = stroke.strokeWidth / 2
        rect.inset(half, half)
        canvas.drawRoundRect(rect, radius, radius, stroke)
    }

    override fun setAlpha(alpha: Int) {
        fill.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fill.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
