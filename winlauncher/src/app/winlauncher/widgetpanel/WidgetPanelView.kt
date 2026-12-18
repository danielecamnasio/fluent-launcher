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
import android.app.AlertDialog
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.os.Bundle
import android.text.TextUtils
import android.util.SizeF
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextClock
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import com.android.launcher3.Insettable
import com.android.launcher3.R
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.ceil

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
        fun onOpenSearch()
        fun onOpenSettings()
    }

    private val store = WidgetPanelStore.get(context)
    private val appWidgetManager = AppWidgetManager.getInstance(context)
    private val hostViews = mutableMapOf<Int, AppWidgetHostView>()
    private val storeListener: () -> Unit = { post { rebuildList() } }

    private val textPrimary = if (isDark) Color.WHITE else 0xE4000000.toInt()
    private val textSecondary = if (isDark) 0xC5FFFFFF.toInt() else 0x9E000000.toInt()

    // Dim the wallpaper behind the widget feed.
    private val scrimTop = if (isDark) 0x8C000000.toInt() else 0x8CF3F3F3.toInt()
    private val scrimBottom = if (isDark) 0xD9000000.toInt() else 0xD9F3F3F3.toInt()
    private val cardColor = if (isDark) 0xF52B2B2B.toInt() else 0xF5FFFFFF.toInt()
    private val cardStroke = if (isDark) 0x14FFFFFF else 0x0F000000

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
    private val greeting: TextView

    // Swipe-to-close tracking
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var dragging = false
    private var velocityTracker: VelocityTracker? = null

    init {
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(scrimTop, scrimBottom),
        )
        isClickable = true
        addView(scrollView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        content.setPadding(dp(8), dp(12), dp(8), dp(24))

        // Header: avatar, greeting with the date, search and settings.
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(4), 0, dp(16))
        }
        header.addView(
            ImageView(context).apply {
                setImageResource(R.drawable.wl_ic_person)
                imageTintList = ColorStateList.valueOf(if (isDark) Color.BLACK else Color.WHITE)
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                setPadding(dp(8), dp(8), dp(8), dp(8))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(accentColor)
                }
            },
            LinearLayout.LayoutParams(dp(40), dp(40)),
        )
        val titles = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, dp(8), 0)
        }
        greeting = TextView(context).apply {
            textSize = 20f
            applyFont(600)
            setTextColor(textPrimary)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        titles.addView(greeting)
        titles.addView(
            TextClock(context).apply {
                format12Hour = "EEEE d MMMM · h:mm"
                format24Hour = "EEEE d MMMM · HH:mm"
                textSize = 13f
                applyFont(400)
                setTextColor(textSecondary)
            },
        )
        header.addView(titles, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        header.addView(iconButton(R.drawable.wl_ic_search, R.string.wl_widget_panel_search) { callbacks.onOpenSearch() })
        header.addView(iconButton(R.drawable.wl_ic_settings, R.string.wl_widget_panel_settings) { callbacks.onOpenSettings() })
        content.addView(header)
        content.addView(list)
        list.addOnLayoutChangeListener { _, left, _, right, _, oldLeft, _, oldRight, _ ->
            if (right - left != oldRight - oldLeft) post { rebuildList() }
        }
        updateGreeting()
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

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE) updateGreeting()
    }

    override fun setInsets(insets: Rect) {
        scrollView.setPadding(insets.left, insets.top, insets.right, insets.bottom)
    }

    /** Scrolls back to the top, used when the panel is closed. */
    fun resetState() {
        scrollView.scrollTo(0, 0)
    }

    private fun updateGreeting() {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        greeting.setText(
            when (hour) {
                in 5..11 -> R.string.wl_greeting_morning
                in 12..17 -> R.string.wl_greeting_afternoon
                else -> R.string.wl_greeting_evening
            },
        )
    }

    fun rebuildList() {
        list.removeAllViews()
        val widgets = store.load()
        val alive = widgets.map { it.id }.toSet()
        hostViews.keys.filter { it !in alive }.forEach { hostViews.remove(it) }

        widgets.forEachIndexed { index, widget ->
            val info = appWidgetManager.getAppWidgetInfo(widget.id)
            val title = info?.loadLabel(context.packageManager)
                ?: context.getString(R.string.wl_widget_panel_title)
            list.addView(sectionHeader(title) { anchor -> showWidgetMenu(anchor, widget, index, widgets.size, info) })
            if (info == null) {
                list.addView(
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
                val ranges = sizeRanges(info)
                val widthDp = widget.widthDp.takeIf { it > 0 } ?: naturalWidth(info)
                val actualWidth = widthDp.coerceIn(ranges.width)
                val actualHeight = widget.heightDp.coerceIn(ranges.height)
                // No card, fixed cell, outline, or mask: render each widget at its own size.
                list.addView(
                    hostView,
                    LinearLayout.LayoutParams(dp(actualWidth), dp(actualHeight)).apply {
                        gravity = Gravity.START
                        bottomMargin = dp(8)
                    },
                )
                updateWidgetSize(hostView, actualWidth, actualHeight)
            }
        }

        list.addView(addWidgetCard(), cardParams())
    }

    private fun availableWidthDp(): Int {
        val pixels = list.width.takeIf { it > 0 } ?: (resources.displayMetrics.widthPixels - dp(16))
        return (pixels / resources.displayMetrics.density).toInt().coerceAtLeast(1)
    }

    private fun dimensionDp(pixels: Int): Int = ceil(pixels / resources.displayMetrics.density).toInt()

    private fun naturalWidth(info: AppWidgetProviderInfo): Int = dimensionDp(info.minWidth).coerceIn(1, availableWidthDp())

    private fun naturalHeight(info: AppWidgetProviderInfo): Int = dimensionDp(info.minHeight).coerceIn(WidgetPanelStore.MIN_HEIGHT_DP, WidgetPanelStore.MAX_HEIGHT_DP)

    private data class SizeRanges(val width: IntRange, val height: IntRange)

    private fun sizeRanges(info: AppWidgetProviderInfo): SizeRanges {
        val widthLimit = availableWidthDp()
        val fixedWidth = naturalWidth(info)
        val fixedHeight = naturalHeight(info)
        val horizontal = info.resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL != 0
        val vertical = info.resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL != 0

        val minWidth = if (horizontal) {
            dimensionDp(info.minResizeWidth.takeIf { it > 0 } ?: info.minWidth).coerceIn(1, widthLimit)
        } else {
            fixedWidth
        }
        val minHeight = if (vertical) {
            dimensionDp(info.minResizeHeight.takeIf { it > 0 } ?: info.minHeight)
                .coerceIn(WidgetPanelStore.MIN_HEIGHT_DP, WidgetPanelStore.MAX_HEIGHT_DP)
        } else {
            fixedHeight
        }
        val maxWidth = if (horizontal) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.maxResizeWidth > 0) {
                dimensionDp(info.maxResizeWidth).coerceIn(minWidth, widthLimit)
            } else {
                widthLimit
            }
        } else {
            fixedWidth
        }
        val maxHeight = if (vertical) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.maxResizeHeight > 0) {
                dimensionDp(info.maxResizeHeight).coerceIn(minHeight, WidgetPanelStore.MAX_HEIGHT_DP)
            } else {
                WidgetPanelStore.MAX_HEIGHT_DP
            }
        } else {
            fixedHeight
        }
        return SizeRanges(minWidth..maxWidth, minHeight..maxHeight)
    }

    private fun updateWidgetSize(hostView: AppWidgetHostView, widthDp: Int, heightDp: Int) {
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

    private fun showResizeDialog(widget: PanelWidget, info: AppWidgetProviderInfo) {
        val ranges = sizeRanges(info)
        val widthDp = (widget.widthDp.takeIf { it > 0 } ?: naturalWidth(info)).coerceIn(ranges.width)
        val heightDp = widget.heightDp.coerceIn(ranges.height)
        val themed = ContextThemeWrapper(
            context,
            if (isDark) android.R.style.Theme_DeviceDefault else android.R.style.Theme_DeviceDefault_Light,
        )
        val controls = LinearLayout(themed).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(12), dp(24), dp(12))
        }
        fun dimensionControl(labelRes: Int, range: IntRange, initial: Int): SeekBar {
            val label = TextView(themed)
            val labelText = context.getString(labelRes)
            label.text = "$labelText: $initial dp"
            controls.addView(label)
            return SeekBar(themed).apply {
                max = range.last - range.first
                progress = initial - range.first
                isEnabled = max > 0
                contentDescription = labelText
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                        label.text = "$labelText: ${range.first + progress} dp"
                    }

                    override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit

                    override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
                })
                controls.addView(this)
            }
        }
        val width = dimensionControl(R.string.wl_widget_width, ranges.width, widthDp)
        val height = dimensionControl(R.string.wl_widget_height, ranges.height, heightDp)
        AlertDialog.Builder(themed)
            .setTitle(R.string.wl_widget_resize)
            .setView(controls)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                store.resize(widget.id, ranges.width.first + width.progress, ranges.height.first + height.progress)
            }
            .show()
    }

    /** A widget label and its contextual controls. */
    private fun sectionHeader(title: CharSequence, onMore: ((View) -> Unit)?): View {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), 0, dp(4))
            minimumHeight = dp(44)
        }
        row.addView(
            TextView(context).apply {
                text = title
                textSize = 15f
                applyFont(500)
                setTextColor(textPrimary)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            },
            LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f),
        )
        if (onMore != null) {
            val more = iconButton(R.drawable.wl_ic_more, R.string.wl_widget_panel_more) {}
            more.setOnClickListener { onMore(it) }
            row.addView(more)
        }
        return row
    }

    private fun showWidgetMenu(anchor: View, widget: PanelWidget, index: Int, count: Int, info: AppWidgetProviderInfo?) {
        val themed = ContextThemeWrapper(
            context,
            if (isDark) android.R.style.Theme_DeviceDefault else android.R.style.Theme_DeviceDefault_Light,
        )
        PopupMenu(themed, anchor, Gravity.END).apply {
            menu.add(0, MENU_UP, 0, R.string.wl_widget_panel_move_up).isEnabled = index > 0
            menu.add(0, MENU_DOWN, 1, R.string.wl_widget_panel_move_down).isEnabled = index < count - 1
            val ranges = info?.let { sizeRanges(it) }
            menu.add(0, MENU_RESIZE, 2, R.string.wl_widget_resize).isEnabled =
                ranges != null && (ranges.width.first < ranges.width.last || ranges.height.first < ranges.height.last)
            menu.add(0, MENU_REMOVE, 3, R.string.wl_widget_panel_remove)
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    MENU_UP -> store.move(widget.id, -1)
                    MENU_DOWN -> store.move(widget.id, 1)
                    MENU_RESIZE -> info?.let { showResizeDialog(widget, it) }
                    MENU_REMOVE -> store.remove(widget.id)
                }
                true
            }
            show()
        }
    }

    private fun addWidgetCard(): View {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            minimumHeight = dp(52)
            val shape = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(cardColor)
                setStroke(dp(1).coerceAtLeast(1), cardStroke)
            }
            background = RippleDrawable(ColorStateList.valueOf(0x33808080), shape, null)
            isClickable = true
            isFocusable = true
            setOnClickListener { callbacks.onAddWidget() }
        }
        row.addView(
            ImageView(context).apply {
                setImageResource(R.drawable.wl_ic_add)
                imageTintList = ColorStateList.valueOf(accentColor)
            },
            LinearLayout.LayoutParams(dp(20), dp(20)),
        )
        row.addView(
            TextView(context).apply {
                setText(R.string.wl_widget_panel_add)
                textSize = 14f
                applyFont(600)
                setTextColor(accentColor)
                setPadding(dp(8), 0, 0, 0)
            },
        )
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(12), 0, 0)
            addView(row, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }
    }

    private fun cardParams() = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
        bottomMargin = dp(4)
    }

    private fun iconButton(icon: Int, label: Int, onClick: () -> Unit) = ImageButton(context).apply {
        setImageResource(icon)
        imageTintList = ColorStateList.valueOf(textPrimary)
        contentDescription = context.getString(label)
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
        private const val MENU_UP = 1
        private const val MENU_DOWN = 2
        private const val MENU_RESIZE = 3
        private const val MENU_REMOVE = 4
    }
}
