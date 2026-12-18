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

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.lawnchair.ui.theme.EdgeToEdge
import app.lawnchair.ui.theme.LawnchairTheme
import app.winlauncher.fluent.FluentRadius
import com.android.launcher3.R
import com.google.accompanist.drawablepainter.rememberDrawablePainter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One installable widget as shown in the picker. */
private class WidgetEntry(
    val info: AppWidgetProviderInfo,
    val label: String,
    val appLabel: String,
    val appIcon: Drawable?,
    val preview: Drawable?,
    val spanX: Int,
    val spanY: Int,
)

/**
 * Fluent styled widget picker for the widget panel. It also runs the Android flow that
 * binds the widget (asking the user for permission when needed) and opens the widget's
 * own configuration screen.
 */
class WidgetPickerActivity : ComponentActivity() {

    private val store by lazy { WidgetPanelStore.get(this) }
    private val appWidgetManager by lazy { AppWidgetManager.getInstance(this) }
    private var pendingId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingId = savedInstanceState?.getInt(KEY_PENDING_ID, pendingId) ?: pendingId

        setContent {
            LawnchairTheme {
                EdgeToEdge()
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    PickerScreen(
                        loadWidgets = ::loadWidgets,
                        onPick = ::onWidgetPicked,
                        onBack = ::finish,
                    )
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_PENDING_ID, pendingId)
    }

    private fun loadWidgets(): List<WidgetEntry> {
        val pm = packageManager
        val density = resources.displayMetrics.densityDpi
        return appWidgetManager.getInstalledProvidersForProfile(Process.myUserHandle())
            .mapNotNull { info ->
                runCatching {
                    val appInfo = pm.getApplicationInfo(info.provider.packageName, 0)
                    val (spanX, spanY) = spanOf(info)
                    WidgetEntry(
                        info = info,
                        label = info.loadLabel(pm) ?: info.provider.className,
                        appLabel = pm.getApplicationLabel(appInfo).toString(),
                        appIcon = pm.getApplicationIcon(appInfo),
                        preview = info.loadPreviewImage(this, density) ?: info.loadIcon(this, density),
                        spanX = spanX,
                        spanY = spanY,
                    )
                }.getOrNull()
            }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, WidgetEntry::appLabel).thenBy(WidgetEntry::label))
    }

    private fun spanOf(info: AppWidgetProviderInfo): Pair<Int, Int> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellWidth > 0 && info.targetCellHeight > 0) {
            return info.targetCellWidth to info.targetCellHeight
        }
        val density = resources.displayMetrics.density
        fun cells(px: Int) = (((px / density) + 30) / 70).toInt().coerceAtLeast(1)
        return cells(info.minWidth) to cells(info.minHeight)
    }

    private fun onWidgetPicked(info: AppWidgetProviderInfo) {
        val id = store.host.allocateAppWidgetId()
        pendingId = id
        val bound = runCatching {
            appWidgetManager.bindAppWidgetIdIfAllowed(id, info.profile, info.provider, null)
        }.getOrDefault(false)
        if (bound) {
            configureOrCommit()
            return
        }
        val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
        @Suppress("DEPRECATION")
        runCatching { startActivityForResult(intent, REQUEST_BIND) }.onFailure { fail() }
    }

    private fun configureOrCommit() {
        val info = appWidgetManager.getAppWidgetInfo(pendingId) ?: return fail()
        val needsConfigure = info.configure != null &&
            (
                Build.VERSION.SDK_INT < Build.VERSION_CODES.P ||
                    info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL == 0
                )
        if (needsConfigure) {
            runCatching {
                store.host.startAppWidgetConfigureActivityForResult(this, pendingId, 0, REQUEST_CONFIGURE, null)
            }.onFailure { fail() }
        } else {
            commit(info)
        }
    }

    private fun commit(info: AppWidgetProviderInfo) {
        val density = resources.displayMetrics.density
        val heightDp = (info.minHeight / density).toInt().coerceAtLeast(WidgetPanelStore.MIN_HEIGHT_DP + 40)
        store.add(pendingId, heightDp)
        pendingId = AppWidgetManager.INVALID_APPWIDGET_ID
        finish()
    }

    private fun fail() {
        if (pendingId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            runCatching { store.host.deleteAppWidgetId(pendingId) }
            pendingId = AppWidgetManager.INVALID_APPWIDGET_ID
        }
        Toast.makeText(this, R.string.wl_widget_picker_failed, Toast.LENGTH_SHORT).show()
    }

    @Deprecated("Uses the platform widget binding APIs, which are result based")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (pendingId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        when (requestCode) {
            REQUEST_BIND -> if (resultCode == RESULT_OK) configureOrCommit() else cancelPending()

            REQUEST_CONFIGURE -> {
                val info = appWidgetManager.getAppWidgetInfo(pendingId)
                if (resultCode == RESULT_OK && info != null) commit(info) else cancelPending()
            }
        }
    }

    private fun cancelPending() {
        runCatching { store.host.deleteAppWidgetId(pendingId) }
        pendingId = AppWidgetManager.INVALID_APPWIDGET_ID
    }

    companion object {
        private const val KEY_PENDING_ID = "pending_id"
        private const val REQUEST_BIND = 1
        private const val REQUEST_CONFIGURE = 2
    }
}

@Composable
private fun PickerScreen(
    loadWidgets: () -> List<WidgetEntry>,
    onPick: (AppWidgetProviderInfo) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var widgets by remember { mutableStateOf<List<WidgetEntry>?>(null) }
    var query by remember { mutableStateOf("") }
    val currentLoadWidgets by rememberUpdatedState(loadWidgets)
    LaunchedEffect(Unit) {
        widgets = withContext(Dispatchers.IO) { currentLoadWidgets() }
    }

    Column(modifier = modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_back), contentDescription = null)
            }
            Text(
                text = stringResource(R.string.wl_widget_picker_title),
                style = MaterialTheme.typography.headlineSmall,
            )
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            placeholder = { Text(stringResource(R.string.wl_widget_picker_search)) },
            shape = RoundedCornerShape(FluentRadius.Control),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        )
        Spacer(Modifier.height(8.dp))

        val all = widgets
        if (all == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }
        val filtered = all.filter {
            query.isBlank() || it.label.contains(query, true) || it.appLabel.contains(query, true)
        }
        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.wl_widget_picker_empty), style = MaterialTheme.typography.bodyMedium)
            }
            return@Column
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            filtered.groupBy { it.appLabel }.forEach { (app, entries) ->
                item(key = "header_$app") { AppHeader(app, entries.first().appIcon) }
                items(entries, key = { it.info.provider.flattenToString() }) { entry ->
                    WidgetCard(entry, onClick = { onPick(entry.info) })
                }
            }
        }
    }
}

@Composable
private fun AppHeader(label: String, icon: Drawable?, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.padding(top = 16.dp, bottom = 4.dp),
    ) {
        if (icon != null) {
            Image(rememberDrawablePainter(icon), contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
        }
        Text(label, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun WidgetCard(entry: WidgetEntry, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(FluentRadius.Overlay),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(FluentRadius.Overlay))
            .clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(12.dp)) {
            entry.preview?.let {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                        .clip(RoundedCornerShape(FluentRadius.Control)),
                ) {
                    Image(
                        painter = rememberDrawablePainter(it),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.heightIn(max = 180.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
            Text(entry.label, style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(R.string.wl_widget_picker_size, entry.spanX, entry.spanY),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
