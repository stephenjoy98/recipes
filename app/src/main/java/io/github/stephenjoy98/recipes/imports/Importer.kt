package io.github.stephenjoy98.recipes.imports

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import io.github.stephenjoy98.recipes.BuildConfig
import io.github.stephenjoy98.recipes.store.Pictures
import io.github.stephenjoy98.recipes.store.Recipe
import io.github.stephenjoy98.recipes.store.RecipeStore
import io.github.stephenjoy98.recipes.store.SourceKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.Charset

/** How much an import found, for the banner on the review screen. */
enum class Found { RECIPE_DATA, PAGE_TEXT, PICTURE_TEXT, PDF_TEXT, SHARED_TEXT, NOTHING, BLANK, EDITING }

/**
 * A recipe being added or edited: the recipe plus where its files are until it's saved ([files]: name in the
 * recipe → the file now, in the draft's cache folder or already in the recipe's folder).
 */
data class Draft(
    val recipe: Recipe,
    val files: Map<String, File>,
    val found: Found,
    /** Why the import found less than hoped, if it did. */
    val problem: String? = null,
)

/** Reads recipes from links, photos and screenshots, PDFs and shared text, into a [Draft] for the review screen. */
object Importer {
    private const val MAX_PDF_PAGES = 12
    private const val MAX_PAGE_BYTES = 6 * 1024 * 1024
    private const val MAX_LINK_PICTURES = 3

    private fun draftDir(context: Context, id: String) = File(context.cacheDir, "drafts/$id").apply { mkdirs() }

    /** Clears drafts left in the cache (call when nothing is being reviewed). */
    fun clearDrafts(context: Context) { File(context.cacheDir, "drafts").deleteRecursively() }

