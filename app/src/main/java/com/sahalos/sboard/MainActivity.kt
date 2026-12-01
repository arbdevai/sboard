package com.sahalos.sboard

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.sahalos.sboard.clipboard.SboardClipboardManager
import com.sahalos.sboard.data.CrashLogManager
import com.sahalos.sboard.data.SboardPreferences
import com.sahalos.sboard.sync.ClipboardSyncManager
import com.sahalos.sboard.ui.settings.SettingsScreen
import com.sahalos.sboard.ui.theme.SboardAppTheme

class MainActivity : ComponentActivity() {

    private lateinit var preferences: SboardPreferences
    private lateinit var clipboardManager: SboardClipboardManager
    private lateinit var syncManager: ClipboardSyncManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Log crash lokal (tanpa server): pasang sekali per proses.
        CrashLogManager.install(this)
        preferences = SboardPreferences(this)
        clipboardManager = SboardClipboardManager(this)
        syncManager = ClipboardSyncManager.get(this)
        syncManager.attachClipboardManager(clipboardManager)
        syncManager.start()

        handleIncomingIntent(intent)

        setContent {
            SboardAppTheme {
                SettingsScreen(
                    preferences = preferences,
                    clipboardManager = clipboardManager,
                    syncManager = syncManager
                )
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        syncManager.stop()
        clipboardManager.destroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val data: Uri = intent?.data ?: return
        if (data.scheme == "sboard" && data.host == "theme") {
            val downloadUrl = data.getQueryParameter("download")
            if (!downloadUrl.isNullOrEmpty()) {
                Toast.makeText(this, "Tautan tema terdeteksi: $downloadUrl", Toast.LENGTH_SHORT).show()
            }
        } else if (intent.action == Intent.ACTION_VIEW && data.path?.endsWith(".sboard-theme") == true) {
            Toast.makeText(this, "Memproses berkas tema Sboard...", Toast.LENGTH_SHORT).show()
        }
    }
}
