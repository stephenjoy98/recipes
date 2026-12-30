package io.github.stephenjoy98.recipes.ui

import io.github.stephenjoy98.common.localization.LocalizationTiles
import io.github.stephenjoy98.common.ui.*

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.stephenjoy98.common.haptics.*
import io.github.stephenjoy98.common.settings.*
import io.github.stephenjoy98.common.settings.AccountPage
import io.github.stephenjoy98.common.ui.LocalDockInset
import io.github.stephenjoy98.recipes.BuildConfig
import io.github.stephenjoy98.recipes.cloud.Account
import io.github.stephenjoy98.recipes.cloud.FirebaseGate
import io.github.stephenjoy98.recipes.cloud.SyncWorker
import io.github.stephenjoy98.recipes.data.Prefs
import io.github.stephenjoy98.recipes.data.ThemeMode
import kotlinx.coroutines.launch

/** Settings: a short list of sections, each with a page of its own. app-common's [SettingsTree] decides their order. */
@Composable
fun SettingsScreen(onBack: () -> Unit, open: (Page) -> Unit) {
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val user by Account.user.collectAsStateWithLifecycle()
    val possible = remember { FirebaseGate.isConfigured(context) }
    PageScaffold("Settings", onBack, snackbar) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            SettingsTree(
                "Cookbook Recipes", BuildConfig.VERSION_NAME, updateStatus(), updateWaiting(),
                onLook = { open(Page.Look) }, onLocalization = { open(Page.Localization) }, onUpdates = { open(Page.Updates) }, onAbout = { open(Page.About) },
                account = {
                    val u = user
                    if (u != null) SignedInRow(u.displayName, u.email, u.photoUrl?.toString(), "Backup") { open(Page.Account) }
                    else SignInRow(possible, "To back up your recipes", snackbar, { Account.signIn(it) }) {
                        SyncWorker.runNow(context, changed = true)
                        open(Page.Account)
                    }
                },
            )
            Spacer(Modifier.height(24.dp + LocalDockInset.current))
        }
    }
}

/** A page inside Settings: a title, a back arrow and tiles that scroll. */
@Composable
fun SettingsPage(title: String, onBack: () -> Unit, snackbar: SnackbarHostState? = null, content: @Composable ColumnScope.() -> Unit) =
    PageScaffold(title, onBack, snackbar) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp), content = content)
    }

/** Look and feel: app-common's tiles, the same in every app. */
@Composable
fun LookScreen(onBack: () -> Unit) = SettingsPage("Look and feel", onBack) {
    val theme by Prefs.theme.collectAsStateWithLifecycle()
    val wallpaper by Prefs.dynamicColor.collectAsStateWithLifecycle()
    val expressive by Prefs.expressive.collectAsStateWithLifecycle()
    SettingsGroup(null) {
        lookTiles(
            ThemeOption.valueOf(theme.name), { Prefs.setTheme(ThemeMode.valueOf(it.name)) },
            wallpaper, Prefs::setDynamicColor, expressive, Prefs::setExpressive,
        )
    }
}

/** Localization: how dates are written, and whether my other apps have the same (app-common). */
@Composable
fun LocalizationScreen(onBack: () -> Unit) = SettingsPage("Localization", onBack) {
    LocalizationTiles("Cookbook Recipes")
}

/** The account: who's signed in, and all that comes with it. app-common's page, the same in every app. */
@Composable
fun AccountScreen(onBack: () -> Unit, open: (Page) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val user = Account.user.collectAsStateWithLifecycle().value
    val last by Prefs.lastBackup.collectAsStateWithLifecycle()
    // Signed out, here or elsewhere.
    LaunchedEffect(user == null) { if (user == null) onBack() }
    SettingsPage("", onBack) {
        if (user != null) AccountPage(
            true, user.displayName, user.email, user.photoUrl?.toString(), last, onBackup = { open(Page.Backup) },
            stays = "Recipes stay on this phone", onSignOut = { scope.launch { Account.signOut(context) } },
        )
    }
}
