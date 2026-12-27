package com.example.tile

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import com.example.MainActivity
import com.example.R

/**
 * Android Quick Settings Tile ("Quick MindFlow") allowing instant one-tap mind map
 * creation right from the notification shade. Handles API 34+ PendingIntent collapse
 * and locked-screen unlockAndRun safely.
 */
@RequiresApi(Build.VERSION_CODES.N)
class QuickMindFlowTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            label = getString(R.string.qs_tile_label)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                subtitle = getString(R.string.qs_tile_subtitle)
            }
            icon = Icon.createWithResource(this@QuickMindFlowTileService, R.drawable.ic_launcher_monochrome)
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val launchAction = {
            val intent = Intent(this, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                data = Uri.parse(MainActivity.URI_NEW_MAP)
                putExtra(MainActivity.EXTRA_QUICK_CREATE_MAP, true)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pendingIntent = PendingIntent.getActivity(
                    this,
                    REQUEST_CODE_TILE,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                startActivityAndCollapse(pendingIntent)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        }

        if (isLocked) {
            unlockAndRun(launchAction)
        } else {
            launchAction()
        }
    }

    companion object {
        private const val REQUEST_CODE_TILE = 7201
    }
}
