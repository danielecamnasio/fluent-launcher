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

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Intent
import android.view.View
import android.view.animation.PathInterpolator
import app.lawnchair.ui.preferences.PreferenceActivity
import app.lawnchair.ui.theme.getAccentColor
import com.android.launcher3.InsettableFrameLayout
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherState
import com.android.launcher3.R
import com.android.launcher3.util.Themes
import com.android.systemui.plugins.shared.LauncherOverlayManager
import com.android.systemui.plugins.shared.LauncherOverlayManager.LauncherOverlay
import com.android.systemui.plugins.shared.LauncherOverlayManager.LauncherOverlayCallbacks
import kotlin.math.abs

/**
 * In-process "minus one" page: swiping right from the first home screen page reveals the
 * [WidgetPanelView]. Replaces the external feed bridge used by Lawnchair.
 */
class WidgetPanelOverlay(private val launcher: Launcher) :
    LauncherOverlayManager,
    LauncherOverlay,
    WidgetPanelView.Callbacks {

    private val store = WidgetPanelStore.get(launcher)
    private var overlayCallbacks: LauncherOverlayCallbacks? = null
    private var panel: WidgetPanelView? = null
    private var animator: ValueAnimator? = null
    private var progress = 0f
    private var flingVelocity = 0f
    private var attached = false
    private var enabled = true

    val isOpen: Boolean get() = progress > 0f

    fun setEnabled(enable: Boolean) {
        if (enabled == enable) return
        enabled = enable
        if (attached) applyEnabled()
    }

    private fun applyEnabled() {
        if (!enabled) hideOverlay(0)
        launcher.setLauncherOverlay(if (enabled) this else null)
    }

    // region LauncherOverlayManager
    override fun onAttachedToWindow() {
        attached = true
        applyEnabled()
    }

    override fun onDetachedFromWindow() {
        attached = false
    }

    override fun openOverlay() {
        if (!enabled) return
        ensurePanel()
        animateTo(1f, OPEN_DURATION)
    }

    override fun hideOverlay(duration: Int) {
        if (panel == null || progress == 0f) return
        animateTo(0f, duration.toLong())
    }

    override fun onActivityStarted() {
        runCatching { store.host.startListening() }
    }

    override fun onActivityStopped() {
        runCatching { store.host.stopListening() }
    }

    override fun onActivityDestroyed() {
        animator?.cancel()
        panel?.let { (it.parent as? android.view.ViewGroup)?.removeView(it) }
        panel = null
    }
    // endregion

    // region LauncherOverlay (driven by the workspace edge effect)
    override fun onScrollInteractionBegin() {
        animator?.cancel()
        flingVelocity = 0f
        ensurePanel()
    }

    override fun onScrollChange(progress: Float, rtl: Boolean) {
        setProgress(progress)
    }

    override fun onScrollInteractionEnd() {
        val open = flingVelocity > FLING_VELOCITY ||
            (flingVelocity > -FLING_VELOCITY && progress > OPEN_THRESHOLD)
        animateTo(if (open) 1f else 0f, SETTLE_DURATION)
    }

    override fun onFlingVelocity(velocity: Float) {
        flingVelocity = velocity
    }

    override fun setOverlayCallbacks(callbacks: LauncherOverlayCallbacks?) {
        overlayCallbacks = callbacks
    }
    // endregion

    // region WidgetPanelView.Callbacks
    override fun onPanelDrag(progress: Float) {
        animator?.cancel()
        setProgress(progress)
    }

    override fun onPanelDragEnd(open: Boolean) {
        animateTo(if (open) 1f else 0f, SETTLE_DURATION)
    }

    override fun onAddWidget() {
        launcher.startActivity(
            Intent(launcher, WidgetPickerActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    override fun onOpenSearch() {
        hideOverlay(false)
        val searchUiManager = launcher.appsView.searchUiManager
        searchUiManager.setDirectFocus(true)
        searchUiManager.editText?.showKeyboard()
        launcher.stateManager.goToState(LauncherState.ALL_APPS, true)
    }

    override fun onOpenSettings() {
        launcher.startActivity(Intent(launcher, PreferenceActivity::class.java))
    }
    // endregion

    private fun ensurePanel(): WidgetPanelView {
        panel?.let { return it }
        val isDark = Themes.getAttrBoolean(launcher, R.attr.isMainColorDark)
        val view = WidgetPanelView(launcher, isDark, launcher.getAccentColor(isDark), this)
        view.visibility = View.GONE
        val lp = InsettableFrameLayout.LayoutParams(
            InsettableFrameLayout.LayoutParams.MATCH_PARENT,
            InsettableFrameLayout.LayoutParams.MATCH_PARENT,
        )
        launcher.rootView.addView(view, lp)
        panel = view
        return view
    }

    private fun setProgress(value: Float) {
        progress = value.coerceIn(0f, 1f)
        val view = panel ?: return
        val width = launcher.rootView.width.takeIf { it > 0 } ?: view.resources.displayMetrics.widthPixels
        view.translationX = -(1f - progress) * width
        view.alpha = 0.6f + 0.4f * progress
        if (progress > 0f) {
            view.visibility = View.VISIBLE
        } else {
            view.visibility = View.GONE
            view.resetState()
        }
        overlayCallbacks?.onOverlayScrollChanged(progress)
    }

    private fun animateTo(target: Float, duration: Long) {
        animator?.cancel()
        if (duration <= 0 || abs(progress - target) < 0.001f) {
            setProgress(target)
            return
        }
        animator = ValueAnimator.ofFloat(progress, target).apply {
            this.duration = (duration * abs(progress - target)).toLong().coerceAtLeast(MIN_DURATION)
            // Fluent "fast out, slow in" decelerate curve
            interpolator = PathInterpolator(0f, 0f, 0f, 1f)
            addUpdateListener { setProgress(it.animatedValue as Float) }
            addListener(
                object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        animator = null
                    }
                },
            )
            start()
        }
    }

    companion object {
        private const val FLING_VELOCITY = 1000f
        private const val OPEN_THRESHOLD = 0.35f
        private const val OPEN_DURATION = 300L
        private const val SETTLE_DURATION = 300L
        private const val MIN_DURATION = 120L
    }
}
