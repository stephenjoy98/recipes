package io.github.stephenjoy98.recipes.ui

import io.github.stephenjoy98.common.haptics.*
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.stephenjoy98.recipes.BuildConfig
import io.github.stephenjoy98.recipes.R
import io.github.stephenjoy98.recipes.cloud.Account
import io.github.stephenjoy98.recipes.cloud.FirebaseGate
import io.github.stephenjoy98.recipes.data.Prefs
import io.github.stephenjoy98.recipes.data.ThemeMode
import io.github.stephenjoy98.common.settings.*
import io.github.stephenjoy98.common.theme.dynamicColorSupported

/** Settings: Gmail-style tiles from app-common, grouped Look / Your recipes / App. */
@Composable
fun SettingsScreen(onBack: () -> Unit, open: (Page) -> Unit) {
    val context = LocalContext.current
    val theme by Prefs.theme.collectAsStateWithLifecycle()
    val dynamic by Prefs.dynamicColor.collectAsStateWithLifecycle()
    val expressive by Prefs.expressive.collectAsStateWithLifecycle()
    val user by Account.user.collectAsStateWithLifecycle()
    val last by Prefs.lastBackup.collectAsStateWithLifecycle()

    PageScaffold("Settings", onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            SettingsGroup("Look") {
                tile {
                    Column {
                        SettingRow(R.drawable.ic_dark_mode, "Theme")
                        ThemeChoice(theme, Prefs::setTheme)
                    }
                }
                tile {
                    SettingRow(
                        R.drawable.ic_palette, "Colours from wallpaper",
                        if (dynamicColorSupported) "Match your phone's colours" else "Needs Android 12 or later",
                        checked = dynamic && dynamicColorSupported,
                        enabled = dynamicColorSupported,
                        onChecked = Prefs::setDynamicColor,
                    )
                }
                tile {
                    SettingRow(
                        R.drawable.ic_auto_awesome, "Material expressive", "Rounder shapes, bolder type and springier motion",
                        checked = expressive, onChecked = Prefs::setExpressive,
                    )
                }
            }
            SettingsGroup("Feel") { vibrationTile() }
            SettingsGroup("Your recipes") {
                val backupText = when {
                    !FirebaseGate.isConfigured(context) -> "Not set up in this build"
                    user == null -> "Sign in with Google to back up"
                    last == 0L -> "Signed in · not backed up yet"
                    else -> "Backing up to ${user?.email ?: "your Google account"}"
                }
                tile { SettingRow(R.drawable.ic_backup, "Backup", backupText, onClick = { open(Page.Backup) }) }
            }
            SettingsGroup("App") {
                tile { SettingRow(R.drawable.ic_system_update, "Updates", updateStatus(), dot = updateWaiting(), onClick = { open(Page.Updates) }) }
                tile {
                    SettingRow(
                        R.drawable.ic_info, "About Cookbook Recipes", "Version ${BuildConfig.VERSION_NAME}",
                        onClick = { open(Page.About) },
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/**
 * Light · Dark · System segmented buttons, in the same order in every app (Gmail's and Android's order), indented
 * under the Theme row's title inside its tile.
 */
@Composable
fun ThemeChoice(theme: ThemeMode, onPick: (ThemeMode) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(start = 56.dp, end = 16.dp, bottom = 16.dp)) {
        val modes = listOf(ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark", ThemeMode.SYSTEM to "System")
        modes.forEachIndexed { i, (mode, label) ->
            SegmentedButton(
                selected = theme == mode,
                onClick = tapped(Haptic.SELECT) { onPick(mode) },
                shape = SegmentedButtonDefaults.itemShape(i, modes.size),
            ) { Text(label) }
        }
    }
}
