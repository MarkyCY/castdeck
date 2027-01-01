package com.example.ui.components

import android.content.Context
import android.view.ContextThemeWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.mediarouter.app.MediaRouteButton
import com.example.R
import com.example.core.CastConnectionStatus
import com.example.core.CastSessionState
import com.google.android.gms.cast.framework.CastButtonFactory

/**
 * Botón oficial de Google Cast SDK (MediaRouteButton) embebido en Compose.
 */
@Composable
fun SystemCastRouteButton(
    modifier: Modifier = Modifier
) {
    AndroidView(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .testTag("system_cast_button"),
        factory = { context ->
            val themedContext = ContextThemeWrapper(context, R.style.Theme_CastDeck)
            MediaRouteButton(themedContext).apply {
                contentDescription = context.getString(R.string.cast_button_desc)
                runCatching {
                    CastButtonFactory.setUpMediaRouteButton(context.applicationContext, this)
                }
            }
        }
    )
}

/**
 * Pastilla interactiva de estado de conexión que abre el selector de Chromecast.
 */
@Composable
fun CastStatusPill(
    session: CastSessionState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isConnected = session.connectionStatus == CastConnectionStatus.CONNECTED
    val isConnecting = session.connectionStatus == CastConnectionStatus.CONNECTING

    val containerColor = when {
        isConnected -> MaterialTheme.colorScheme.secondaryContainer
        isConnecting -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = when {
        isConnected -> MaterialTheme.colorScheme.secondary
        isConnecting -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderColor = when {
        isConnected -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
        isConnecting -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    val label = when {
        isConnected -> session.connectedDeviceName ?: stringResource(R.string.cast_status_connected, "Chromecast")
        isConnecting -> stringResource(R.string.cast_status_connecting)
        session.discoveredDevices.isNotEmpty() -> "${session.discoveredDevices.size} disp."
        else -> stringResource(R.string.cast_status_disconnected)
    }

    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .testTag("cast_status_pill"),
        shape = RoundedCornerShape(50),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isConnecting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = contentColor
                )
            } else {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isConnected) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
                        contentDescription = stringResource(R.string.cast_button_desc),
                        tint = contentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (isConnected || isConnecting) contentColor else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (isConnected) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary)
                )
            }
        }
    }
}

/** Utilidad para lanzar el diálogo Cast del sistema desde un MediaRouteButton oculto si se desea. */
fun Context.triggerSystemCastDialog() {
    runCatching {
        val themed = ContextThemeWrapper(this, R.style.Theme_CastDeck)
        val button = MediaRouteButton(themed)
        CastButtonFactory.setUpMediaRouteButton(this, button)
        button.showDialog()
    }
}
