package com.example

import android.app.Application
import com.example.data.local.MindFlowDatabase
import com.example.data.media.ImageAttachmentStorage
import com.example.data.media.VoiceNoteStorage
import com.example.data.network.GeminiApiClient
import com.example.data.network.GoogleDriveBackupClient
import com.example.data.preferences.ThemePreferences
import com.example.data.repository.MindFlowRepository
import com.example.data.security.AiChatHistoryStorage
import com.example.data.security.AiConfigStorage
import com.example.data.security.AppLockManager
import com.example.data.security.DriveBackupConfigStorage
import com.example.domain.backup.MapSafetySnapshotStorage
import com.example.domain.backup.MindFlowBackupManager
import com.example.domain.backup.MindFlowSyncEngine
import com.example.widget.MindFlowWidgetProvider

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
    val voiceNoteStorage: VoiceNoteStorage by lazy {
        VoiceNoteStorage(application)
    }
    val safetySnapshotStorage: MapSafetySnapshotStorage by lazy {
        MapSafetySnapshotStorage(application)
    }
    val appLockManager: AppLockManager by lazy {
        AppLockManager(application)
    }
    val aiConfigStorage: AiConfigStorage by lazy {
        AiConfigStorage(application)
    }
    val aiChatHistoryStorage: AiChatHistoryStorage by lazy {
        AiChatHistoryStorage(application)
    }
    val geminiApiClient: GeminiApiClient by lazy {
        GeminiApiClient(application, aiConfigStorage)
    }
    val driveBackupConfigStorage: DriveBackupConfigStorage by lazy {
        DriveBackupConfigStorage(application)
    }
    val driveBackupClient: GoogleDriveBackupClient by lazy {
        GoogleDriveBackupClient(application, driveBackupConfigStorage)
    }
    val backupManager: MindFlowBackupManager by lazy {
        MindFlowBackupManager(database, imageStorage, voiceNoteStorage, themePreferences)
    }
    val syncEngine: MindFlowSyncEngine by lazy {
        MindFlowSyncEngine(
            database = database,
            imageStorage = imageStorage,
            voiceNoteStorage = voiceNoteStorage,
            themePreferences = themePreferences,
            backupManager = backupManager,
            configStorage = driveBackupConfigStorage,
            driveClient = driveBackupClient,
            onMapsChanged = { MindFlowWidgetProvider.requestRefresh(application) },
        )
    }
    val repository: MindFlowRepository by lazy {
        MindFlowRepository(
            database = database,
            themePreferences = themePreferences,
            onMapsChanged = { MindFlowWidgetProvider.requestRefresh(application) },
            onMapDeleted = { mapId -> driveBackupConfigStorage.recordMapDeleted(mapId) },
            onDataMutated = { syncEngine.scheduleDebouncedAutoSync() },
        )
    }
}

class MindFlowApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.syncEngine.triggerLaunchAutoSync()
    }
}
