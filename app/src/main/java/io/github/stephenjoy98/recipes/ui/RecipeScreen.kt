package io.github.stephenjoy98.recipes.ui

import io.github.stephenjoy98.common.ui.*

import kotlinx.coroutines.flow.drop
import androidx.compose.runtime.snapshotFlow
import io.github.stephenjoy98.common.haptics.toward
import io.github.stephenjoy98.common.haptics.Haptics
import io.github.stephenjoy98.common.ui.ConnectedButtonGroup
import io.github.stephenjoy98.common.haptics.*
import android.content.Intent
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.stephenjoy98.recipes.R
import io.github.stephenjoy98.recipes.imports.Importer
import io.github.stephenjoy98.recipes.store.Quantities
import io.github.stephenjoy98.recipes.store.Recipe
import io.github.stephenjoy98.recipes.store.RecipeStore
import io.github.stephenjoy98.recipes.store.SourceKind
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecipeScreen(id: String, onBack: () -> Unit, open: (Page) -> Unit) {
    val all by RecipeStore.recipes.collectAsStateWithLifecycle()
    val recipe = all.firstOrNull { it.id == id }
    if (recipe == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val base = Quantities.baseServings(recipe.servings)
    var servings by rememberSaveable(id) { mutableIntStateOf(base ?: 0) }
    var ticked by rememberSaveable(id) { mutableStateOf(setOf<Int>()) }
    var done by rememberSaveable(id) { mutableStateOf(setOf<Int>()) }
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var keepOn by rememberSaveable { mutableStateOf(false) }
    val view = LocalView.current
    DisposableEffect(keepOn) {
        view.keepScreenOn = keepOn
        onDispose { view.keepScreenOn = false }
    }
    fun browse(url: String) = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            Hero(recipe)
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text(recipe.title.ifBlank { "Untitled recipe" }, style = MaterialTheme.typography.headlineMedium)
                val by = listOf(recipe.author, formatPublished(recipe.published)).filter { it.isNotBlank() }.joinToString(" · ")
                if (by.isNotEmpty()) {
                    Text(by, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                }
                recipe.sourceUrl?.let { url ->
                    Row(
                        Modifier.padding(top = 6.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = tapped { browse(url) }).padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MaterialIcon(R.drawable.ic_link, null, Modifier.size(18.dp), MaterialTheme.colorScheme.primary)
                        Text(recipe.sourceHost ?: url, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 6.dp))
                        MaterialIcon(R.drawable.ic_open_in_new, "Open the page", Modifier.size(16.dp), MaterialTheme.colorScheme.primary)
                    }
                }
                val chips = buildList {
                    if (recipe.servings.isNotBlank()) add(R.drawable.ic_restaurant to "Serves ${recipe.servings}")
                    if (recipe.totalTime.isNotBlank()) add(R.drawable.ic_schedule to recipe.totalTime)
                    recipe.tags.forEach { add(R.drawable.ic_sell to it) }
                }
                if (chips.isNotEmpty()) {
                    FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        chips.forEach { (icon, label) ->
                            AssistChip(onClick = tapped {}, label = { Text(label) }, leadingIcon = { MaterialIcon(icon, null, Modifier.size(18.dp)) })
                        }
                    }
                }

                ConnectedButtonGroup(
                    labels = listOf("Ingredients · ${recipe.ingredients.size}", "Steps · ${recipe.steps.size}"),
                    selected = tab,
                    onSelect = { tab = it },
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                )
                Spacer(Modifier.height(12.dp))
                if (tab == 0) {
                    if (base != null && recipe.ingredients.isNotEmpty()) {
                        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                TipIconButton(R.drawable.ic_remove, "Fewer servings", { if (servings > 1) servings-- }, enabled = servings > 1,
                                    kind = if (servings <= 2) Haptic.EDGE else Haptic.STEP)
                                Text(
                                    if (servings == 1) "1 serving" else "$servings servings",
                                    style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                )
                                TipIconButton(R.drawable.ic_add, "More servings", { if (servings < 200) servings++ },
                                    kind = if (servings >= 199) Haptic.EDGE else Haptic.STEP)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    if (recipe.ingredients.isEmpty()) Muted("No ingredients yet")
                    val factor = if (base != null && servings > 0) servings.toDouble() / base else 1.0
                    // Ticking off ingredients fills a set: each tick a little firmer, all of them DONE; untick is OFF.
                    val tickContext = LocalContext.current
                    val countable = recipe.ingredients.count { !it.endsWith(":") }
                    val toggle: (Int) -> Unit = { i ->
                        if (i in ticked) {
                            ticked = ticked - i
                            Haptics.play(tickContext, Haptic.OFF)
                        } else {
                            ticked = ticked + i
                            Haptics.toward(tickContext, ticked.size, countable)
                        }
                    }
                    recipe.ingredients.forEachIndexed { i, line ->
                        val on = i in ticked
                        val heading = line.endsWith(":")
                        if (heading) {
                            Text(line.trimEnd(':'), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
                        } else {
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { toggle(i) },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(on, onCheckedChange = { toggle(i) })
                                Text(
                                    Quantities.scale(line, factor),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (on) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                    textDecoration = if (on) TextDecoration.LineThrough else null,
                                    modifier = Modifier.padding(vertical = 8.dp),
                                )
                            }
                        }
                    }
                } else {
                    if (recipe.steps.isEmpty()) Muted("No steps yet")
                    var n = 0
                    recipe.steps.forEachIndexed { i, step ->
                        if (step.endsWith(":") && step.length < 60) {
                            Text(step.trimEnd(':'), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
                        } else {
                            n++
                            val on = i in done
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = tapped(if (on) Haptic.OFF else Haptic.ON) { done = if (on) done - i else done + i })
                                    .padding(vertical = 10.dp),
                            ) {
                                StepNumber(n)
                                Spacer(Modifier.width(14.dp))
                                Text(step, style = MaterialTheme.typography.bodyLarge,
                                    color = if (on) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                    if (recipe.steps.isNotEmpty()) Muted("Tap a step when it's done")
                }

                if (recipe.notes.isNotBlank()) {
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth().padding(top = 20.dp)) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Notes", style = MaterialTheme.typography.titleSmall)
                            Text(recipe.notes, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
                if (recipe.originals.isNotEmpty()) {
                    Surface(
                        onClick = tapped { open(Page.Original(recipe.id)) }, shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            MaterialIcon(originalIcon(recipe), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                                Text("Original", style = MaterialTheme.typography.bodyLarge)
                                Text(originalLabel(recipe), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            MaterialIcon(R.drawable.ic_chevron_right, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Text(
                    "Saved ${formatPublished(java.time.Instant.ofEpochMilli(recipe.savedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString())}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 16.dp, bottom = 32.dp),
                )
            }
        }

        // Buttons over the picture, each on a dark circle so they show on any photo.
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Overlay { TipIconButton(R.drawable.ic_arrow_back, "Back", onBack) }
            Spacer(Modifier.weight(1f))
            Overlay {
                TipIconButton(if (recipe.favourite) R.drawable.ic_favorite else R.drawable.ic_favorite_border,
                    if (recipe.favourite) "Remove from favourites" else "Add to favourites",
                    { scope.launch { RecipeStore.setFavourite(recipe.id, !recipe.favourite) } }, kind = if (recipe.favourite) Haptic.OFF else Haptic.ON)
            }
            Spacer(Modifier.width(6.dp))
            Overlay { TipIconButton(R.drawable.ic_share, "Share", { share(context, recipe) }) }
            Spacer(Modifier.width(6.dp))
            Box {
                Overlay { TipIconButton(R.drawable.ic_more_vert, "More", { menu = true }) }
                DropdownMenu(menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Edit") }, leadingIcon = { MaterialIcon(R.drawable.ic_edit, null) }, onClick = tapped {
                        menu = false
                        Drafts.current.value = Importer.editing(recipe)
                        open(Page.Edit)
                    })
                    DropdownMenuItem(
                        text = { Text(if (keepOn) "Let the screen turn off" else "Keep the screen on") },
                        leadingIcon = { MaterialIcon(R.drawable.ic_light_mode, null) },
                        onClick = tapped { menu = false; keepOn = !keepOn },
                    )
                    DropdownMenuItem(text = { Text("Delete") }, leadingIcon = { MaterialIcon(R.drawable.ic_delete, null) }, onClick = tapped(Haptic.WARNING) {
                        menu = false; confirmDelete = true
                    })
                }
            }
        }
    }

    if (confirmDelete) {
        WideAlertDialog(
            onDismiss = { confirmDelete = false },
            title = "Delete this recipe?",
            text = { Text("\"${recipe.title}\" and its pictures will be deleted from this phone and, at the next backup, from your backup.") },
            confirm = { TextButton(onClick = tapped(Haptic.REJECT) { confirmDelete = false; scope.launch { RecipeStore.delete(recipe.id); onBack() } }) { Text("Delete") } },
            dismiss = { TextButton(onClick = tapped { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Muted(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
}

@Composable
private fun Overlay(content: @Composable () -> Unit) {
    Box(Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.45f))) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides Color.White) { content() }
    }
}

@Composable
private fun Hero(recipe: Recipe) {
    val pics = recipe.pictures
    val bg = MaterialTheme.colorScheme.background
    Box(Modifier.fillMaxWidth().height(if (pics.isEmpty()) 140.dp else 320.dp)) {
        if (pics.isNotEmpty()) {
            val pager = rememberPagerState { pics.size }
            // Each picture swiped to is felt, not the one it opens on.
            val haptic = rememberHaptic()
            LaunchedEffect(pager) { snapshotFlow { pager.currentPage }.drop(1).collect { haptic(Haptic.SELECT) } }
            HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                RecipeImage(RecipeStore.file(recipe, pics[page]), Modifier.fillMaxSize(), targetPx = 1080)
            }
            if (pics.size > 1) {
                Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(pics.size) { i ->
                        Box(Modifier.size(7.dp).clip(CircleShape).background(Color.White.copy(alpha = if (i == pager.currentPage) 1f else 0.5f)))
                    }
                }
            }
        }
        // Darken the top for the buttons and fade the bottom into the page.
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.35f), 0.3f to Color.Transparent)))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.6f to Color.Transparent, 1f to bg)))
    }
}

