package io.github.stephenjoy98.recipes.ui

import io.github.stephenjoy98.common.ui.*

import android.content.Intent
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.stephenjoy98.recipes.R
import io.github.stephenjoy98.recipes.imports.Importer
import io.github.stephenjoy98.recipes.store.Recipe
import io.github.stephenjoy98.recipes.store.RecipeStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** The recipe as it was added: the saved web page, the PDF's pages, or the pictures. */
@Composable
fun OriginalScreen(id: String, onBack: () -> Unit) {
    val all by RecipeStore.recipes.collectAsStateWithLifecycle()
    val recipe = all.firstOrNull { it.id == id }
    if (recipe == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val context = LocalContext.current
    val files = recipe.originals.map { RecipeStore.file(recipe, it) }
    val html = files.firstOrNull { it.name.endsWith(".html") }
    val pdf = files.firstOrNull { it.name.endsWith(".pdf") }
    PageScaffold(
        "Original", onBack,
        actions = {
            recipe.sourceUrl?.let { url ->
                TipIconButton(R.drawable.ic_open_in_new, "Open the page", {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                })
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                html != null -> SavedPage(html, recipe)
                pdf != null -> PdfPages(pdf)
                else -> PictureList(files)
            }
        }
    }
}

@Composable
private fun SavedPage(file: File, recipe: Recipe) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            WebView(ctx).apply {
                // The page as saved, without its scripts: what was there when it was added.
                settings.javaScriptEnabled = false
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                settings.builtInZoomControls = true
                settings.displayZoomControls = false
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: android.webkit.WebResourceRequest): Boolean {
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, request.url)) }
                        return true
                    }
                }
                val html = runCatching { file.readText() }.getOrDefault("")
                loadDataWithBaseURL(recipe.sourceUrl, html, "text/html", "UTF-8", null)
            }
        },
    )
}

@Composable
private fun PdfPages(file: File) {
    val renderer = remember(file) {
        runCatching { PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)) }.getOrNull()
    }
    val lock = remember { Mutex() }
    DisposableEffect(renderer) { onDispose { runCatching { renderer?.close() } } }
    if (renderer == null) {
        Text("Couldn't open the PDF", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val width = LocalContext.current.resources.displayMetrics.widthPixels.coerceAtMost(1440)
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items((0 until renderer.pageCount).toList()) { i ->
            val page by produceState<ImageBitmap?>(null, i) {
                value = withContext(Dispatchers.IO) {
                    lock.withLock { runCatching { Importer.renderPage(renderer, i, width).asImageBitmap() }.getOrNull() }
                }
            }
            val p = page
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color.White), contentAlignment = Alignment.Center) {
                if (p != null) {
                    Image(p, "Page ${i + 1}", Modifier.fillMaxWidth().aspectRatio(p.width.toFloat() / p.height), contentScale = ContentScale.FillWidth)
                } else {
                    Box(Modifier.fillMaxWidth().aspectRatio(0.707f))
                }
            }
        }
    }
}

@Composable
private fun PictureList(files: List<File>) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(files) { f ->
            val bmp by produceState<ImageBitmap?>(null, f.path) {
                value = withContext(Dispatchers.IO) { io.github.stephenjoy98.recipes.store.Pictures.load(f, 1440)?.asImageBitmap() }
            }
            val b = bmp
            if (b != null) {
                Image(b, null, Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).aspectRatio(b.width.toFloat() / b.height), contentScale = ContentScale.FillWidth)
            } else {
                Box(Modifier.fillMaxWidth().aspectRatio(0.75f).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest))
            }
        }
    }
}
