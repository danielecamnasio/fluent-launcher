/*
 * Copyright 2021, Lawnchair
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

package app.lawnchair.ui.preferences.destinations

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Process
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.getSystemService
import app.lawnchair.LawnchairApp
import app.lawnchair.LawnchairLauncher
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences.observeAsState
import app.lawnchair.preferences.preferenceManager
import app.lawnchair.preferences2.firstCached
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.ui.OverflowMenuGrouped
import app.lawnchair.ui.preferences.components.AnnouncementPreference
import app.lawnchair.ui.preferences.components.controls.PreferenceCategory
import app.lawnchair.ui.preferences.components.controls.WarningPreference
import app.lawnchair.ui.preferences.components.layout.ClickableIcon
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import app.lawnchair.ui.preferences.components.layout.PreferenceTemplate
import app.lawnchair.ui.preferences.components.layout.ProvideDescriptionTextStyle
import app.lawnchair.ui.preferences.data.liveinfo.SyncLiveInformation
import app.lawnchair.ui.preferences.navigation.About
import app.lawnchair.ui.preferences.navigation.AppDrawer
import app.lawnchair.ui.preferences.navigation.BackupAndRestore
import app.lawnchair.ui.preferences.navigation.DebugMenu
import app.lawnchair.ui.preferences.navigation.ExperimentalFeatures
import app.lawnchair.ui.preferences.navigation.Folders
import app.lawnchair.ui.preferences.navigation.General
import app.lawnchair.ui.preferences.navigation.Gestures
import app.lawnchair.ui.preferences.navigation.HomeScreen
import app.lawnchair.ui.preferences.navigation.PreferenceRootRoute
import app.lawnchair.ui.preferences.navigation.Quickstep
import app.lawnchair.ui.preferences.navigation.Search
import app.lawnchair.ui.preferences.navigation.Smartspace
import app.lawnchair.ui.preferences.navigation.Themes
import app.lawnchair.ui.util.addIf
import app.lawnchair.util.isDefaultLauncher
import app.lawnchair.util.restartLauncher
import com.android.launcher3.BuildConfig
import com.android.launcher3.R
import com.android.launcher3.util.MSDLPlayerWrapper
import com.google.android.msdl.data.model.MSDLToken

@Composable
fun PreferencesDashboard(
    currentRoute: PreferenceRootRoute,
    onNavigate: (PreferenceRootRoute) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    SyncLiveInformation()
    val prefs = preferenceManager()
    val prefs2 = preferenceManager2()

    val aboutDescrption = if (prefs.hideVersionInfo.get()) {
        prefs.pseudonymVersion.get()
    } else {
        "${context.getString(R.string.derived_app_name)} ${BuildConfig.MAJOR_VERSION}"
    }

    PreferenceLayout(
        label = stringResource(id = R.string.settings),
        modifier = modifier,
        verticalArrangement = Arrangement.Top,
        backArrowVisible = false,
        actions = { PreferencesOverflowMenu(currentRoute = currentRoute, onNavigate = onNavigate) },
    ) {
        AnnouncementPreference()

        if (BuildConfig.APPLICATION_ID.contains("nightly") || BuildConfig.DEBUG) {
            PreferencesDebugWarning()
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (!context.isDefaultLauncher()) {
            PreferencesSetDefaultLauncherWarning()
            Spacer(modifier = Modifier.height(8.dp))
        }

        val deckLayout = prefs2.deckLayout.getAdapter()
        val isSmartspaceEnabled = prefs2.enableSmartspace.firstCached()
        var query by rememberSaveable { mutableStateOf("") }

        // Win Launcher: one flat list, as in Microsoft Launcher, with a search field on top.
        val entries = listOf(
            SettingsEntry(
                label = stringResource(R.string.wl_settings_system),
                description = stringResource(R.string.wl_settings_system_desc),
                iconResource = R.drawable.ic_setting,
                keywords = stringResource(R.string.wl_kw_system),
                onClick = { context.startActivity(Intent(Settings.ACTION_SETTINGS)) },
            ),
            SettingsEntry(
                label = stringResource(R.string.wl_settings_wallpaper),
                description = stringResource(R.string.wl_settings_wallpaper_desc),
                iconResource = R.drawable.ic_wallpaper,
                keywords = stringResource(R.string.wl_kw_wallpaper),
                onClick = { openWallpaperPicker(context) },
            ),
            SettingsEntry(
                label = stringResource(R.string.wl_themes_label),
                description = stringResource(R.string.wl_themes_desc),
                iconResource = R.drawable.ic_palette,
                keywords = stringResource(R.string.wl_kw_themes),
                selected = currentRoute is Themes,
                onClick = { onNavigate(Themes) },
            ),
            SettingsEntry(
                label = stringResource(R.string.general_label),
                description = stringResource(R.string.general_description),
                iconResource = R.drawable.ic_general,
                keywords = stringResource(R.string.wl_kw_general),
                selected = currentRoute is General,
                onClick = { onNavigate(General) },
            ),
            SettingsEntry(
                label = stringResource(R.string.home_screen_label),
                description = stringResource(R.string.home_screen_description),
                iconResource = R.drawable.ic_home_screen,
                keywords = stringResource(R.string.wl_kw_home),
                selected = currentRoute is HomeScreen,
                onClick = { onNavigate(HomeScreen) },
            ),
            SettingsEntry(
                label = stringResource(R.string.app_drawer_label),
                description = stringResource(R.string.app_drawer_description),
                iconResource = R.drawable.ic_apps,
                keywords = stringResource(R.string.wl_kw_drawer),
                visible = !deckLayout.state.value,
                selected = currentRoute is AppDrawer,
                onClick = { onNavigate(AppDrawer) },
            ),
            SettingsEntry(
                label = stringResource(R.string.gestures_label),
                description = stringResource(R.string.gestures_description),
                iconResource = R.drawable.ic_gestures,
                keywords = stringResource(R.string.wl_kw_gestures),
                selected = currentRoute is Gestures,
                onClick = { onNavigate(Gestures) },
            ),
            SettingsEntry(
                label = stringResource(R.string.wl_widget_panel_pref),
                description = stringResource(R.string.wl_widget_panel_pref_desc),
                iconResource = R.drawable.ic_widget,
                keywords = stringResource(R.string.wl_kw_panel),
                onClick = { onNavigate(HomeScreen) },
            ),
            SettingsEntry(
                label = stringResource(R.string.smartspace_widget),
                description = stringResource(R.string.smartspace_widget_description),
                iconResource = if (isSmartspaceEnabled) R.drawable.ic_smartspace else R.drawable.ic_smartspace_off,
                keywords = stringResource(R.string.wl_kw_smartspace),
                selected = currentRoute is Smartspace,
                onClick = { onNavigate(Smartspace) },
            ),
            SettingsEntry(
                label = stringResource(R.string.search_bar_label),
                description = stringResource(R.string.drawer_search_description),
                iconResource = R.drawable.ic_search,
                keywords = stringResource(R.string.wl_kw_search),
                selected = currentRoute is Search,
                onClick = { onNavigate(Search()) },
            ),
            SettingsEntry(
                label = stringResource(R.string.folders_label),
                description = stringResource(R.string.folders_description),
                iconResource = R.drawable.ic_folder,
                keywords = stringResource(R.string.wl_kw_folders),
                selected = currentRoute is Folders,
                onClick = { onNavigate(Folders) },
            ),
            SettingsEntry(
                label = stringResource(R.string.quickstep_label),
                description = stringResource(R.string.quickstep_description),
                iconResource = R.drawable.ic_quickstep,
                keywords = stringResource(R.string.wl_kw_recents),
                visible = LawnchairApp.isRecentsEnabled || BuildConfig.DEBUG,
                selected = currentRoute is Quickstep,
                onClick = { onNavigate(Quickstep) },
            ),
            SettingsEntry(
                label = stringResource(R.string.backup_and_restore_label),
                description = stringResource(R.string.backup_and_restore_description),
                iconResource = R.drawable.backup_restore,
                keywords = stringResource(R.string.wl_kw_backup),
                selected = currentRoute is BackupAndRestore,
                onClick = { onNavigate(BackupAndRestore) },
            ),
            SettingsEntry(
                label = stringResource(R.string.about_label),
                description = aboutDescrption,
                iconResource = R.drawable.ic_about,
                keywords = stringResource(R.string.wl_kw_about),
                selected = currentRoute is About,
                onClick = { onNavigate(About) },
            ),
        )

        SettingsSearchField(
            query = query,
            onQueryChange = { query = it },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )

        val shown = entries.filter { it.visible && it.matches(query) }
        PreferenceGroup {
            shown.forEach { entry ->
                PreferenceCategory(
                    label = entry.label,
                    description = entry.description,
                    iconResource = entry.iconResource,
                    onNavigate = entry.onClick,
                    isSelected = entry.selected,
                )
            }
        }
        if (shown.isEmpty()) {
            Text(
                text = stringResource(R.string.wl_settings_search_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
            )
        }
    }
}

private class SettingsEntry(
    val label: String,
    val description: String?,
    val iconResource: Int,
    val keywords: String,
    val onClick: () -> Unit,
    val visible: Boolean = true,
    val selected: Boolean = false,
) {
    fun matches(query: String): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return true
        return q.split(' ').filter { it.isNotBlank() }.all { word ->
            label.contains(word, ignoreCase = true) ||
                description.orEmpty().contains(word, ignoreCase = true) ||
                keywords.contains(word, ignoreCase = true)
        }
    }
}

@Composable
private fun SettingsSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(colors.surfaceContainerHighest)
            .padding(horizontal = 16.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.wl_ic_search),
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    text = stringResource(R.string.wl_settings_search_hint),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                cursorBrush = SolidColor(colors.primary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            Icon(
                painter = painterResource(R.drawable.ic_remove_no_shadow),
                contentDescription = stringResource(R.string.wl_settings_search_clear),
                tint = colors.onSurfaceVariant,
                modifier = Modifier
                    .size(20.dp)
                    .clickable { onQueryChange("") },
            )
        }
    }
}

private fun openWallpaperPicker(context: Context) {
    val intent = Intent(Intent.ACTION_SET_WALLPAPER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching {
        context.startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

@Composable
fun RowScope.PreferencesOverflowMenu(
    currentRoute: PreferenceRootRoute,
    onNavigate: (PreferenceRootRoute) -> Unit,
    modifier: Modifier = Modifier,
) {
    val enableDebug by preferenceManager().enableDebugMenu.observeAsState()
    val highlightColor = MaterialTheme.colorScheme.surfaceColorAtElevation(4.dp)
    val highlightShape = MaterialTheme.shapes.large

    if (enableDebug) {
        ClickableIcon(
            imageVector = Icons.Rounded.Build,
            onClick = { onNavigate(DebugMenu) },
            modifier = Modifier.addIf(currentRoute == DebugMenu) {
                Modifier
                    .clip(highlightShape)
                    .background(highlightColor)
            },
        )
    }
    val context = LocalContext.current

    OverflowMenuGrouped(
        modifier = modifier.addIf(
            listOf(ExperimentalFeatures).any {
                currentRoute == it
            },
        ) {
            Modifier
                .clip(highlightShape)
                .background(highlightColor)
        },
    ) {
        DropdownMenuGroup(
            shapes = MenuDefaults.groupShape(0, 1),
        ) {
            DropdownMenuItem(
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_about),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                onClick = {
                    openAppInfo(context)
                    hideMenu()
                },
                text = {
                    Text(text = stringResource(id = R.string.app_info_drop_target_label))
                },
            )
            DropdownMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                onClick = {
                    restartLauncher(context)
                    hideMenu()
                },
                text = {
                    Text(text = stringResource(id = R.string.debug_restart_launcher))
                },
            )
            DropdownMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Science,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                onClick = {
                    onNavigate(ExperimentalFeatures)
                    hideMenu()
                },
                text = {
                    Text(text = stringResource(id = R.string.experimental_features_label))
                },
            )
        }

        Spacer(Modifier.height(MenuDefaults.GroupSpacing))
    }
}

@Composable
fun PreferencesDebugWarning(
    modifier: Modifier = Modifier,
) {
    WarningPreference(
        // Don't move to strings.xml, no need to translate this warning
        text = "You are using a development build, which may contain bugs and broken features. Use at your own risk!",
        modifier = modifier.padding(horizontal = 16.dp),
        standalone = true,
        colors = ListItemDefaults.segmentedColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
        ),
    )
}

@Composable
fun PreferencesSetDefaultLauncherWarning(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val mMSDLPlayerWrapper = MSDLPlayerWrapper.INSTANCE.get(context)
    Surface(
        modifier = modifier.padding(horizontal = 16.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        PreferenceTemplate(
            modifier = Modifier,
            onClick = {
                mMSDLPlayerWrapper.playToken(MSDLToken.TAP_MEDIUM_EMPHASIS)
                Intent(Settings.ACTION_HOME_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .let { context.startActivity(it) }
                (context as? Activity)?.finish()
            },
            title = {
                ProvideDescriptionTextStyle {
                    Text(
                        text = stringResource(id = R.string.set_default_launcher_tip),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            startWidget = {
                Icon(
                    imageVector = Icons.Rounded.TipsAndUpdates,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    contentDescription = null,
                )
            },
        )
    }
}

fun openAppInfo(context: Context) {
    val launcherApps = context.getSystemService<LauncherApps>()
    val componentName = ComponentName(context, LawnchairLauncher::class.java)
    launcherApps?.startAppDetailsActivity(componentName, Process.myUserHandle(), null, null)
}
