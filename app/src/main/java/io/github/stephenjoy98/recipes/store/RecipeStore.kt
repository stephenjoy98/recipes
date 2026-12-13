package io.github.stephenjoy98.recipes.store

import android.content.Context
import io.github.stephenjoy98.recipes.data.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Every recipe on the phone, newest first. Each recipe lives in filesDir/recipes/<id>/: recipe.json and its
 * pictures and originals under files/. Everything is kept in memory as well (recipes are small).
 */
object RecipeStore {
    private lateinit var root: File
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _recipes = MutableStateFlow<List<Recipe>>(emptyList())
    val recipes: StateFlow<List<Recipe>> = _recipes
    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded

    fun init(context: Context) {
        if (::root.isInitialized) return
        root = File(context.filesDir, "recipes").apply { mkdirs() }
        scope.launch { reload() }
    }

    /** Reads every recipe from disk again (after a restore, say). */
    fun reload() {
        val list = root.listFiles().orEmpty().mapNotNull { dir ->
            runCatching { Recipe.fromJson(JSONObject(File(dir, "recipe.json").readText())) }.getOrNull()
        }
        _recipes.value = list.sortedByDescending { it.savedAt }
        _loaded.value = true
    }

    fun get(id: String): Recipe? = _recipes.value.firstOrNull { it.id == id }

    fun newId(): String = UUID.randomUUID().toString().replace("-", "").take(16)

    fun dir(id: String) = File(root, id)
    fun filesDir(id: String) = File(dir(id), "files")
    fun file(recipe: Recipe, name: String) = File(filesDir(recipe.id), name)

    /**
     * Saves [recipe], copying in any [incoming] files (name in the recipe → file somewhere else, e.g. a draft in the
     * cache), and deleting files the recipe no longer uses.
     */
    suspend fun save(recipe: Recipe, incoming: Map<String, File> = emptyMap()): Recipe = withContext(Dispatchers.IO) {
        val files = filesDir(recipe.id).apply { mkdirs() }
        for ((name, src) in incoming) {
            val dst = File(files, name)
            if (src.canonicalPath != dst.canonicalPath) src.copyTo(dst, overwrite = true)
        }
        val keep = recipe.files.toSet()
        files.listFiles().orEmpty().filter { it.name !in keep }.forEach { it.delete() }
        writeJson(recipe)
        put(recipe)
        recipe
    }

    /** Writes a recipe that came from a backup (its files already in place). */
    fun writeRestored(recipe: Recipe) {
        filesDir(recipe.id).mkdirs()
        writeJson(recipe)
        put(recipe)
    }

    private fun writeJson(recipe: Recipe) {
        val dir = dir(recipe.id).apply { mkdirs() }
        val tmp = File(dir, "recipe.json.tmp")
        tmp.writeText(recipe.toJson().toString(1))
        tmp.renameTo(File(dir, "recipe.json"))
    }

    @Synchronized
    private fun put(recipe: Recipe) {
        _recipes.value = (_recipes.value.filter { it.id != recipe.id } + recipe).sortedByDescending { it.savedAt }
    }

    suspend fun setFavourite(id: String, favourite: Boolean) {
        val r = get(id) ?: return
        save(r.copy(favourite = favourite, updatedAt = System.currentTimeMillis()))
    }

    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        dir(id).deleteRecursively()
        synchronized(this@RecipeStore) { _recipes.value = _recipes.value.filter { it.id != id } }
        Prefs.markDeleted(id)
    }

    /** Bytes used on the phone: the recipes themselves, their pictures, and their originals. */
    data class Usage(val recipeBytes: Long, val pictureBytes: Long, val originalBytes: Long) {
        val total get() = recipeBytes + pictureBytes + originalBytes
    }

    fun usage(): Usage {
        var json = 0L
        var pictures = 0L
        var originals = 0L
        for (r in _recipes.value) {
            json += File(dir(r.id), "recipe.json").length()
            val pics = r.pictures.toSet()
            for (name in r.files) {
                val len = file(r, name).length()
                if (name in pics) pictures += len else originals += len
            }
        }
        return Usage(json, pictures, originals)
    }

    /** Tags in use, the most used first. */
    fun tags(list: List<Recipe>): List<String> =
        list.flatMap { r -> r.tags.map { it.trim() }.filter { it.isNotEmpty() } }
            .groupingBy { it.lowercase() }.eachCount()
            .entries.sortedByDescending { it.value }
            .map { e -> list.asSequence().flatMap { it.tags }.first { it.trim().lowercase() == e.key }.trim() }
}
