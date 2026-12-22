package io.github.stephenjoy98.recipes.ui

import io.github.stephenjoy98.common.ui.DOCK_GAP
import io.github.stephenjoy98.common.ui.DOCK_HEIGHT
import io.github.stephenjoy98.common.ui.LocalDockInset
import io.github.stephenjoy98.common.haptics.*
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.stephenjoy98.recipes.R
import io.github.stephenjoy98.recipes.cloud.Account
import io.github.stephenjoy98.recipes.imports.Importer
import io.github.stephenjoy98.recipes.store.Recipe
import io.github.stephenjoy98.recipes.store.RecipeStore
import io.github.stephenjoy98.recipes.store.SourceKind
import kotlinx.coroutines.launch
import java.io.File

/** Whether [r] matches every word of [query] in its title, author, ingredients, tags, notes or source. */
fun matches(r: Recipe, query: String): Boolean {
    val words = query.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return true
    val hay = buildString {
        append(r.title).append('\n').append(r.author).append('\n').append(r.notes).append('\n').append(r.sourceHost.orEmpty())
        r.ingredients.forEach { append('\n').append(it) }
        r.tags.forEach { append('\n').append(it) }
    }.lowercase()
    return words.all { it in hay }
}

/** The small line under a card's author: where the recipe came from. */
fun sourceLabel(r: Recipe): Pair<Int, String> = when (r.sourceKind) {
    SourceKind.LINK -> R.drawable.ic_link to (r.sourceHost ?: "Link")
    SourceKind.PHOTOS -> R.drawable.ic_image to if (r.originals.size > 1) "${r.originals.size} pictures" else "Picture"
    SourceKind.PDF -> R.drawable.ic_picture_as_pdf to "PDF"
    SourceKind.TEXT -> R.drawable.ic_notes to "Shared text"
    SourceKind.TYPED -> R.drawable.ic_edit to "Typed in"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(open: (Page) -> Unit, import: (ImportRequest) -> Unit, onNew: () -> Unit) {
    val all by RecipeStore.recipes.collectAsStateWithLifecycle()
    val loaded by RecipeStore.loaded.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    // null = All, "" = Favourites, else a tag.
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    val tags = remember(all) { RecipeStore.tags(all).take(8) }
    val shown = remember(all, query, filter) {
        all.filter { r ->
            matches(r, query) && when (filter) {
                null -> true
                "" -> r.favourite
                else -> r.tags.any { it.trim().equals(filter, ignoreCase = true) }
            }
        }
    }
    val grid = rememberLazyGridState()
    val atTop by remember { derivedStateOf { grid.firstVisibleItemIndex < 3 } }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = tapped { adding = true },
                expanded = atTop || all.isEmpty(),
                icon = { MaterialIcon(R.drawable.ic_add, null) },
                text = { Text("Add recipe") },
                // Above the dock (app-common), which floats over the bottom of the page.
                modifier = Modifier.navigationBarsPadding().padding(bottom = DOCK_HEIGHT + DOCK_GAP),
            )
        },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(170.dp),
            state = grid,
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 112.dp + LocalDockInset.current),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "header") {
                Column(Modifier.statusBarsPadding()) {
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) { ProfileButton(open) }
                    Text("Recipes", style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 20.dp))
                    SearchField(query) { query = it }
                    if (all.isNotEmpty()) {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(filter == null, onClick = tapped(Haptic.SELECT) { filter = null }, label = { Text("All · ${all.size}") })
                            FilterChip(
                                filter == "", onClick = tapped(Haptic.SELECT) { filter = if (filter == "") null else "" }, label = { Text("Favourites") },
                                leadingIcon = { MaterialIcon(R.drawable.ic_favorite, null, Modifier.size(18.dp)) },
                            )
                            for (t in tags) {
                                FilterChip(filter.equals(t, true), onClick = tapped(Haptic.SELECT) { filter = if (filter.equals(t, true)) null else t }, label = { Text(t) })
                            }
                        }
                    }
                }
            }
            when {
                !loaded -> {}
                all.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }, key = "empty") {
                    EmptyState(
                        R.drawable.ic_menu_book, "No recipes yet",
                        "Share a link, a screenshot or a PDF to Cookbook Recipes from any app, or tap Add recipe.",
                        Modifier.padding(top = 32.dp),
                    )
                }
                shown.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }, key = "none") {
                    Text(
                        if (query.isNotBlank()) "No recipes match \"$query\"" else "No recipes here yet",
                        style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 32.dp),
                    )
                }
                else -> items(shown, key = { it.id }) { r -> RecipeCard(r) { open(Page.Recipe(r.id)) } }
            }
        }
    }

    if (adding) AddSheet(onDismiss = { adding = false }, import = { adding = false; import(it) }, onNew = { adding = false; onNew() })
}

