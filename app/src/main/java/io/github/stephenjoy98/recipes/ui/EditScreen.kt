package io.github.stephenjoy98.recipes.ui

import io.github.stephenjoy98.common.haptics.*
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.stephenjoy98.recipes.R
import io.github.stephenjoy98.recipes.imports.Found
import io.github.stephenjoy98.recipes.store.Pictures
import io.github.stephenjoy98.recipes.store.RecipeStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** "2024-03-03" → "3 Mar 2024" (in the phone's style); "2024-03" → "March 2024"; "2024" → "2024". */
fun formatPublished(iso: String?): String {
    if (iso.isNullOrBlank()) return ""
    return runCatching {
        when (iso.length) {
            10 -> LocalDate.parse(iso).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
            7 -> LocalDate.parse("$iso-01").format(DateTimeFormatter.ofPattern("MMMM yyyy"))
            else -> iso
        }
    }.getOrDefault(iso)
}

private fun lines(text: String) = text.lines().map { it.trim() }.filter { it.isNotEmpty() }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditScreen(onClose: () -> Unit, onSaved: (String) -> Unit) {
    val draft by Drafts.current.collectAsStateWithLifecycle()
    val d = draft
    if (d == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val r = d.recipe
    val isNew = d.found != Found.EDITING

    var title by remember(r.id) { mutableStateOf(r.title) }
    var author by remember(r.id) { mutableStateOf(r.author) }
    var published by remember(r.id) { mutableStateOf(r.published) }
    var servings by remember(r.id) { mutableStateOf(r.servings) }
    var time by remember(r.id) { mutableStateOf(r.totalTime) }
    var source by remember(r.id) { mutableStateOf(r.sourceUrl.orEmpty()) }
    var tags by remember(r.id) { mutableStateOf(r.tags.joinToString(", ")) }
    var ingredients by remember(r.id) { mutableStateOf(r.ingredients.joinToString("\n")) }
    var steps by remember(r.id) { mutableStateOf(r.steps.joinToString("\n")) }
    var notes by remember(r.id) { mutableStateOf(r.notes) }
    val pictures = remember(r.id) { mutableStateListOf<String>().apply { addAll(r.pictures) } }
    val files = remember(r.id) { mutableStateMapOf<String, File>().apply { putAll(d.files) } }
    var changed by remember(r.id) { mutableStateOf(false) }
    var confirmClose by remember { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    // New imports open with the lists folded (to check at a glance); typing a recipe in opens them.
    var editIngredients by remember(r.id) { mutableStateOf(d.found == Found.BLANK || r.ingredients.isEmpty()) }
    var editSteps by remember(r.id) { mutableStateOf(d.found == Found.BLANK || r.steps.isEmpty()) }

    fun edit(block: () -> Unit) { block(); changed = true }

    val addPictures = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val dir = File(context.cacheDir, "drafts/${r.id}").apply { mkdirs() }
            val added = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    val name = "picture_${System.currentTimeMillis()}_${(0..999).random()}.jpg"
                    val f = File(dir, name)
                    if (runCatching { Pictures.saveJpeg({ context.contentResolver.openInputStream(uri) }, f) }.getOrDefault(false)) name to f else null
                }
            }
            for ((name, f) in added) { files[name] = f; pictures += name }
            if (added.isNotEmpty()) changed = true
        }
    }

    fun save() {
        if (saving) return
        saving = true
        val recipe = r.copy(
            title = title.trim().ifEmpty { "Untitled recipe" },
            author = author.trim(),
            published = published,
            servings = servings.trim(),
            totalTime = time.trim(),
            sourceUrl = source.trim().ifEmpty { null },
            tags = tags.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() },
            ingredients = lines(ingredients),
            steps = lines(steps),
            notes = notes.trim(),
            pictures = pictures.toList(),
            updatedAt = System.currentTimeMillis(),
        )
        scope.launch {
            val used = recipe.files.toSet()
            RecipeStore.save(recipe, files.filterKeys { it in used })
            saving = false
            Haptics.play(Haptic.CONFIRM)
            onSaved(recipe.id)
        }
    }

    val needsConfirm = isNew || changed
    BackHandler(enabled = needsConfirm) { confirmClose = true }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isNew) "New recipe" else "Edit recipe") },
                navigationIcon = { TipIconButton(R.drawable.ic_close, if (isNew) "Discard" else "Close", { if (needsConfirm) confirmClose = true else onClose() }) },
                actions = {
                    Button(onClick = tapped(onClick = ::save), enabled = !saving, modifier = Modifier.padding(end = 12.dp)) { Text("Save") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Banner(d.found, d.problem)

            Text("Pictures", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pictures.forEachIndexed { i, name ->
                    PictureTile(files[name], cover = i == 0,
                        onCover = { edit { pictures.removeAt(i); pictures.add(0, name) } },
                        onRemove = { edit { pictures.removeAt(i) } })
                }
                Box(
                    Modifier.size(96.dp).clip(RoundedCornerShape(12.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                        .clickable(onClick = tapped { addPictures.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }),
                    contentAlignment = Alignment.Center,
                ) { MaterialIcon(R.drawable.ic_add_photo_alternate, "Add pictures", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            if (pictures.size > 1) {
                Text("Tap a picture to make it the cover", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Field("Title", title, { edit { title = it } }, capitalize = true)
            Field("Author", author, { edit { author = it } }, icon = R.drawable.ic_person, capitalize = true)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DateField(formatPublished(published), Modifier.weight(1f), onClick = tapped { pickDate = true }, onClear = { edit { published = null } })
                Field("Serves", servings, { edit { servings = it } }, Modifier.weight(1f), icon = R.drawable.ic_restaurant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Field("Time", time, { edit { time = it } }, Modifier.weight(1f), icon = R.drawable.ic_schedule)
                Field("Tags", tags, { edit { tags = it } }, Modifier.weight(1f), icon = R.drawable.ic_sell, capitalize = true)
            }
            Field("Source", source, { edit { source = it } }, icon = R.drawable.ic_link, keyboard = KeyboardType.Uri)

            ListSection("Ingredients", lines(ingredients), editIngredients, bullets = true, onEdit = { editIngredients = !editIngredients }) {
                OutlinedTextField(
                    ingredients, { edit { ingredients = it } }, Modifier.fillMaxWidth(),
                    label = { Text("One ingredient per line") }, minLines = 4,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
            }
            ListSection("Steps", lines(steps), editSteps, bullets = false, onEdit = { editSteps = !editSteps }) {
                OutlinedTextField(
                    steps, { edit { steps = it } }, Modifier.fillMaxWidth(),
                    label = { Text("One step per line") }, minLines = 4,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
            }
            OutlinedTextField(
                notes, { edit { notes = it } }, Modifier.fillMaxWidth(), label = { Text("Notes") }, minLines = 2,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    if (pickDate) {
        val initial = published?.let { p ->
            runCatching { LocalDate.parse(if (p.length == 10) p else if (p.length == 7) "$p-01" else "$p-01-01") }.getOrNull()
        }?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
        val state = rememberDatePickerState(initialSelectedDateMillis = initial ?: System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = tapped {
                    state.selectedDateMillis?.let { ms -> edit { published = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toString() } }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = tapped { pickDate = false }) { Text("Cancel") } },
        ) { DatePicker(state, title = { Text("Published", Modifier.padding(start = 24.dp, top = 16.dp)) }) }
    }

    if (confirmClose) {
        WideAlertDialog(
            onDismiss = { confirmClose = false },
            title = if (isNew) "Discard this recipe?" else "Discard your changes?",
            confirm = { TextButton(onClick = tapped(Haptic.REJECT) { confirmClose = false; onClose() }) { Text("Discard") } },
            dismiss = { TextButton(onClick = tapped { confirmClose = false }) { Text("Keep editing") } },
        )
    }
}

@Composable
private fun Banner(found: Found, problem: String?) {
    val (icon, title, body) = when (found) {
        Found.RECIPE_DATA -> Triple(R.drawable.ic_auto_awesome, "Found a recipe on the page", "Check it, then tap Save")
        Found.PAGE_TEXT -> Triple(R.drawable.ic_auto_awesome, "Read the recipe from the page's text", "Check it carefully, then tap Save")
        Found.PICTURE_TEXT -> Triple(R.drawable.ic_auto_awesome, "Read the text in the pictures", "Check it carefully, then tap Save")
        Found.PDF_TEXT -> Triple(R.drawable.ic_auto_awesome, "Read the text in the PDF", "Check it carefully, then tap Save")
        Found.SHARED_TEXT -> Triple(R.drawable.ic_auto_awesome, "Read the recipe from the shared text", "Check it, then tap Save")
        Found.NOTHING -> Triple(R.drawable.ic_info, "Couldn't find the whole recipe", problem ?: "Fill in the rest, then tap Save")
        Found.BLANK, Found.EDITING -> return
    }
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            MaterialIcon(icon, null, tint = MaterialTheme.colorScheme.onSurface)
            Column(Modifier.padding(start = 14.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (found != Found.NOTHING && problem != null) {
                    Text(problem, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun PictureTile(file: File?, cover: Boolean, onCover: () -> Unit, onRemove: () -> Unit) {
    Box(Modifier.size(96.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = tapped(onClick = onCover))) {
        RecipeImage(file, Modifier.fillMaxSize(), targetPx = 200)
        if (cover) {
            Text(
                "Cover", style = MaterialTheme.typography.labelSmall, color = Color.White,
                modifier = Modifier.padding(6.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
        Box(
            Modifier.align(Alignment.TopEnd).padding(4.dp).size(26.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.6f))
                .clickable(onClick = tapped(onClick = onRemove)),
            contentAlignment = Alignment.Center,
        ) { MaterialIcon(R.drawable.ic_close, "Remove picture", Modifier.size(16.dp), Color.White) }
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    @DrawableRes icon: Int? = null,
    keyboard: KeyboardType = KeyboardType.Text,
    capitalize: Boolean = false,
) {
    OutlinedTextField(
        value, onChange, modifier, label = { Text(label) }, singleLine = true,
        leadingIcon = icon?.let { { MaterialIcon(it, null) } },
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboard,
            capitalization = if (capitalize) KeyboardCapitalization.Words else KeyboardCapitalization.None,
        ),
    )
}

@Composable
private fun DateField(text: String, modifier: Modifier, onClick: () -> Unit, onClear: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    LaunchedEffect(pressed) { if (pressed) onClick() }
    OutlinedTextField(
        text, {}, modifier, readOnly = true, singleLine = true, label = { Text("Published") },
        leadingIcon = { MaterialIcon(R.drawable.ic_event, null) },
        trailingIcon = if (text.isNotEmpty()) ({ TipIconButton(R.drawable.ic_close, "Clear date", onClear) }) else null,
        interactionSource = interaction,
    )
}

@Composable
private fun ListSection(title: String, items: List<String>, editing: Boolean, bullets: Boolean, onEdit: () -> Unit, editor: @Composable () -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$title · ${items.size}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = tapped(onClick = onEdit)) { Text(if (editing) "Done" else "Edit") }
        }
        if (editing) {
            editor()
        } else if (items.isEmpty()) {
            Text("None yet", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            val shown = items.take(if (bullets) 6 else 3)
            shown.forEachIndexed { i, item ->
                Row(Modifier.padding(vertical = 4.dp)) {
                    if (bullets) {
                        Box(Modifier.padding(top = 9.dp, start = 6.dp).size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurfaceVariant))
                        Spacer(Modifier.width(14.dp))
                    } else {
                        StepNumber(i + 1)
                        Spacer(Modifier.width(12.dp))
                    }
                    Text(item, style = MaterialTheme.typography.bodyLarge)
                }
            }
            if (items.size > shown.size) {
                Text("+ ${items.size - shown.size} more", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 26.dp, top = 2.dp).clickable(onClick = tapped(onClick = onEdit)))
            }
        }
    }
}

/** A step's number in a small filled circle. */
@Composable
fun StepNumber(n: Int) {
    Box(
        Modifier.size(26.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) { Text("$n", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer) }
}
