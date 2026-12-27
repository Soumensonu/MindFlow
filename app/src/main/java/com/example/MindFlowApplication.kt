package com.example

import android.app.Application
import com.example.data.local.MindFlowDatabase
import com.example.data.media.ImageAttachmentStorage
import com.example.data.network.GeminiApiClient
import com.example.data.preferences.ThemePreferences
import com.example.data.repository.MindFlowRepository
import com.example.data.security.AiConfigStorage
import com.example.data.security.AppLockManager
import com.example.domain.backup.MindFlowBackupManager

class AppContainer(application: Application) {
    val database: MindFlowDatabase by lazy {
        MindFlowDatabase.getInstance(application)
    }
    val themePreferences: ThemePreferences by lazy {
        ThemePreferences(application)
    }
    val imageStorage: ImageAttachmentStorage by lazy {
        ImageAttachmentStorage(application)
    }
    val appLockManager: AppLockManager by lazy {
        AppLockManager(application)
    }
    val aiConfigStorage: AiConfigStorage by lazy {
        AiConfigStorage(application)
    }
    val geminiApiClient: GeminiApiClient by lazy {
        GeminiApiClient(application, aiConfigStorage)
    }
    val backupManager: MindFlowBackupManager by lazy {
        MindFlowBackupManager(database, imageStorage)
    }
    val repository: MindFlowRepository by lazy {
        MindFlowRepository(database, themePreferences)
    }
}

class MindFlowApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
