package io.github.stephenjoy98.recipes.ui

import io.github.stephenjoy98.recipes.R
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.AnimatedVisibility
import io.github.stephenjoy98.common.theme.spatialSpring
import io.github.stephenjoy98.common.ui.dockInset
import io.github.stephenjoy98.common.ui.LocalDockInset
import io.github.stephenjoy98.common.ui.DockTab
import io.github.stephenjoy98.common.ui.AppDock
import io.github.stephenjoy98.common.changelog.WhatsNewSheet
import io.github.stephenjoy98.common.ui.PredictiveBackPages
import androidx.compose.animation.core.spring
import androidx.compose.ui.unit.IntOffset
import io.github.stephenjoy98.common.theme.effectsSpring
import io.github.stephenjoy98.common.theme.LocalExpressive
import io.github.stephenjoy98.common.haptics.*

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.stephenjoy98.recipes.BuildConfig
import io.github.stephenjoy98.recipes.cloud.SyncWorker
import io.github.stephenjoy98.common.changelog.Changelog
import io.github.stephenjoy98.recipes.data.Prefs
import io.github.stephenjoy98.common.changelog.Release
import io.github.stephenjoy98.recipes.imports.Draft
import io.github.stephenjoy98.recipes.imports.Importer
import io.github.stephenjoy98.recipes.update.UpdateWorker
import io.github.stephenjoy98.recipes.update.Updater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import androidx.lifecycle.lifecycleScope
import io.github.stephenjoy98.common.sharing.SharedSettings

/** The pages above the recipes list. */
sealed interface Page {
    data class Recipe(val id: String) : Page
    /** The recipe in [Drafts.current]: a new one to review, or one being edited. */
    data object Edit : Page
    data class Original(val id: String) : Page
    data object Settings : Page
    data object Backup : Page
    data object Look : Page
    data object Localization : Page
    data object Account : Page
    data object About : Page
    data object Changelog : Page
    data object Features : Page
    data object Updates : Page

    fun key(): String = when (this) {
        is Recipe -> "recipe:$id"
        is Original -> "original:$id"
        Edit -> "edit"
        Settings -> "settings"
        Backup -> "backup"
        Look -> "look"
        Localization -> "localization"
        Account -> "account"
        About -> "about"
        Changelog -> "changelog"
        Features -> "features"
        Updates -> "updates"
    }

    companion object {
        fun fromKey(key: String): Page? = when {
            key.startsWith("recipe:") -> Recipe(key.removePrefix("recipe:"))
            key.startsWith("original:") -> Original(key.removePrefix("original:"))
            key == "edit" -> if (Drafts.current.value != null) Edit else null
            key == "settings" -> Settings
            key == "backup" -> Backup
            key == "look" -> Look
            key == "localization" -> Localization
            key == "account" -> Account
            key == "about" -> About
            key == "changelog" -> Changelog
            key == "features" -> Features
            key == "updates" -> Updates
            else -> null
        }
    }
}

/** Something to import, from the share sheet or the Add sheet. */
sealed interface ImportRequest {
    data class Link(val url: String) : ImportRequest
    data class Text(val text: String) : ImportRequest
    data class Images(val uris: List<Uri>) : ImportRequest
    data class Pdf(val uri: Uri) : ImportRequest
}

/** The draft on the review/edit screen, and the import being read ("Reading the recipe…"). */
object Drafts {
    val current = MutableStateFlow<Draft?>(null)
    val reading = MutableStateFlow<String?>(null)
    private var job: Job? = null

    fun start(context: Context, request: ImportRequest, onReady: () -> Unit) {
        job?.cancel()
        reading.value = when (request) {
            is ImportRequest.Link -> "Reading the recipe from the page…"
            is ImportRequest.Images -> if (request.uris.size == 1) "Reading the text in the picture…" else "Reading the text in ${request.uris.size} pictures…"
            is ImportRequest.Pdf -> "Reading the PDF…"
            is ImportRequest.Text -> "Reading the recipe…"
        }
        val app = context.applicationContext
        job = CoroutineScope(Dispatchers.Main).launch {
            try {
                val draft = when (request) {
                    is ImportRequest.Link -> Importer.fromLink(app, request.url)
                    is ImportRequest.Images -> Importer.fromImages(app, request.uris)
                    is ImportRequest.Pdf -> Importer.fromPdf(app, request.uri)
                    is ImportRequest.Text -> Importer.fromText(request.text)
                }
                current.value = draft
                Haptics.play(app, Haptic.DONE)
                onReady()
            } finally {
                reading.value = null
            }
        }
    }

    fun cancel() { job?.cancel(); reading.value = null }
}

