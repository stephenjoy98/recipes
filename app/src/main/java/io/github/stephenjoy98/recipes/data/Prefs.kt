package io.github.stephenjoy98.recipes.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Which releases the updater offers: every build, stable ones, or stable ones with new features only. */
enum class UpdateFrequency { BETA, STABLE, STABLE_FEATURES }

/** App settings as StateFlows, saved in SharedPreferences. Call [init] once from the Application. */
object Prefs {
    private lateinit var prefs: SharedPreferences

    private val _theme = MutableStateFlow(ThemeMode.SYSTEM)
    val theme: StateFlow<ThemeMode> = _theme
    private val _dynamicColor = MutableStateFlow(true)
    val dynamicColor: StateFlow<Boolean> = _dynamicColor
    private val _expressive = MutableStateFlow(true)
    val expressive: StateFlow<Boolean> = _expressive

    // Updates (see update/Updater): off by default, as in heat-map; the sheet offers each new version instead.
    private val _autoUpdate = MutableStateFlow(false)
    val autoUpdate: StateFlow<Boolean> = _autoUpdate
    private val _updateWifiOnly = MutableStateFlow(true)
    val updateWifiOnly: StateFlow<Boolean> = _updateWifiOnly
    private val _updateFrequency = MutableStateFlow(UpdateFrequency.STABLE)
    val updateFrequency: StateFlow<UpdateFrequency> = _updateFrequency

    // Backup (see cloud/Backup).
    private val _autoBackup = MutableStateFlow(true)
    val autoBackup: StateFlow<Boolean> = _autoBackup
    private val _backupEveryHours = MutableStateFlow(24)
    val backupEveryHours: StateFlow<Int> = _backupEveryHours
    private val _backupFiles = MutableStateFlow(true)
    val backupFiles: StateFlow<Boolean> = _backupFiles
    private val _backupWifiOnly = MutableStateFlow(false)
    val backupWifiOnly: StateFlow<Boolean> = _backupWifiOnly
    private val _lastBackup = MutableStateFlow(0L)
    val lastBackup: StateFlow<Long> = _lastBackup
    private val _backupCount = MutableStateFlow(0)
    /** Recipes in the backup after the last backup. */
    val backupCount: StateFlow<Int> = _backupCount
    private val _cloudBytes = MutableStateFlow(0L)
    /** About how much the backup holds, counted as it's written (Firestore can't be asked). */
    val cloudBytes: StateFlow<Long> = _cloudBytes

    val BACKUP_FREQUENCIES = listOf(6, 12, 24, 168)

    fun init(context: Context) {
        prefs = context.getSharedPreferences("recipes", Context.MODE_PRIVATE)
        _theme.value = enumOr(prefs.getString("theme", null), ThemeMode.SYSTEM)
        _dynamicColor.value = prefs.getBoolean("dynamic_color", true)
        _expressive.value = prefs.getBoolean("expressive", true)
        _autoUpdate.value = prefs.getBoolean("auto_update", false)
        _updateWifiOnly.value = prefs.getBoolean("update_wifi_only", true)
        _updateFrequency.value = enumOr(prefs.getString("update_frequency", null), UpdateFrequency.STABLE)
        _autoBackup.value = prefs.getBoolean("auto_backup", true)
        _backupEveryHours.value = prefs.getInt("backup_every_hours", 24).takeIf { it in BACKUP_FREQUENCIES } ?: 24
        _backupFiles.value = prefs.getBoolean("backup_files", true)
        _backupWifiOnly.value = prefs.getBoolean("backup_wifi_only", false)
        _lastBackup.value = prefs.getLong("last_backup", 0L)
        _backupCount.value = prefs.getInt("backup_count", 0)
        _cloudBytes.value = prefs.getLong("cloud_bytes", 0L)
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, fallback: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: fallback

    fun setTheme(v: ThemeMode) { _theme.value = v; prefs.edit().putString("theme", v.name).apply() }
    fun setDynamicColor(v: Boolean) { _dynamicColor.value = v; prefs.edit().putBoolean("dynamic_color", v).apply() }
    fun setExpressive(v: Boolean) { _expressive.value = v; prefs.edit().putBoolean("expressive", v).apply() }
    fun setAutoUpdate(v: Boolean) { _autoUpdate.value = v; prefs.edit().putBoolean("auto_update", v).apply() }
    fun setUpdateWifiOnly(v: Boolean) { _updateWifiOnly.value = v; prefs.edit().putBoolean("update_wifi_only", v).apply() }
    fun setUpdateFrequency(v: UpdateFrequency) { _updateFrequency.value = v; prefs.edit().putString("update_frequency", v.name).apply() }
    fun setAutoBackup(v: Boolean) { _autoBackup.value = v; prefs.edit().putBoolean("auto_backup", v).apply() }
    fun setBackupEveryHours(v: Int) { _backupEveryHours.value = v; prefs.edit().putInt("backup_every_hours", v).apply() }
    fun setBackupFiles(v: Boolean) { _backupFiles.value = v; prefs.edit().putBoolean("backup_files", v).apply() }
    fun setBackupWifiOnly(v: Boolean) { _backupWifiOnly.value = v; prefs.edit().putBoolean("backup_wifi_only", v).apply() }

    fun setBackupDone(time: Long, count: Int, cloudBytes: Long) {
        _lastBackup.value = time; _backupCount.value = count; _cloudBytes.value = cloudBytes
        prefs.edit().putLong("last_backup", time).putInt("backup_count", count).putLong("cloud_bytes", cloudBytes).apply()
    }

    /** The release (label + build) last announced in a notification, so each is announced once. */
    var lastUpdateNotified: String?
        get() = prefs.getString("update_notified", null)
        set(v) { prefs.edit().putString("update_notified", v).apply() }

    // "What's new": the version the user last saw, and whether this is the first run.
    var lastSeenVersion: String?
        get() = prefs.getString("last_seen_version", null)
        set(v) { prefs.edit().putString("last_seen_version", v).apply() }

    /** Recipes deleted on the phone that the backup still has; the next backup deletes them there too. */
    val pendingDeletes: Set<String> get() = prefs.getStringSet("pending_deletes", emptySet()).orEmpty()

    @Synchronized
    fun markDeleted(id: String) { prefs.edit().putStringSet("pending_deletes", pendingDeletes + id).apply() }

    @Synchronized
    fun clearDeleted(ids: Collection<String>) { prefs.edit().putStringSet("pending_deletes", pendingDeletes - ids.toSet()).apply() }

    /** Files already in the backup, as "recipeId/name:size", so they're uploaded once. */
    val uploadedFiles: Set<String> get() = prefs.getStringSet("uploaded_files", emptySet()).orEmpty()

    @Synchronized
    fun setUploadedFiles(v: Set<String>) { prefs.edit().putStringSet("uploaded_files", v).apply() }
}