    /** The first web link in shared text ("Look at this! https://…"). */
    fun extractUrl(text: String): String? =
        Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE).find(text)?.value?.trimEnd('.', ',', ')', ']', '!', '?')

    fun blank(): Draft = Draft(Recipe(id = RecipeStore.newId()), emptyMap(), Found.BLANK)

    fun editing(recipe: Recipe): Draft =
        Draft(recipe, recipe.files.associateWith { RecipeStore.file(recipe, it) }, Found.EDITING)

    private fun Parsed.toRecipe(id: String, kind: SourceKind, url: String? = null) = Recipe(
        id = id, title = title, author = author, published = published, sourceUrl = url, sourceKind = kind,
        servings = servings, totalTime = totalTime, tags = tags, ingredients = ingredients, steps = steps, notes = notes,
    )

    // ---- Links ----

    suspend fun fromLink(context: Context, url: String): Draft = withContext(Dispatchers.IO) {
        val id = RecipeStore.newId()
        val dir = draftDir(context, id)
        val page = runCatching { fetch(url) }.getOrElse { e ->
            return@withContext Draft(
                Recipe(id = id, sourceUrl = url, sourceKind = SourceKind.LINK, title = hostOf(url).orEmpty()),
                emptyMap(), Found.NOTHING, "Couldn't open the page (${e.message ?: e.javaClass.simpleName}). The link is saved; fill in the rest.",
            )
        }
        val result = WebRecipe.parse(page.html, page.url)
        val files = linkedMapOf<String, File>()
        // The page as it was, for "Original" (with a <base> so its pictures still load from the site).
        val original = File(dir, "page.html")
        original.writeText(withBase(page.html, page.url))
        files["page.html"] = original
        val pictures = mutableListOf<String>()
        for (imageUrl in result.parsed.imageUrls) {
            if (pictures.size >= MAX_LINK_PICTURES) break
            val name = "picture_${pictures.size + 1}.jpg"
            val dst = File(dir, name)
            val ok = runCatching {
                val bytes = download(imageUrl, 15 * 1024 * 1024)
                Pictures.saveJpeg({ bytes.inputStream() }, dst)
            }.getOrDefault(false)
            if (ok && pictures.none { File(dir, it).length() == dst.length() }) { pictures += name; files[name] = dst } else dst.delete()
        }
        val recipe = result.parsed.toRecipe(id, SourceKind.LINK, page.url).copy(
            title = result.parsed.title.ifBlank { hostOf(page.url).orEmpty() },
            pictures = pictures,
            originals = listOf("page.html"),
        )
        val found = when {
            result.fromRecipeData -> Found.RECIPE_DATA
            result.parsed.isRecipe -> Found.PAGE_TEXT
            else -> Found.NOTHING
        }
        Draft(recipe, files, found, if (found == Found.NOTHING) "No recipe found on the page. The link and page are saved; fill in the rest." else null)
    }

    private class Page(val html: String, val url: String)

    private fun open(url: String): HttpURLConnection {
        var current = url
        repeat(6) {
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 20_000
                // Many recipe sites turn away requests that don't look like a browser.
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36 CookbookRecipes/${BuildConfig.VERSION_NAME}")
                setRequestProperty("Accept", "text/html,application/xhtml+xml,image/*,*/*;q=0.8")
                setRequestProperty("Accept-Language", "en")
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val next = conn.getHeaderField("Location") ?: error("Redirect without a location")
                conn.disconnect()
                current = HtmlText.resolve(current, next)
            } else {
                if (code !in 200..299) { conn.disconnect(); error("HTTP $code") }
                return conn
            }
        }
        error("Too many redirects")
    }

    private fun fetch(url: String): Page {
        val conn = open(url)
        try {
            val bytes = conn.inputStream.use { readCapped(it, MAX_PAGE_BYTES) }
            val charset = conn.contentType?.let { Regex("charset=([\\w-]+)", RegexOption.IGNORE_CASE).find(it)?.groupValues?.get(1) }
                ?: Regex("""<meta[^>]+charset=["']?([\w-]+)""", RegexOption.IGNORE_CASE).find(String(bytes, Charsets.ISO_8859_1).take(4096))?.groupValues?.get(1)
            val cs = runCatching { Charset.forName(charset ?: "UTF-8") }.getOrDefault(Charsets.UTF_8)
            return Page(String(bytes, cs), conn.url.toString())
        } finally {
            conn.disconnect()
        }
    }

    private fun download(url: String, cap: Int): ByteArray {
        val conn = open(url)
        try { return conn.inputStream.use { readCapped(it, cap) } } finally { conn.disconnect() }
    }

    private fun readCapped(input: java.io.InputStream, cap: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(32 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
            if (out.size() > cap) error("Too big")
        }
        return out.toByteArray()
    }

    private fun withBase(html: String, url: String): String {
        val tag = "<base href=\"${url.replace("\"", "%22")}\">"
        val head = Regex("(?i)<head[^>]*>").find(html)
        return if (head != null) html.substring(0, head.range.last + 1) + tag + html.substring(head.range.last + 1) else tag + html
    }

    private fun hostOf(url: String) = Regex("""^[a-z]+://(?:www\.)?([^/?#:]+)""", RegexOption.IGNORE_CASE).find(url)?.groupValues?.get(1)

    // ---- Photos and screenshots ----

    suspend fun fromImages(context: Context, uris: List<Uri>): Draft = withContext(Dispatchers.IO) {
        val id = RecipeStore.newId()
        val dir = draftDir(context, id)
        val files = linkedMapOf<String, File>()
        val texts = mutableListOf<String>()
        for ((i, uri) in uris.withIndex()) {
            val name = "photo_${i + 1}.jpg"
            val dst = File(dir, name)
            // Big enough for the text in a long screenshot to stay readable.
            val ok = runCatching {
                Pictures.saveJpeg({ context.contentResolver.openInputStream(uri) }, dst, maxSide = 4096, maxPixels = 6_000_000, quality = 88)
            }.getOrDefault(false)
            if (!ok) continue
            files[name] = dst
            runCatching { recognize(InputImage.fromFilePath(context, Uri.fromFile(dst))) }.getOrNull()?.let { texts += it }
        }
        if (files.isEmpty()) return@withContext Draft(Recipe(id = id, sourceKind = SourceKind.PHOTOS), emptyMap(), Found.NOTHING, "Couldn't open those pictures.")
        val parsed = RecipeText.parse(texts.joinToString("\n"))
        val names = files.keys.toList()
        Draft(
            parsed.toRecipe(id, SourceKind.PHOTOS).copy(pictures = names, originals = names),
            files,
            if (parsed.isRecipe) Found.PICTURE_TEXT else Found.NOTHING,
            when {
                texts.isEmpty() -> "No text found in the pictures. They're kept; fill in the rest."
                !parsed.isRecipe -> "Couldn't find ingredients or steps in the text. Check and fill in the rest."
                else -> null
            },
        )
    }

    private suspend fun recognize(image: InputImage): String? {
        val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val result = client.process(image).await()
            // Top to bottom by block, so two-column layouts read one column at a time where ML Kit splits them.
            return result.textBlocks.sortedWith(compareBy({ it.boundingBox?.top ?: 0 }, { it.boundingBox?.left ?: 0 }))
                .joinToString("\n") { it.text }.ifBlank { null }
        } finally {
            client.close()
        }
    }

    // ---- PDFs ----

    suspend fun fromPdf(context: Context, uri: Uri): Draft = withContext(Dispatchers.IO) {
        val id = RecipeStore.newId()
        val dir = draftDir(context, id)
        val pdf = File(dir, "original.pdf")
        val title = displayName(context, uri)?.substringBeforeLast('.')?.replace('_', ' ')?.trim().orEmpty()
        val copied = runCatching { context.contentResolver.openInputStream(uri)!!.use { input -> pdf.outputStream().use { input.copyTo(it) } } }.isSuccess
        if (!copied) return@withContext Draft(Recipe(id = id, sourceKind = SourceKind.PDF), emptyMap(), Found.NOTHING, "Couldn't open the PDF.")
        val texts = mutableListOf<String>()
        var pages = 0
        runCatching {
            ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { renderer ->
                    pages = renderer.pageCount
                    for (i in 0 until minOf(pages, MAX_PDF_PAGES)) {
                        val bmp = renderPage(renderer, i, 1600)
                        recognize(InputImage.fromBitmap(bmp, 0))?.let { texts += it }
                        bmp.recycle()
                    }
                }
            }
        }
        val parsed = RecipeText.parse(texts.joinToString("\n"))
        Draft(
            parsed.toRecipe(id, SourceKind.PDF).copy(title = parsed.title.ifBlank { title }, originals = listOf("original.pdf")),
            mapOf("original.pdf" to pdf),
            if (parsed.isRecipe) Found.PDF_TEXT else Found.NOTHING,
            when {
                pages == 0 -> "Couldn't read the PDF's pages. It's kept; fill in the rest."
                !parsed.isRecipe -> "Couldn't find ingredients or steps in the PDF. It's kept; fill in the rest."
                pages > MAX_PDF_PAGES -> "Read the first $MAX_PDF_PAGES of $pages pages."
                else -> null
            },
        )
    }

    /** Page [index] as a bitmap [width] px wide on white. */
    fun renderPage(renderer: PdfRenderer, index: Int, width: Int): Bitmap {
        renderer.openPage(index).use { page ->
            val height = (width.toLong() * page.height / page.width.coerceAtLeast(1)).toInt().coerceIn(1, width * 4)
            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(Color.WHITE)
            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            return bmp
        }
    }

    private fun displayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    // ---- Shared text ----

    fun fromText(text: String): Draft {
        val id = RecipeStore.newId()
        val parsed = RecipeText.parse(text)
        return Draft(
            parsed.toRecipe(id, SourceKind.TEXT),
            emptyMap(),
            if (parsed.isRecipe) Found.SHARED_TEXT else Found.NOTHING,
            if (parsed.isRecipe) null else "Couldn't find ingredients or steps in the text. The text is in Notes.",
        ).let { if (parsed.isRecipe) it else it.copy(recipe = it.recipe.copy(notes = text.trim())) }
    }
}
