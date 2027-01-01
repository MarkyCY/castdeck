package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.example.share.ShareIntentParser
import com.example.ui.CastDeckApp
import com.example.ui.CastDeckViewModel
import com.example.ui.theme.CastDeckTheme

/**
 * Actividad principal que extiende [AppCompatActivity] para compatibilidad total con
 * Google Cast SDK y [androidx.mediarouter.app.MediaRouteButton].
 */
class MainActivity : AppCompatActivity() {

    private val viewModel: CastDeckViewModel by viewModels {
        CastDeckViewModel.Factory((application as CastDeckApplication).container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        handleIncomingIntent(intent)

        setContent {
            CastDeckTheme(darkTheme = true) {
                CastDeckApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val payload = ShareIntentParser.parse(intent) ?: return
        viewModel.handleSharedPayload(payload)
    }
}
