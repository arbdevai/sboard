package com.sahalos.sboard

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sahalos.sboard.clipboard.SboardClipboardManager
import com.sahalos.sboard.data.CrashLogManager
import com.sahalos.sboard.data.SboardPreferences
import com.sahalos.sboard.ui.settings.SettingsScreen
import com.sahalos.sboard.ui.theme.SboardAppTheme

class MainActivity : ComponentActivity() {

    private lateinit var preferences: SboardPreferences
    private lateinit var clipboardManager: SboardClipboardManager
    private var incomingThemeUri by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Log crash lokal (tanpa server): pasang sekali per proses.
        CrashLogManager.install(this)
        preferences = SboardPreferences(this)
        clipboardManager = SboardClipboardManager(this)

        handleIncomingIntent(intent)

        setContent {
            SboardAppTheme {
                SettingsScreen(
                    preferences = preferences,
                    clipboardManager = clipboardManager,
                    incomingThemeUri = incomingThemeUri,
                    onIncomingThemeUriConsumed = { incomingThemeUri = null }
                )
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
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
        } else if (
            intent.action == Intent.ACTION_VIEW &&
            (data.scheme == "content" || data.scheme == "file")
        ) {
            // File tema dari file manager/browser: jangan langsung dipasang.
            // SettingsScreen memvalidasi lalu meminta konfirmasi user.
            incomingThemeUri = data
        }
    }
}
