package io.github.stephenjoy98.recipes

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import io.github.stephenjoy98.common.localization.Localization
import io.github.stephenjoy98.recipes.cloud.Account
import io.github.stephenjoy98.recipes.cloud.SyncWorker
import io.github.stephenjoy98.recipes.data.Prefs
import io.github.stephenjoy98.recipes.store.RecipeStore
import io.github.stephenjoy98.recipes.update.UpdateWorker
import io.github.stephenjoy98.recipes.update.Updater

class RecipesApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        // Settings › Localization (app-common): how dates are written, maybe shared with my other apps.
        Localization.init(getSharedPreferences("recipes", MODE_PRIVATE))
        RecipeStore.init(this)
        Account.init(this)
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(Updater.CHANNEL_ID, "Updates", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "A new version of Cookbook Recipes is available or ready to install"
            },
        )
        UpdateWorker.schedule(this)
        SyncWorker.schedule(this)
    }
}
