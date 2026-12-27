package com.example

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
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
import com.example.data.preferences.LocaleStorage
import com.example.data.preferences.MindFlowSettings
import com.example.data.preferences.ThemeMode
import com.example.ui.navigation.MindFlowNavGraph
import com.example.ui.security.AppLockScreen
import com.example.ui.splash.AnimatedSplashScreen
import com.example.ui.theme.MindFlowTheme

class MainActivity : ComponentActivity() {

    private var backgroundedAtMs: Long = 0L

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
            var showSplash by remember { mutableStateOf(true) }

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

            MindFlowTheme(darkTheme = isDarkMode) {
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
                                backupManager = container.backupManager,
                                appLockManager = container.appLockManager,
                            )
                            if (isLocked) {
                                AppLockScreen(
                                    appLockManager = container.appLockManager,
                                    biometricEnabled = biometricEnabled,
                                    onUnlocked = { container.appLockManager.unlock() },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        private const val BACKGROUND_LOCK_GRACE_MS = 20_000L
    }
}
