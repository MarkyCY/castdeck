package com.example.dashcast

import org.json.JSONObject

/**
 * Protocolo del receptor DashCast en Chromecast.
 * App ID: 84912283
 * Namespace: urn:x-cast:com.madmod.dashcast
 */
object DashCastProtocol {
    const val APP_ID = "84912283"
    const val NAMESPACE = "urn:x-cast:com.madmod.dashcast"

    fun buildLoadUrlPayload(
        url: String,
        force: Boolean = true,
        reload: Boolean = false,
        reloadTimeSeconds: Int = 0
    ): String {
        return JSONObject()
            .put("url", url)
            .put("force", force)
            .put("reload", reload)
            .put("reload_time", reloadTimeSeconds)
            .toString()
    }
}