@DrawableRes
private fun originalIcon(r: Recipe) = when (r.sourceKind) {
    SourceKind.PDF -> R.drawable.ic_picture_as_pdf
    SourceKind.PHOTOS -> R.drawable.ic_image
    else -> R.drawable.ic_description
}

private fun originalLabel(r: Recipe): String {
    val date = formatPublished(java.time.Instant.ofEpochMilli(r.savedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString())
    return when (r.sourceKind) {
        SourceKind.LINK -> "The page as it was saved, $date"
        SourceKind.PDF -> "The PDF you added, $date"
        SourceKind.PHOTOS -> if (r.originals.size == 1) "The picture you added, $date" else "The ${r.originals.size} pictures you added, $date"
        else -> "Saved $date"
    }
}

/** Shares the recipe as text: title, details, ingredients, steps and the source link. */
private fun share(context: android.content.Context, r: Recipe) {
    val text = buildString {
        appendLine(r.title)
        listOf(r.author, r.servings.takeIf { it.isNotBlank() }?.let { "Serves $it" }, r.totalTime).filter { !it.isNullOrBlank() }
            .joinToString(" · ").takeIf { it.isNotEmpty() }?.let { appendLine(it) }
        if (r.ingredients.isNotEmpty()) {
            appendLine(); appendLine("Ingredients")
            r.ingredients.forEach { appendLine(if (it.endsWith(":")) it else "• $it") }
        }
        if (r.steps.isNotEmpty()) {
            appendLine(); appendLine("Steps")
            var n = 0
            r.steps.forEach { appendLine(if (it.endsWith(":")) it else "${++n}. $it") }
        }
        if (r.notes.isNotBlank()) { appendLine(); appendLine(r.notes) }
        r.sourceUrl?.let { appendLine(); appendLine(it) }
    }.trim()
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, r.title).putExtra(Intent.EXTRA_TEXT, text)
    runCatching { context.startActivity(Intent.createChooser(send, "Share recipe")) }
}
