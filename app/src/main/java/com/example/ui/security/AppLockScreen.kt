package com.example.ui.security

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.security.AppLockManager
import com.example.ui.theme.MindFlowTheme

@Composable
fun AppLockScreen(
    appLockManager: AppLockManager,
    biometricEnabled: Boolean,
    onUnlocked: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val canBiometric = remember(biometricEnabled) {
        biometricEnabled && appLockManager.canUseBiometrics()
    }
    var pin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val wrongPinMsg = stringResource(R.string.lock_wrong_pin)
    val bioTitle = stringResource(R.string.lock_biometric_title)
    val bioSubtitle = stringResource(R.string.lock_biometric_subtitle)
    val bioCancel = stringResource(R.string.lock_use_pin)

    fun launchBiometric() {
        val act = activity ?: return
        appLockManager.promptBiometricUnlock(
            activity = act,
            title = bioTitle,
            subtitle = bioSubtitle,
            cancelLabel = bioCancel,
            onSuccess = onUnlocked,
            onFallbackPin = { err ->
                if (!err.isNullOrBlank()) errorMessage = err
            },
        )
    }

    LaunchedEffect(canBiometric) {
        if (canBiometric) {
            launchBiometric()
        }
    }

    fun appendDigit(d: String) {
        if (pin.length >= 4) return
        errorMessage = null
        val next = pin + d
        pin = next
        if (next.length == 4) {
            if (appLockManager.verifyPin(next)) {
                appLockManager.unlock()
                onUnlocked()
            } else {
                errorMessage = wrongPinMsg
                pin = ""
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("app_lock_screen"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(68.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.lock_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = errorMessage ?: stringResource(R.string.lock_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (errorMessage != null) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }

            PinDotIndicator(length = pin.length, isError = errorMessage != null)

            Spacer(modifier = Modifier.height(8.dp))

            PinKeypad(
                showBiometric = canBiometric,
                onDigit = ::appendDigit,
                onBackspace = {
                    if (pin.isNotEmpty()) pin = pin.dropLast(1)
                    errorMessage = null
                },
                onBiometric = ::launchBiometric,
            )
        }
    }
}

@Composable
fun SetupPinDialog(
    onDismiss: () -> Unit,
    onPinConfirmed: (String) -> Unit,
) {
    var firstPin by remember { mutableStateOf<String?>(null) }
    var currentInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val mismatchMsg = stringResource(R.string.pin_mismatch)

    fun onDigit(d: String) {
        if (currentInput.length >= 4) return
        errorMsg = null
        val next = currentInput + d
        currentInput = next
        if (next.length == 4) {
            if (firstPin == null) {
                firstPin = next
                currentInput = ""
            } else if (firstPin == next) {
                onPinConfirmed(next)
            } else {
                errorMsg = mismatchMsg
                firstPin = null
                currentInput = ""
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    if (firstPin == null) R.string.pin_setup_title
                    else R.string.pin_confirm_title
                ),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                }
                PinDotIndicator(length = currentInput.length, isError = errorMsg != null)
                PinKeypad(
                    showBiometric = false,
                    onDigit = ::onDigit,
                    onBackspace = {
                        if (currentInput.isNotEmpty()) currentInput = currentInput.dropLast(1)
                    },
                    onBiometric = {},
                    compact = true,
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun PinDotIndicator(length: Int, isError: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        repeat(4) { idx ->
            val filled = idx < length
            Surface(
                shape = CircleShape,
                color = when {
                    isError -> MaterialTheme.colorScheme.error
                    filled -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.surfaceVariant
                },
                border = if (!filled && !isError) {
                    BorderStroke(1.5.dp, MindFlowTheme.extras.subtleBorder)
                } else null,
                modifier = Modifier.size(16.dp),
            ) {}
        }
    }
}

@Composable
private fun PinKeypad(
    showBiometric: Boolean,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onBiometric: () -> Unit,
    compact: Boolean = false,
) {
    val keySize = if (compact) 56.dp else 72.dp
    val spacing = if (compact) 12.dp else 18.dp
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(spacing),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                row.forEach { digit ->
                    PinKeyButton(
                        size = keySize,
                        testTag = "pin_key_$digit",
                        onClick = { onDigit(digit) },
                    ) {
                        Text(
                            text = digit,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
            if (showBiometric) {
                PinKeyButton(
                    size = keySize,
                    testTag = "pin_key_biometric",
                    onClick = onBiometric,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Fingerprint,
                        contentDescription = stringResource(R.string.settings_biometric),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp),
                    )
                }
            } else {
                Spacer(modifier = Modifier.size(keySize))
            }

            PinKeyButton(
                size = keySize,
                testTag = "pin_key_0",
                onClick = { onDigit("0") },
            ) {
                Text(
                    text = "0",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            PinKeyButton(
                size = keySize,
                testTag = "pin_key_backspace",
                onClick = onBackspace,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Backspace,
                    contentDescription = "Delete digit",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@Composable
private fun PinKeyButton(
    size: androidx.compose.ui.unit.Dp,
    testTag: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = if (size >= 68.dp) CircleShape else RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MindFlowTheme.extras.subtleBorder),
        modifier = Modifier
            .size(size)
            .clip(if (size >= 68.dp) CircleShape else RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}
