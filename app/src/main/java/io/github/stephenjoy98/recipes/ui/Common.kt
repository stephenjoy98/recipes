package io.github.stephenjoy98.recipes.ui

import io.github.stephenjoy98.common.haptics.*
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import io.github.stephenjoy98.recipes.R
import io.github.stephenjoy98.recipes.store.Pictures
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import io.github.stephenjoy98.common.ui.SwipeSnackbarHost

/** A Material icon from res/drawable (vector drawables made by tools/make_icons.py). */
@Composable
fun MaterialIcon(@DrawableRes res: Int, contentDescription: String?, modifier: Modifier = Modifier, tint: Color? = null) {
    if (tint != null) Icon(painterResource(res), contentDescription, modifier, tint)
    else Icon(painterResource(res), contentDescription, modifier)
}

/** An icon button with a long-press tooltip showing its label; it buzzes [kind] (app-common haptics) when tapped. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TipIconButton(@DrawableRes icon: Int, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, kind: Haptic = Haptic.TAP) {
    // The outer Box carries layout modifiers so alignment inside a parent Box still works.
    Box(modifier) {
        TooltipBox(
            positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
            tooltip = { PlainTooltip { Text(label) } },
            state = rememberTooltipState(),
        ) {
            IconButton(onClick = tapped(kind, onClick), enabled = enabled) { MaterialIcon(icon, label) }
        }
    }
}

@Composable
fun BackButton(onBack: () -> Unit) = TipIconButton(R.drawable.ic_arrow_back, stringResource(R.string.back), onBack)

/** A page with a large collapsing title and a back button. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageScaffold(
    title: String,
    onBack: () -> Unit,
    snackbar: SnackbarHostState? = null,
    navIcon: @Composable () -> Unit = { BackButton(onBack) },
    actions: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = navIcon,
                actions = { actions() },
                scrollBehavior = scroll,
            )
        },
        snackbarHost = { if (snackbar != null) SwipeSnackbarHost(snackbar) },
        content = content,
    )
}

/** A picture from the phone, decoded in the background and cropped to fill; a quiet placeholder until then. */
@Composable
fun RecipeImage(
    file: File?,
    modifier: Modifier = Modifier,
    targetPx: Int = 600,
    contentScale: ContentScale = ContentScale.Crop,
    @DrawableRes placeholder: Int = R.drawable.ic_restaurant,
) {
    val bitmap by produceState<ImageBitmap?>(null, file?.path, file?.lastModified(), targetPx) {
        value = file?.let { f -> withContext(Dispatchers.IO) { Pictures.load(f, targetPx)?.asImageBitmap() } }
    }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
        val b = bitmap
        if (b != null) {
            Image(b, null, Modifier.matchParentSize(), contentScale = contentScale)
        } else {
            MaterialIcon(placeholder, null, Modifier.size(32.dp), MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
        }
    }
}

/** "Reading the recipe…" while an import runs, with Cancel. */
@Composable
fun ReadingDialog(message: String, onCancel: () -> Unit) {
    WideAlertDialog(
        onDismiss = {},
        title = "Adding a recipe",
        confirm = { TextButton(onClick = tapped { onCancel() }) { Text("Cancel") } },
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
                // A faint tick while it reads, so you can feel it's still going (app-common).
                IndeterminateHaptics()
                Text(message, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 16.dp))
            }
        },
    )
}

/** A wide AlertDialog: every pop-up in the app is wide (heat-map rule). */
@Composable
fun WideAlertDialog(
    onDismiss: () -> Unit,
    title: String,
    confirm: @Composable () -> Unit,
    dismiss: (@Composable () -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        title = { Text(title) },
        text = text,
        confirmButton = confirm,
        dismissButton = dismiss,
    )
}

/** A section heading in lists and settings. */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 6.dp),
    )
}

/** A centred message with an icon, for empty lists and permission prompts. */
@Composable
fun EmptyState(@DrawableRes icon: Int, title: String, body: String, modifier: Modifier = Modifier, action: @Composable ColumnScope.() -> Unit = {}) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        MaterialIcon(icon, null, Modifier.size(48.dp), MaterialTheme.colorScheme.onSurfaceVariant)
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 16.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, bottom = 20.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        action()
    }
}
