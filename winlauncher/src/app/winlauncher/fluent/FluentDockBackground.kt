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
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.view.View

/** A continuous neutral task strip, independent of the wallpaper. */
class FluentDockBackground(private val view: View, dark: Boolean) : Drawable() {

    private val rect = RectF()
    private val density = view.resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (dark) 0xFF101010.toInt() else 0xFFFAFAFA.toInt()
    }
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (dark) 0x22FFFFFF else 0x22000000
        strokeWidth = density
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        rect.set(b)
        canvas.drawRect(rect, fill)
        canvas.drawLine(rect.left, rect.top + density / 2f, rect.right, rect.top + density / 2f, edge)
    }

    override fun setAlpha(alpha: Int) {
        fill.alpha = alpha
        edge.alpha = (alpha * 34 / 255)
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fill.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
