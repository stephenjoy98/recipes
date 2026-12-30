package io.github.stephenjoy98.recipes.ui

import io.github.stephenjoy98.common.ui.*

import androidx.compose.foundation.layout.size
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.stephenjoy98.common.haptics.*
import io.github.stephenjoy98.common.settings.BackupPage
import io.github.stephenjoy98.common.settings.BackupSwitch
import io.github.stephenjoy98.common.settings.PhoneStorage
import io.github.stephenjoy98.common.settings.SignInRow
import io.github.stephenjoy98.common.settings.StoragePart
import io.github.stephenjoy98.common.settings.rememberBackupWork
import io.github.stephenjoy98.recipes.cloud.Account
import io.github.stephenjoy98.recipes.cloud.Backup
import io.github.stephenjoy98.recipes.cloud.FirebaseGate
import io.github.stephenjoy98.recipes.cloud.SyncWorker
import io.github.stephenjoy98.recipes.data.Prefs
import io.github.stephenjoy98.recipes.store.RecipeStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Backing recipes up and restoring: app-common's page, the same in every app. */
@Composable
fun BackupScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val haptic = rememberHaptic()
    val snackbar = remember { SnackbarHostState() }
    val work = rememberBackupWork(snackbar)
    val possible = remember { FirebaseGate.isConfigured(context) }
    val user by Account.user.collectAsStateWithLifecycle()
    val last by Prefs.lastBackup.collectAsStateWithLifecycle()
    val count by Prefs.backupCount.collectAsStateWithLifecycle()
    val auto by Prefs.autoBackup.collectAsStateWithLifecycle()
    val every by Prefs.backupEveryHours.collectAsStateWithLifecycle()
    val cloud by Prefs.cloudBytes.collectAsStateWithLifecycle()
    var preview by remember { mutableStateOf<Backup.Preview?>(null) }
    val withFiles by Prefs.backupFiles.collectAsStateWithLifecycle()
    val wifiOnly by Prefs.backupWifiOnly.collectAsStateWithLifecycle()
    val recipes by RecipeStore.recipes.collectAsStateWithLifecycle()
    val phone by produceState<PhoneStorage?>(null, recipes) {
        value = withContext(Dispatchers.IO) {
            val u = RecipeStore.usage()
            PhoneStorage.measure(context, listOf(StoragePart("Recipes", u.recipeBytes), StoragePart("Pictures", u.pictureBytes), StoragePart("Originals", u.originalBytes)))
        }
    }

    SettingsPage("Backup", onBack, snackbar) {
        BackupPage(
            "Cookbook Recipes", work, user != null, user?.email,
            signIn = { SignInRow(possible, "To back up your recipes", snackbar, { Account.signIn(it) }) { SyncWorker.runNow(context, changed = true) } },
            last = last, held = if (count == 1) "1 recipe" else "$count recipes",
            onBackUp = {
                work.start("Backing up…", "Backup failed") {
                    val did = Backup.backUp(context)
                    val what = listOfNotNull(
                        did.recipes.takeIf { it > 0 }?.let { if (it == 1) "1 recipe" else "$it recipes" },
                        did.files.takeIf { it > 0 }?.let { if (it == 1) "1 picture" else "$it pictures and files" },
                        did.deleted.takeIf { it > 0 }?.let { "$it deleted" },
                    )
                    (if (did.nothing) "Already up to date" else what.joinToString(", ", prefix = "Backed up: ")) + if (did.filesSkipped) ". Pictures wait for Wi-Fi." else ""
                }
            },
            onRestore = {
                work.start("Checking your backup…", "Couldn't read your backup") {
                    val held = Backup.preview()
                    if (held.isEmpty) "There's nothing in your backup yet" else { haptic(Haptic.WARNING); preview = held; null }
                }
            },
            automatic = auto, onAutomatic = Prefs::setAutoBackup,
            everyHours = every, onEveryHours = { Prefs.setBackupEveryHours(it); SyncWorker.schedule(context) },
            phone = phone, cloud = listOf(StoragePart("Backup", cloud)),
            switches = {
                BackupSwitch("Back up pictures and originals", "Photos, screenshots, PDFs and saved pages too", withFiles, onChange = Prefs::setBackupFiles)
                BackupSwitch("Only on Wi-Fi", "Pictures wait for Wi-Fi; recipes use any connection", wifiOnly && withFiles, enabled = withFiles, onChange = Prefs::setBackupWifiOnly)
            },
        )
    }

    preview?.let { p ->
        WideAlertDialog(
            onDismiss = { preview = null },
            title = "Restore from backup?",
            text = {
                Text(
                    if (p.toRestore.isEmpty()) "Your backup has ${p.total} recipes, and this phone already has all of them."
                    else "Your backup has ${p.total} recipes. ${p.toRestore.size} of them " +
                        (if (p.toRestore.size == 1) "isn't" else "aren't") + " on this phone or " +
                        (if (p.toRestore.size == 1) "is" else "are") + " newer in the backup, and will be restored with their pictures. " +
                        "Recipes only on this phone stay as they are.",
                )
            },
            confirm = {
                TextButton(enabled = p.toRestore.isNotEmpty(), onClick = tapped {
                    preview = null
                    work.start("Restoring…", "Restore failed") {
                        val n = Backup.restore(p) { done -> work.doing = "Restoring… $done of ${p.toRestore.size}" }
                        if (n == 1) "Restored 1 recipe" else "Restored $n recipes"
                    }
                }) { Text("Restore") }
            },
            dismiss = { TextButton(onClick = tapped { preview = null }) { Text("Cancel") } },
        )
    }
}
