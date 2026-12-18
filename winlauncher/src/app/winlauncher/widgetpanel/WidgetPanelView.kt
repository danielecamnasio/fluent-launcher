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

import android.annotation.SuppressLint
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextClock
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import com.android.launcher3.Insettable
import com.android.launcher3.R
import kotlin.math.abs

/**
 * The widget panel shown left of the first home screen page: a Fluent styled, vertically
 * scrolling list of app widgets with the date and time on top.
 */
@SuppressLint("ViewConstructor")
class WidgetPanelView(
    context: Context,
    private val isDark: Boolean,
    private val accentColor: Int,
    private val callbacks: Callbacks,
) : FrameLayout(context),
    Insettable {

    interface Callbacks {
        fun onPanelDrag(progress: Float)
        fun onPanelDragEnd(open: Boolean)
        fun onAddWidget()
    }

    private val store = WidgetPanelStore.get(context)
    private val appWidgetManager = AppWidgetManager.getInstance(context)
    private val hostViews = mutableMapOf<Int, AppWidgetHostView>()
    private val storeListener: () -> Unit = { post { rebuildList() } }

    private val textPrimary = if (isDark) Color.WHITE else 0xE4000000.toInt()
    private val textSecondary = if (isDark) 0xC5FFFFFF.toInt() else 0x9E000000.toInt()
    private val cardColor = if (isDark) 0xB32B2B2B.toInt() else 0xB3FFFFFF.toInt()
    private val cardStroke = if (isDark) 0x19FFFFFF else 0x0F000000
    private val subtleFill = if (isDark) 0x0FFFFFFF else 0x0A000000
    private val micaColor = if (isDark) 0xD9202020.toInt() else 0xD9F3F3F3.toInt()
    private val onAccent = if (ColorUtils.calculateLuminance(accentColor) > 0.5) Color.BLACK else Color.WHITE

    private val baseFont: Typeface? = runCatching {
        ResourcesCompat.getFont(context, R.font.opensans_variable)
    }.getOrNull()

    private val content = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
    }
    private val scrollView = ScrollView(context).apply {
        isVerticalScrollBarEnabled = false
        overScrollMode = OVER_SCROLL_NEVER
        clipToPadding = false
        addView(content, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }
    private val list = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private val editButton: TextView
    private var editing = false

    // Swipe-to-close tracking
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var dragging = false
    private var velocityTracker: VelocityTracker? = null

    init {
        setBackgroundColor(micaColor)
        isClickable = true
        addView(scrollView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        val side = dp(20)
        content.setPadding(side, dp(24), side, dp(24))

        content.addView(
            TextClock(context).apply {
                format12Hour = "h:mm"
                format24Hour = "HH:mm"
                textSize = 56f
                applyFont(600)
                setTextColor(textPrimary)
                includeFontPadding = false
            },
        )
        content.addView(
            TextClock(context).apply {
                format12Hour = "EEEE d MMMM"
                format24Hour = "EEEE d MMMM"
                textSize = 18f
                applyFont(400)
                setTextColor(textSecondary)
                setPadding(0, dp(4), 0, dp(24))
            },
        )

        val titleRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(12))
        }
        titleRow.addView(
            TextView(context).apply {
                setText(R.string.wl_widget_panel_title)
                textSize = 20f
                applyFont(600)
                setTextColor(textPrimary)
            },
            LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f),
        )
        editButton = textButton(R.string.wl_widget_panel_edit, filled = false) {
            editing = !editing
            updateEditButton()
            rebuildList()
        }
        titleRow.addView(editButton)
        titleRow.addView(
            textButton(R.string.wl_widget_panel_add, filled = true) { callbacks.onAddWidget() },
            LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp(8)
            },
        )
        content.addView(titleRow)
        content.addView(list)
        rebuildList()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        store.addListener(storeListener)
        rebuildList()
    }

    override fun onDetachedFromWindow() {
        store.removeListener(storeListener)
        super.onDetachedFromWindow()
    }

    override fun setInsets(insets: Rect) {
        scrollView.setPadding(insets.left, insets.top, insets.right, insets.bottom)
    }

    /** Leaves edit mode, used when the panel is closed. */
    fun resetState() {
        if (editing) {
            editing = false
            updateEditButton()
            rebuildList()
        }
        scrollView.scrollTo(0, 0)
    }

    fun rebuildList() {
        list.removeAllViews()
        val widgets = store.load()
        val alive = widgets.map { it.id }.toSet()
        hostViews.keys.filter { it !in alive }.forEach { hostViews.remove(it) }

        if (widgets.isEmpty()) {
            list.addView(
                card().apply {
                    addView(
                        TextView(context).apply {
                            setText(R.string.wl_widget_panel_empty)
                            textSize = 14f
                            applyFont(400)
                            setTextColor(textSecondary)
                            setPadding(dp(16), dp(20), dp(16), dp(20))
                        },
                    )
                },
                cardParams(),
            )
            return
        }

        widgets.forEachIndexed { index, widget ->
            val card = card()
            val column = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
            val info = appWidgetManager.getAppWidgetInfo(widget.id)
            if (info == null) {
                column.addView(
                    TextView(context).apply {
                        setText(R.string.wl_widget_panel_unavailable)
                        textSize = 14f
                        applyFont(400)
                        setTextColor(textSecondary)
                        setPadding(dp(16), dp(16), dp(16), dp(16))
                    },
                )
            } else {
                val hostView = hostViews.getOrPut(widget.id) {
                    store.host.createView(context.applicationContext, widget.id, info)
                }
                (hostView.parent as? ViewGroup)?.removeView(hostView)
                hostView.setPadding(0, 0, 0, 0)
                column.addView(
                    hostView,
                    LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(widget.heightDp)),
                )
                updateWidgetSize(hostView, widget.heightDp)
            }
            if (editing) {
                column.addView(editBar(widget.id, index, widgets.size))
            }
            card.addView(column)
            list.addView(card, cardParams())
        }
    }

    private fun updateWidgetSize(hostView: AppWidgetHostView, heightDp: Int) {
        val density = resources.displayMetrics.density
        val widthDp = ((resources.displayMetrics.widthPixels - dp(40)) / density).toInt()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                hostView.updateAppWidgetSize(
                    Bundle(),
                    listOf(SizeF(widthDp.toFloat(), heightDp.toFloat())),
                )
            } else {
                @Suppress("DEPRECATION")
                hostView.updateAppWidgetSize(null, widthDp, heightDp, widthDp, heightDp)
            }
        }
    }

    private fun editBar(id: Int, index: Int, count: Int): View {
        val bar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL or Gravity.END
            setPadding(dp(8), dp(4), dp(8), dp(4))
            background = GradientDrawable().apply { setColor(subtleFill) }
        }
        bar.addView(iconButton(R.drawable.wl_ic_arrow_up, R.string.wl_widget_panel_move_up, index > 0) { store.move(id, -1) })
        bar.addView(iconButton(R.drawable.wl_ic_arrow_down, R.string.wl_widget_panel_move_down, index < count - 1) { store.move(id, 1) })
        bar.addView(iconButton(R.drawable.wl_ic_subtract, R.string.wl_widget_panel_smaller, true) { store.resize(id, -WidgetPanelStore.RESIZE_STEP_DP) })
        bar.addView(iconButton(R.drawable.wl_ic_add, R.string.wl_widget_panel_larger, true) { store.resize(id, WidgetPanelStore.RESIZE_STEP_DP) })
        bar.addView(iconButton(R.drawable.wl_ic_delete, R.string.wl_widget_panel_remove, true) { store.remove(id) })
        return bar
    }

    private fun card() = FrameLayout(context).apply {
        background = GradientDrawable().apply {
            cornerRadius = dp(8).toFloat()
            setColor(cardColor)
            setStroke(dp(1).coerceAtLeast(1), cardStroke)
        }
        clipToOutline = true
    }

    private fun cardParams() = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
        bottomMargin = dp(12)
    }

    private fun textButton(textRes: Int, filled: Boolean, onClick: () -> Unit) = TextView(context).apply {
        setText(textRes)
        textSize = 14f
        applyFont(if (filled) 600 else 400)
        gravity = Gravity.CENTER
        minHeight = dp(36)
        setPadding(dp(14), dp(6), dp(14), dp(6))
        setTextColor(if (filled) onAccent else textPrimary)
        val shape = GradientDrawable().apply {
            cornerRadius = dp(4).toFloat()
            if (filled) {
                setColor(accentColor)
            } else {
                setColor(subtleFill)
                setStroke(dp(1).coerceAtLeast(1), cardStroke)
            }
        }
        background = RippleDrawable(ColorStateList.valueOf(0x33808080), shape, null)
        isClickable = true
        isFocusable = true
        setOnClickListener { onClick() }
    }

    private fun updateEditButton() {
        editButton.setText(if (editing) R.string.wl_widget_panel_done else R.string.wl_widget_panel_edit)
    }

    private fun iconButton(icon: Int, label: Int, enabled: Boolean, onClick: () -> Unit) = ImageButton(context).apply {
        setImageResource(icon)
        imageTintList = ColorStateList.valueOf(textPrimary)
        contentDescription = context.getString(label)
        isEnabled = enabled
        alpha = if (enabled) 1f else 0.35f
        val outValue = TypedValue()
        context.theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, outValue, true)
        setBackgroundResource(outValue.resourceId)
        layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
        setOnClickListener { onClick() }
    }

    // region swipe left to close
    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                dragging = false
            }

            MotionEvent.ACTION_MOVE -> {
                val dx = ev.x - downX
                val dy = ev.y - downY
                if (!dragging && dx < -touchSlop && abs(dx) > abs(dy) * 1.5f) {
                    dragging = true
                    downX = ev.x
                    velocityTracker = VelocityTracker.obtain()
                    return true
                }
            }
        }
        return dragging
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (!dragging) return super.onTouchEvent(ev)
        velocityTracker?.addMovement(ev)
        val dx = (ev.x - downX).coerceAtMost(0f)
        val progress = 1f + dx / width.coerceAtLeast(1)
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> callbacks.onPanelDrag(progress)

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val tracker = velocityTracker
                tracker?.computeCurrentVelocity(1000)
                val velocity = tracker?.xVelocity ?: 0f
                tracker?.recycle()
                velocityTracker = null
                dragging = false
                val close = velocity < -FLING_VELOCITY || (velocity < FLING_VELOCITY && progress < 0.6f)
                callbacks.onPanelDragEnd(open = !close)
            }
        }
        return true
    }
    // endregion

    /** Open Sans is a variable font: the weight is picked through its "wght" axis. */
    private fun TextView.applyFont(weight: Int) {
        baseFont?.let { typeface = it }
        fontVariationSettings = "'wght' $weight"
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val FLING_VELOCITY = 1000f
    }
}
