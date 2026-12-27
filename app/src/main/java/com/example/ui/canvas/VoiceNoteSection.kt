package com.example.ui.canvas

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.media.VoiceNoteStorage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun VoiceNoteSection(
    voiceNotePath: String?,
    voiceNoteDurationMs: Long,
    voiceNoteStorage: VoiceNoteStorage,
    onVoiceNoteChanged: (path: String?, durationMs: Long) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isRecording by remember { mutableStateOf(false) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var activeOutputFile by remember { mutableStateOf<File?>(null) }
    var recordingStartMs by remember { mutableLongStateOf(0L) }
    var recordingElapsedMs by remember { mutableLongStateOf(0L) }

    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var playbackPosMs by remember { mutableLongStateOf(0L) }
    var playbackTotalMs by remember(voiceNotePath, voiceNoteDurationMs) {
        mutableLongStateOf(voiceNoteDurationMs.coerceAtLeast(0L))
    }

    var permissionDeniedNotice by remember { mutableStateOf(false) }

    fun stopPlayback() {
        runCatching {
            player?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        player = null
        isPlaying = false
        playbackPosMs = 0L
    }

    fun stopRecording(saveResult: Boolean) {
        val rec = recorder
        val outFile = activeOutputFile
        val elapsed = (System.currentTimeMillis() - recordingStartMs).coerceAtLeast(0L)
        recorder = null
        activeOutputFile = null
        isRecording = false

        var stoppedOk = false
        if (rec != null) {
            runCatching {
                rec.stop()
                stoppedOk = true
            }
            runCatching { rec.release() }
        }

        if (saveResult && stoppedOk && outFile != null && outFile.exists() && outFile.length() > 0L) {
            val oldPath = voiceNotePath
            if (!oldPath.isNullOrBlank() && oldPath != outFile.absolutePath) {
                scope.launch { voiceNoteStorage.deleteFile(oldPath) }
            }
            onVoiceNoteChanged(outFile.absolutePath, elapsed)
        } else if (outFile != null && outFile.exists()) {
            runCatching { outFile.delete() }
            if (saveResult) {
                Toast.makeText(
                    context,
                    context.getString(R.string.voice_note_record_failed),
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    fun startRecording() {
        stopPlayback()
        permissionDeniedNotice = false
        val file = voiceNoteStorage.createNewVoiceFile()
        val mediaRecorder = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
        } catch (_: Exception) {
            Toast.makeText(
                context,
                context.getString(R.string.voice_note_record_failed),
                Toast.LENGTH_SHORT,
            ).show()
            return
        }

        val started = runCatching {
            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(96_000)
                setAudioSamplingRate(44_100)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
        }.isSuccess

        if (started) {
            recorder = mediaRecorder
            activeOutputFile = file
            recordingStartMs = System.currentTimeMillis()
            recordingElapsedMs = 0L
            isRecording = true
        } else {
            runCatching { mediaRecorder.release() }
            runCatching { file.delete() }
            Toast.makeText(
                context,
                context.getString(R.string.voice_note_record_failed),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    fun togglePlayback() {
        val path = voiceNotePath ?: return
        if (!voiceNoteStorage.exists(path)) {
            Toast.makeText(
                context,
                context.getString(R.string.voice_note_missing_file),
                Toast.LENGTH_SHORT,
            ).show()
            return
        }

        val existing = player
        if (existing != null) {
            if (isPlaying) {
                runCatching { existing.pause() }
                isPlaying = false
            } else {
                runCatching { existing.start() }
                isPlaying = true
            }
            return
        }

        val mp = MediaPlayer()
        val prepared = runCatching {
            mp.setDataSource(path)
            mp.prepare()
            mp.setOnCompletionListener {
                isPlaying = false
                playbackPosMs = 0L
                runCatching { it.seekTo(0) }
            }
            playbackTotalMs = mp.duration.toLong().coerceAtLeast(voiceNoteDurationMs)
            mp.start()
        }.isSuccess

        if (prepared) {
            player = mp
            isPlaying = true
        } else {
            runCatching { mp.release() }
            Toast.makeText(
                context,
                context.getString(R.string.voice_note_play_failed),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            startRecording()
        } else {
            permissionDeniedNotice = true
        }
    }

    fun onRecordButtonTap() {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            startRecording()
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(isRecording) {
        while (isRecording) {
            recordingElapsedMs = (System.currentTimeMillis() - recordingStartMs).coerceAtLeast(0L)
            delay(200)
        }
    }

    LaunchedEffect(isPlaying, player) {
        while (isPlaying && player != null) {
            playbackPosMs = runCatching { player?.currentPosition?.toLong() ?: 0L }.getOrDefault(0L)
            delay(150)
        }
    }

    DisposableEffect(voiceNotePath) {
        onDispose {
            stopPlayback()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (isRecording) {
                stopRecording(saveResult = false)
            }
            stopPlayback()
        }
    }

    val hasValidFile = !voiceNotePath.isNullOrBlank() && voiceNoteStorage.exists(voiceNotePath)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.voice_note_section_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )

        when {
            isRecording -> {
                val pulseTransition = rememberInfiniteTransition(label = "voice_rec_pulse")
                val dotAlpha by pulseTransition.animateFloat(
                    initialValue = 1f,
                    targetValue = 0.25f,
                    animationSpec = infiniteRepeatable(tween(550), RepeatMode.Reverse),
                    label = "rec_dot_alpha",
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .alpha(dotAlpha)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.voice_note_recording),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = VoiceNoteStorage.formatDuration(recordingElapsedMs),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        Button(
                            onClick = { stopRecording(saveResult = true) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = Color.White,
                            ),
                            modifier = Modifier.testTag("voice_note_stop_button"),
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.voice_note_stop))
                        }
                    }
                }
            }

            hasValidFile -> {
                val safeTotal = playbackTotalMs.coerceAtLeast(1L)
                val progressFraction = (playbackPosMs.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = { togglePlayback() },
                                modifier = Modifier.testTag("voice_note_play_button"),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = stringResource(
                                            if (isPlaying) R.string.voice_note_pause else R.string.voice_note_play
                                        ),
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                LinearProgressIndicator(
                                    progress = { progressFraction },
                                    strokeCap = StrokeCap.Round,
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.22f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(CircleShape),
                                )
                                Text(
                                    text = "${VoiceNoteStorage.formatDuration(playbackPosMs)} / ${
                                        VoiceNoteStorage.formatDuration(playbackTotalMs)
                                    }",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = { onRecordButtonTap() },
                                modifier = Modifier.testTag("voice_note_rerecord_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Mic,
                                    contentDescription = stringResource(R.string.voice_note_rerecord),
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(
                                onClick = {
                                    stopPlayback()
                                    val pathToDelete = voiceNotePath
                                    onVoiceNoteChanged(null, 0L)
                                    scope.launch { voiceNoteStorage.deleteFile(pathToDelete) }
                                },
                                modifier = Modifier.testTag("voice_note_delete_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = stringResource(R.string.voice_note_delete),
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }

            else -> {
                OutlinedButton(
                    onClick = { onRecordButtonTap() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_note_record_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.voice_note_record))
                }
            }
        }

        if (permissionDeniedNotice) {
            Text(
                text = stringResource(R.string.voice_note_permission_denied),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}
