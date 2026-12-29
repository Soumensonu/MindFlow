package com.example

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.network.AppReleaseInfo
import com.example.data.network.GitHubUpdateChecker
import com.example.data.network.UpdateCheckResult
import com.example.data.preferences.LocaleStorage
import com.example.data.preferences.MindFlowSettings
import com.example.data.preferences.ThemeMode
import com.example.ui.navigation.MindFlowNavGraph
import com.example.ui.security.AppLockScreen
import com.example.ui.settings.UpdateAvailableDialog
import com.example.ui.splash.AnimatedSplashScreen
import com.example.ui.theme.MindFlowTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private var backgroundedAtMs: Long = 0L
    private val deepLinkFlow = MutableStateFlow<Pair<Long, Long>?>(null)
    private val quickCreateFlow = MutableStateFlow(false)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleStorage.wrapContext(newBase))
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            backgroundedAtMs = SystemClock.elapsedRealtime()
        }
    }

    override fun onStart() {
        super.onStart()
        val leftAt = backgroundedAtMs
        if (leftAt > 0L) {
            backgroundedAtMs = 0L
            val awayMs = SystemClock.elapsedRealtime() - leftAt
            // Grace window prevents SAF file pickers and Photo Picker from triggering lock immediately
            if (awayMs > BACKGROUND_LOCK_GRACE_MS) {
                (application as? MindFlowApplication)?.container?.appLockManager?.lockIfEnabled()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition { false }
        splashScreen.setOnExitAnimationListener { splashViewProvider ->
            splashViewProvider.remove()
        }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        handleIncomingIntent(intent)

        val container = (application as MindFlowApplication).container

        setContent {
            val settings by container.repository.settingsFlow.collectAsStateWithLifecycle(
                initialValue = MindFlowSettings(),
            )
            val isSystemDark = isSystemInDarkTheme()
            val isDarkMode = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemDark
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }

            val isLocked by container.appLockManager.isLocked.collectAsStateWithLifecycle()
            val biometricEnabled by container.appLockManager.biometricEnabledFlow.collectAsStateWithLifecycle()
            val pendingDeepLink by deepLinkFlow.collectAsStateWithLifecycle()
            val pendingQuickCreate by quickCreateFlow.collectAsStateWithLifecycle()
            var showSplash by remember { mutableStateOf(true) }
            var launchRelease by remember { mutableStateOf<AppReleaseInfo?>(null) }

            // Non-intrusive, throttled once-per-day OTA update check (skips silently when offline)
            LaunchedEffect(showSplash) {
                if (showSplash) return@LaunchedEffect
                val now = System.currentTimeMillis()
                val last = container.aiConfigStorage.getLastUpdateCheckMs()
                if (now - last >= GitHubUpdateChecker.ONE_DAY_MS) {
                    container.aiConfigStorage.setLastUpdateCheckMs(now)
                    when (val res = GitHubUpdateChecker.checkLatestRelease(this@MainActivity)) {
                        is UpdateCheckResult.UpdateAvailable -> launchRelease = res.release
                        else -> Unit
                    }
                }
            }

            LaunchedEffect(isDarkMode, showSplash) {
                val useDarkBars = showSplash || isDarkMode
                val barStyle = if (useDarkBars) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle,
                )
            }

            MindFlowTheme(
                darkTheme = isDarkMode,
                language = settings.language,
            ) {
                Crossfade(
                    targetState = showSplash,
                    animationSpec = tween(durationMillis = 400),
                    label = "splash_to_app_crossfade",
                ) { isShowingSplash ->
                    if (isShowingSplash) {
                        AnimatedSplashScreen(
                            onFinished = { showSplash = false },
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize()) {
                            MindFlowNavGraph(
                                repository = container.repository,
                                imageStorage = container.imageStorage,
                                voiceNoteStorage = container.voiceNoteStorage,
                                backupManager = container.backupManager,
                                appLockManager = container.appLockManager,
                                aiConfigStorage = container.aiConfigStorage,
                                aiChatHistoryStorage = container.aiChatHistoryStorage,
                                geminiClient = container.geminiApiClient,
                                driveBackupConfigStorage = container.driveBackupConfigStorage,
                                driveBackupClient = container.driveBackupClient,
                                syncEngine = container.syncEngine,
                                safetySnapshotStorage = container.safetySnapshotStorage,
                                pendingDeepLink = pendingDeepLink,
                                onConsumeDeepLink = { deepLinkFlow.value = null },
                                pendingQuickCreate = pendingQuickCreate,
                                onConsumeQuickCreate = { quickCreateFlow.value = false },
                            )
                            if (isLocked) {
                                AppLockScreen(
                                    appLockManager = container.appLockManager,
                                    biometricEnabled = biometricEnabled,
                                    onUnlocked = { container.appLockManager.unlock() },
                                )
                            }
                            launchRelease?.let { release ->
                                UpdateAvailableDialog(
                                    release = release,
                                    onMessage = { msg ->
                                        Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
                                    },
                                    onDismiss = { launchRelease = null },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val uri = intent.data
        val isQuickNew = intent.getBooleanExtra(EXTRA_QUICK_CREATE_MAP, false) ||
            (uri?.scheme.equals("mindflow", ignoreCase = true) && uri?.host.equals("new", ignoreCase = true))
        if (isQuickNew) {
            quickCreateFlow.value = true
            intent.removeExtra(EXTRA_QUICK_CREATE_MAP)
            return
        }
        parseMindFlowDeepLink(uri)?.let { deepLinkFlow.value = it }
    }

    /**
     * Parses `mindflow://map/{mapId}/node/{nodeId}` deep links into (mapId, nodeId).
     */
    private fun parseMindFlowDeepLink(uri: Uri?): Pair<Long, Long>? {
        if (uri == null) return null
        if (!uri.scheme.equals("mindflow", ignoreCase = true)) return null
        if (!uri.host.equals("map", ignoreCase = true)) return null
        val segments = uri.pathSegments
        val mapId = segments.getOrNull(0)?.toLongOrNull() ?: return null
        val nodeId = if (segments.getOrNull(1) == "node") {
            segments.getOrNull(2)?.toLongOrNull() ?: -1L
        } else {
            -1L
        }
        return mapId to nodeId
    }

    companion object {
        private const val BACKGROUND_LOCK_GRACE_MS = 20_000L
        const val URI_NEW_MAP = "mindflow://new"
        const val EXTRA_QUICK_CREATE_MAP = "extra_quick_create_map"
    }
}
