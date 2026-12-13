package io.github.stephenjoy98.recipes.cloud

import android.content.Context
import android.net.ConnectivityManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import io.github.stephenjoy98.recipes.data.Prefs
import io.github.stephenjoy98.recipes.store.Recipe
import io.github.stephenjoy98.recipes.store.RecipeStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Backs recipes up to Firestore under users/{uid} (only the owner can read or write it, see firestore.rules):
 *  - recipes/{id}: j = the recipe's JSON, u = its updatedAt;
 *  - files/{id}__{name}__{n}: r = recipe id, f = file name, n = part, of = parts, d = up to [CHUNK] bytes.
 * Pictures and originals are stored as chunks in Firestore because Cloud Storage for Firebase needs the paid
 * plan; the free plan's 1 GiB holds a few thousand recipes with pictures. Only changed recipes and new files
 * are sent; recipes deleted on the phone are deleted from the backup at the next backup.
 */
object Backup {
    private const val CHUNK = 900_000 // Firestore documents can be at most 1 MiB
    private val mutex = Mutex()

    private fun user() = FirebaseAuth.getInstance().currentUser ?: error("Not signed in")
    private fun userDoc() = FirebaseFirestore.getInstance().collection("users").document(user().uid)
    private fun recipesRef(): CollectionReference = userDoc().collection("recipes")
    private fun filesRef(): CollectionReference = userDoc().collection("files")

    private fun fileKey(r: Recipe, name: String, size: Long) = "${r.id}/$name:$size"
    private fun chunkId(recipeId: String, name: String, n: Int) = "${recipeId}__${name.replace('/', '_')}__$n"

    data class Summary(val recipes: Int, val files: Int, val deleted: Int, val filesSkipped: Boolean) {
        val nothing get() = recipes == 0 && files == 0 && deleted == 0
    }

    /** Whether pictures may be sent now (the "Only on Wi-Fi" setting). */
    fun filesAllowed(context: Context): Boolean {
        if (!Prefs.backupFiles.value) return false
        if (!Prefs.backupWifiOnly.value) return true
        val cm = context.getSystemService(ConnectivityManager::class.java)
        return !cm.isActiveNetworkMetered
    }

    suspend fun backUp(context: Context): Summary = mutex.withLock {
        withContext(Dispatchers.IO) {
            val remote = recipesRef().get().await().documents.associate { it.id to (it.getLong("u") ?: 0L) }
            val local = RecipeStore.recipes.value
            var recipes = 0
            var files = 0
            val uploaded = Prefs.uploadedFiles.toMutableSet()
            val sendFiles = filesAllowed(context)

            for (r in local) {
                // Files first, so a restored recipe never points at pictures the backup doesn't have yet.
                if (sendFiles) {
                    for (name in r.files) {
                        val f = RecipeStore.file(r, name)
                        if (!f.exists()) continue
                        val key = fileKey(r, name, f.length())
                        if (key in uploaded) continue
                        upload(r.id, name, f)
                        uploaded += key
                        files++
                        Prefs.setUploadedFiles(uploaded)
                    }
                }
                val known = remote[r.id]
                if (known == null || known < r.updatedAt) {
                    recipesRef().document(r.id).set(mapOf("j" to r.toJson().toString(), "u" to r.updatedAt)).await()
                    if (known != null) pruneFiles(r)
                    recipes++
                }
            }

            var deleted = 0
            val gone = Prefs.pendingDeletes
            for (id in gone) {
                if (id in remote) {
                    recipesRef().document(id).delete().await()
                    deleteFiles(id)
                    deleted++
                }
            }
            Prefs.clearDeleted(gone)
            uploaded.removeAll { key -> gone.any { key.startsWith("$it/") } }
            Prefs.setUploadedFiles(uploaded)

            val count = (remote.keys - gone + local.map { it.id }).size
            Prefs.setBackupDone(System.currentTimeMillis(), count, estimateBytes(local, uploaded))
            Summary(recipes, files, deleted, filesSkipped = Prefs.backupFiles.value && !sendFiles)
        }
    }

    private suspend fun upload(recipeId: String, name: String, file: File) {
        val bytes = file.readBytes()
        val parts = maxOf(1, (bytes.size + CHUNK - 1) / CHUNK)
        for (n in 0 until parts) {
            val slice = bytes.copyOfRange(n * CHUNK, minOf(bytes.size, (n + 1) * CHUNK))
            filesRef().document(chunkId(recipeId, name, n))
                .set(mapOf("r" to recipeId, "f" to name, "n" to n, "of" to parts, "d" to Blob.fromBytes(slice))).await()
        }
        // A smaller new version of the same file leaves old parts behind: remove them.
        var n = parts
        while (true) {
            val ref = filesRef().document(chunkId(recipeId, name, n))
            if (!ref.get().await().exists()) break
            ref.delete().await()
            n++
        }
    }

    /** Removes files the recipe no longer uses from the backup. */
    private suspend fun pruneFiles(r: Recipe) {
        val keep = r.files.toSet()
        for (doc in filesRef().whereEqualTo("r", r.id).get().await().documents) {
            if (doc.getString("f") !in keep) doc.reference.delete().await()
        }
    }

    private suspend fun deleteFiles(recipeId: String) {
        for (doc in filesRef().whereEqualTo("r", recipeId).get().await().documents) doc.reference.delete().await()
    }

    private fun estimateBytes(local: List<Recipe>, uploaded: Set<String>): Long =
        local.sumOf { it.toJson().toString().length.toLong() + 100 } +
            uploaded.sumOf { it.substringAfterLast(':').toLongOrNull() ?: 0L }

    /** What a restore would bring back. */
    class Preview(
        val total: Int,
        /** Recipes in the backup that aren't on the phone, or are newer in the backup. */
        val toRestore: List<Recipe>,
    ) {
        val isEmpty get() = total == 0
    }

    suspend fun preview(): Preview = withContext(Dispatchers.IO) {
        val docs = recipesRef().get().await().documents
        val local = RecipeStore.recipes.value.associateBy { it.id }
        val gone = Prefs.pendingDeletes
        val list = docs.mapNotNull { d -> parse(d) }.filter { r ->
            r.id !in gone && (local[r.id]?.updatedAt ?: -1L) < r.updatedAt
        }
        Preview(docs.size, list)
    }

    private fun parse(d: DocumentSnapshot): Recipe? = runCatching { Recipe.fromJson(JSONObject(d.getString("j")!!)) }.getOrNull()

    /** Restores [preview]'s recipes with their pictures and originals; returns how many. */
    suspend fun restore(preview: Preview, onProgress: (Int) -> Unit = {}): Int = mutex.withLock {
        withContext(Dispatchers.IO) {
            val uploaded = Prefs.uploadedFiles.toMutableSet()
            var done = 0
            for (r in preview.toRestore) {
                val chunks = filesRef().whereEqualTo("r", r.id).get().await().documents.groupBy { it.getString("f") }
                val dir = RecipeStore.filesDir(r.id).apply { mkdirs() }
                for ((name, parts) in chunks) {
                    if (name == null || name !in r.files) continue
                    val out = ByteArrayOutputStream()
                    parts.sortedBy { it.getLong("n") ?: 0 }.forEach { p -> p.getBlob("d")?.let { out.write(it.toBytes()) } }
                    val f = File(dir, name)
                    f.writeBytes(out.toByteArray())
                    uploaded += fileKey(r, name, f.length())
                }
                RecipeStore.writeRestored(r)
                done++
                onProgress(done)
            }
            Prefs.setUploadedFiles(uploaded)
            done
        }
    }
}
