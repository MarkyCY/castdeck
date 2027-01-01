package com.example.cast

import android.content.Context
import com.example.core.CastReceiverIds
import com.google.android.gms.cast.LaunchOptions
import com.google.android.gms.cast.framework.CastOptions
import com.google.android.gms.cast.framework.OptionsProvider
import com.google.android.gms.cast.framework.SessionProvider
import com.google.android.gms.cast.framework.media.CastMediaOptions
import com.google.android.gms.cast.framework.media.MediaIntentReceiver
import com.google.android.gms.cast.framework.media.NotificationOptions

/**
 * Proveedor de configuración del Google Cast SDK.
 * Inicia con el receptor multimedia por defecto (CC1AD845) y permite cambiar dinámicamente
 * a DashCast (84912283) al enviar una URL web.
 */
class CastOptionsProvider : OptionsProvider {

    override fun getCastOptions(context: Context): CastOptions {
        val notificationOptions = NotificationOptions.Builder()
            .setActions(
                listOf(
                    MediaIntentReceiver.ACTION_REWIND,
                    MediaIntentReceiver.ACTION_TOGGLE_PLAYBACK,
                    MediaIntentReceiver.ACTION_FORWARD,
                    MediaIntentReceiver.ACTION_STOP_CASTING
                ),
                intArrayOf(1, 3)
            )
            .build()

        val mediaOptions = CastMediaOptions.Builder()
            .setNotificationOptions(notificationOptions)
            .build()

        val launchOptions = LaunchOptions.Builder()
            .setRelaunchIfRunning(false)
            .build()

        return CastOptions.Builder()
            .setReceiverApplicationId(CastReceiverIds.DEFAULT_MEDIA)
            .setLaunchOptions(launchOptions)
            .setCastMediaOptions(mediaOptions)
            .setResumeSavedSession(true)
            .setStopReceiverApplicationWhenEndingSession(false)
            .build()
    }

    override fun getAdditionalSessionProviders(context: Context): List<SessionProvider>? = null
}