@Composable
private fun ProfileButton(open: (Page) -> Unit) {
    val user by Account.user.collectAsStateWithLifecycle()
    var menu by remember { mutableStateOf(false) }
    Box {
        val u = user
        if (u != null) {
            val letter = (u.displayName ?: u.email ?: "?").trim().take(1).uppercase()
            Box(
                Modifier.padding(8.dp).size(32.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).clickable(onClick = tapped { menu = true }),
                contentAlignment = Alignment.Center,
            ) { Text(letter, color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.titleMedium) }
        } else {
            TipIconButton(R.drawable.ic_account_circle, "Menu", { menu = true })
        }
        DropdownMenu(menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text("Backup") }, leadingIcon = { MaterialIcon(R.drawable.ic_backup, null) }, onClick = tapped { menu = false; open(Page.Backup) })
            DropdownMenuItem(text = { Text("About") }, leadingIcon = { MaterialIcon(R.drawable.ic_info, null) }, onClick = tapped { menu = false; open(Page.About) })
        }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    TextField(
        value = query,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("Search recipes, ingredients, authors") },
        leadingIcon = { MaterialIcon(R.drawable.ic_search, null) },
        trailingIcon = { if (query.isNotEmpty()) TipIconButton(R.drawable.ic_close, "Clear", { onChange("") }) },
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
            unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
        ),
    )
}

@Composable
private fun RecipeCard(r: Recipe, onClick: () -> Unit) {
    Surface(onClick = tapped(onClick = onClick), shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column {
            Box {
                RecipeImage(r.cover?.let { RecipeStore.file(r, it) }, Modifier.fillMaxWidth().aspectRatio(4f / 3f), targetPx = 400)
                if (r.favourite) {
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(8.dp).size(28.dp).clip(CircleShape)
                            .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center,
                    ) { MaterialIcon(R.drawable.ic_favorite, "Favourite", Modifier.size(16.dp), androidx.compose.ui.graphics.Color.White) }
                }
            }
            Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(r.title.ifBlank { "Untitled recipe" }, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (r.author.isNotBlank()) {
                    Text(r.author, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                }
                val (icon, label) = sourceLabel(r)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                    MaterialIcon(icon, null, Modifier.size(14.dp), MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 4.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddSheet(onDismiss: () -> Unit, import: (ImportRequest) -> Unit, onNew: () -> Unit) {
    val context = LocalContext.current
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var askLink by remember { mutableStateOf(false) }
    var cameraFile by remember { mutableStateOf<File?>(null) }

    fun close(then: () -> Unit) = scope.launch { state.hide() }.invokeOnCompletion { then() }

    val photos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
        if (uris.isNotEmpty()) close { import(ImportRequest.Images(uris)) }
    }
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) close { import(ImportRequest.Pdf(uri)) }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = cameraFile
        if (ok && f != null && f.length() > 0) close { import(ImportRequest.Images(listOf(Uri.fromFile(f)))) }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
            Text("Add a recipe", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 24.dp, bottom = 12.dp))
            AddRow(R.drawable.ic_link, "Paste a link", "Reads the recipe from the page") { askLink = true }
            AddRow(R.drawable.ic_photo_library, "Photos or screenshots", "Reads the text in them; keeps the pictures") {
                photos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            AddRow(R.drawable.ic_photo_camera, "Take a photo", "Of a cookbook page or a recipe card") {
                val dir = File(context.cacheDir, "camera").apply { mkdirs() }
                val f = File(dir, "photo_${System.currentTimeMillis()}.jpg")
                cameraFile = f
                runCatching { camera.launch(FileProvider.getUriForFile(context, "${context.packageName}.files", f)) }
            }
            AddRow(R.drawable.ic_picture_as_pdf, "PDF", "Reads every page; keeps the PDF") { pdf.launch(arrayOf("application/pdf")) }
            AddRow(R.drawable.ic_edit_note, "Type it in", "Start with a blank recipe") { close(onNew) }
            HorizontalDivider(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                MaterialIcon(R.drawable.ic_ios_share, null, Modifier.size(20.dp), MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "Or share a link, screenshot or PDF to Cookbook Recipes from any app",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
        }
    }

    if (askLink) LinkDialog(onDismiss = { askLink = false }) { url -> askLink = false; close { import(ImportRequest.Link(url)) } }
}

@Composable
private fun AddRow(@DrawableRes icon: Int, title: String, subtitle: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = tapped(onClick = onClick)).padding(horizontal = 24.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        MaterialIcon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.padding(start = 20.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun clipboardUrl(context: Context): String? = runCatching {
    val clip = context.getSystemService(ClipboardManager::class.java).primaryClip ?: return null
    if (clip.itemCount == 0) return null
    Importer.extractUrl(clip.getItemAt(0).coerceToText(context).toString())
}.getOrNull()

@Composable
private fun LinkDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    val context = LocalContext.current
    var text by remember { mutableStateOf(clipboardUrl(context).orEmpty()) }
    val url = Importer.extractUrl(text) ?: text.trim().takeIf { Regex("""^[\w-]+(\.[\w-]+)+(/.*)?$""").matches(it) }?.let { "https://$it" }
    WideAlertDialog(
        onDismiss = onDismiss,
        title = "Paste a link",
        confirm = { TextButton(enabled = url != null, onClick = tapped { url?.let(onAdd) }) { Text("Add") } },
        dismiss = { TextButton(onClick = tapped(onClick = onDismiss)) { Text("Cancel") } },
        text = {
            Column {
                OutlinedTextField(
                    value = text, onValueChange = { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Link to a recipe") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                )
                Spacer(Modifier.height(8.dp))
                Text("Most recipe sites work. The page is saved with the recipe.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    )
}