class MainActivity : ComponentActivity() {
    private var stoppedAt = 0L
    private val requested = mutableStateOf<String?>(null)
    private val shared = mutableStateOf<ImportRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handle(intent)
        setContent {
            RecipesTheme {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    App(requested.value, shared.value) { requested.value = null; shared.value = null }
                    // The winter theme's snow falls in front of everything (app-common; off outside December to February).
                    io.github.stephenjoy98.common.winter.Snowfall()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        intent ?: return
        requested.value = intent.getStringExtra(EXTRA_OPEN)
        shared.value = sharedRequest(intent)
    }

    @Suppress("DEPRECATION")
    private fun sharedRequest(intent: Intent): ImportRequest? {
        val type = intent.type.orEmpty()
        fun stream(): Uri? = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        else intent.getParcelableExtra(Intent.EXTRA_STREAM)
        return when (intent.action) {
            Intent.ACTION_SEND -> when {
                type.startsWith("image/") -> stream()?.let { ImportRequest.Images(listOf(it)) }
                type == "application/pdf" -> stream()?.let { ImportRequest.Pdf(it) }
                else -> {
                    val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
                    val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty()
                    val url = Importer.extractUrl(text)
                    when {
                        url != null && text.length - url.length < 200 -> ImportRequest.Link(url)
                        text.isNotBlank() -> ImportRequest.Text(listOf(subject, text).filter { it.isNotBlank() }.joinToString("\n"))
                        else -> stream()?.let { if (type == "application/pdf") ImportRequest.Pdf(it) else null }
                    }
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                else intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
                uris?.takeIf { it.isNotEmpty() }?.let { ImportRequest.Images(it) }
            }
            Intent.ACTION_VIEW -> intent.data?.takeIf { type == "application/pdf" }?.let { ImportRequest.Pdf(it) }
            else -> null
        }
    }

    override fun onResume() {
        super.onResume()
        Updater.inForeground = true
        // An update still "installing" when you come back means Android's confirmation was missed: offer it again.
        if (Updater.resumeMissedInstall()) UpdatePrompt.offeredThisSession = false
    }

    override fun onPause() {
        super.onPause()
        Updater.inForeground = false
    }

    override fun onStart() {
        super.onStart()
        // Back after a while away counts as opening the app again: a new version may be offered once more.
        if (stoppedAt > 0 && System.currentTimeMillis() - stoppedAt > NEW_SESSION_AFTER_MS) UpdatePrompt.offeredThisSession = false
        UpdateWorker.runNow(this)
        SyncWorker.runNow(this)
        // Settings › Localization: take over a date format chosen in my other apps meanwhile.
        lifecycleScope.launch { SharedSettings.pull(this@MainActivity) }
    }

    override fun onStop() {
        super.onStop()
        stoppedAt = System.currentTimeMillis()
        // An update downloaded while you were using the app installs once you leave it.
        if (Prefs.autoUpdate.value) {
            val app = applicationContext
            CoroutineScope(Dispatchers.IO).launch { Updater.installIfWaiting(app) }
        }
    }

    companion object {
        const val EXTRA_OPEN = "open"
        const val OPEN_UPDATES = "updates"
        private const val NEW_SESSION_AFTER_MS = 30 * 60_000L

        /** A tap target for notifications; each page gets its own request code so their intents stay distinct. */
        fun openIntent(context: Context, page: String?): PendingIntent {
            val intent = Intent(context, MainActivity::class.java)
                .setAction("open.${page ?: "app"}")
                .apply { if (page != null) putExtra(EXTRA_OPEN, page) }
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            return PendingIntent.getActivity(context, (page ?: "app").hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
    }
}

private val stackSaver = listSaver<SnapshotStateList<Page>, String>(
    save = { list -> list.map { it.key() } },
    restore = { keys -> mutableStateListOf<Page>().apply { addAll(keys.mapNotNull(Page::fromKey)) } },
)

@Composable
private fun App(requested: String?, shared: ImportRequest?, onHandled: () -> Unit) {
    val context = LocalContext.current
    val stack = rememberSaveable(saver = stackSaver) { mutableStateListOf() }
    var popping by remember { mutableStateOf(false) }
    var whatsNew by remember { mutableStateOf<List<Release>?>(null) }
    val reading by Drafts.reading.collectAsStateWithLifecycle()
    // Keeps each page's saved state (filter, search, scroll) while it's in the stack, so coming back restores it.
    val saved = rememberSaveableStateHolder()

    fun open(page: Page) {
        popping = false
        if (stack.lastOrNull() != page) stack.add(page)
    }

    fun pop() {
        popping = true
        if (stack.isNotEmpty()) {
            val gone = stack.removeAt(stack.lastIndex)
            if (gone !in stack) saved.removeState(gone.key())
            if (gone == Page.Edit) {
                Drafts.current.value = null
                if (Page.Edit !in stack) Importer.clearDrafts(context)
            }
        }
    }

    /** Replaces the top page (Edit → the saved recipe). */
    fun replace(page: Page) {
        popping = false
        if (stack.isNotEmpty()) {
            val gone = stack.removeAt(stack.lastIndex)
            if (gone !in stack) saved.removeState(gone.key())
        }
        if (stack.lastOrNull() != page) stack.add(page)
    }

    fun import(request: ImportRequest) {
        Drafts.start(context, request) {
            // A share arriving over another review replaces it.
            while (stack.lastOrNull() == Page.Edit) stack.removeAt(stack.lastIndex)
            open(Page.Edit)
        }
    }

    LaunchedEffect(requested, shared) {
        if (requested == MainActivity.OPEN_UPDATES) {
            stack.toList().forEach { saved.removeState(it.key()) }
            stack.clear()
            open(Page.Updates)
        }
        if (shared != null) import(shared)
        if (requested != null || shared != null) onHandled()
    }
    LaunchedEffect(Unit) {
        val last = Prefs.lastSeenVersion
        if (last != null && last != BuildConfig.VERSION_NAME) {
            whatsNew = Changelog.whatsNew(Changelog.load(context), last, BuildConfig.VERSION_NAME).ifEmpty { null }
        }
        Prefs.lastSeenVersion = BuildConfig.VERSION_NAME
    }

    // Predictive back: the page shrinks a little with the gesture, then goes.
    // The pages, with Material 3 expressive motion and predictive back (app-common): the back gesture shrinks the
    // page over the one it goes back to.
    // The pages leave room at the bottom for the dock (app-common), which floats over them.
    CompositionLocalProvider(LocalDockInset provides dockInset()) {
        PredictiveBackPages(
            current = stack.lastOrNull(),
            previous = stack.getOrNull(stack.size - 2),
            canGoBack = stack.isNotEmpty() && reading == null,
            backwards = popping,
            onBack = { pop() },
        ) { page ->
            Box(Modifier.fillMaxSize()) {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    saved.SaveableStateProvider(page?.key() ?: "library") {
                        when (page) {
                            null -> LibraryScreen({ open(it) }, { import(it) }, onNew = { Drafts.current.value = Importer.blank(); open(Page.Edit) })
                            // A page that's animating out may still call back (its recipe or draft just went away):
                            // it only closes itself while it's still on top.
                            is Page.Recipe -> RecipeScreen(page.id, { if (stack.lastOrNull() == page) pop() }, { open(it) })
                            Page.Edit -> EditScreen(onClose = { if (stack.lastOrNull() == Page.Edit) pop() }, onSaved = { id ->
                                SyncWorker.runNow(context, changed = true)
                                // A new recipe opens; an edited one goes back to its page.
                                if (stack.getOrNull(stack.lastIndex - 1) == Page.Recipe(id)) pop() else replace(Page.Recipe(id))
                                Drafts.current.value = null
                            })
                            is Page.Original -> OriginalScreen(page.id, { if (stack.lastOrNull() == page) pop() })
                            Page.Settings -> SettingsScreen({ pop() }, { open(it) })
                            Page.Backup -> BackupScreen({ pop() })
                            Page.Look -> LookScreen({ pop() })
                            Page.Localization -> LocalizationScreen({ pop() })
                            Page.Account -> AccountScreen({ pop() }, { open(it) })
                            Page.About -> AboutScreen({ pop() }, { open(it) })
                            Page.Changelog -> ChangelogScreen({ pop() })
                            Page.Features -> FeaturesScreen({ pop() })
                            Page.Updates -> UpdatesScreen({ pop() })
                        }
                    }
                }
            }
        }
    }
    // app-common's dock, the same in every app: Recipes on the left, Settings on the right. It shows on the first page
    // and on Settings; the pages opened from them have a back arrow instead.
    val onSettings = stack.lastOrNull() == Page.Settings
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            visible = stack.isEmpty() || onSettings,
            enter = slideInVertically(spatialSpring()) { it } + fadeIn(effectsSpring()),
            exit = slideOutVertically(spatialSpring()) { it } + fadeOut(effectsSpring()),
        ) {
            AppDock(
                home = DockTab("Recipes", R.drawable.ic_menu_book),
                settings = DockTab("Settings", R.drawable.ic_settings),
                selected = if (onSettings) 1 else 0,
                onSelect = { i ->
                    if (i == 0) while (stack.isNotEmpty()) pop()
                    else if (!onSettings) { while (stack.isNotEmpty()) pop(); open(Page.Settings) }
                },
            )
        }
    }

    reading?.let { ReadingDialog(it) { Drafts.cancel() } }
    whatsNew?.let { WhatsNewSheet(it) { whatsNew = null } }
    // A newer version slides up on the recipes list, once per session, never over What's new.
    UpdateSheet(onHome = stack.isEmpty() && whatsNew == null && reading == null)
}
