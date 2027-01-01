package com.example.di

import android.content.Context
import com.example.cast.CastPlaybackController
import com.example.cast.CastSessionModule
import com.example.core.ModuleRegistry
import com.example.dashcast.DashCastWebModule
import com.example.data.CastDeckDatabase
import com.example.data.CastLibraryRepository
import com.example.data.SettingsRepository
import com.example.localserver.LocalFilesModule
import com.example.localserver.LocalMediaHttpServer
import com.example.localserver.LocalMediaRegistry
import com.example.media.AudioModule
import com.example.media.HlsModule
import com.example.media.PhotoModule
import com.example.media.VideoModule

/**
 * Contenedor manual de dependencias.
 *
 * Para enchufar un nuevo módulo de tipo de contenido en la app,
 * basta con añadirlo a la lista de [moduleRegistry] aquí abajo.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    // Persistencia estrictamente local (sin login ni backend)
    private val database = CastDeckDatabase.getInstance(appContext)
    val libraryRepository = CastLibraryRepository(database.castItemDao())
    val settingsRepository = SettingsRepository(appContext)

    // Servidor HTTP local para archivos del teléfono
    val localMediaRegistry = LocalMediaRegistry(appContext)
    val localHttpServer = LocalMediaHttpServer(appContext, localMediaRegistry)

    // Sesión Google Cast SDK y controlador de reproducción/pase de fotos
    val castSessionModule = CastSessionModule(appContext)
    val playbackController = CastPlaybackController(
        castSession = castSessionModule,
        localServer = localHttpServer,
        localRegistry = localMediaRegistry
    )

    // Módulo de archivos locales (también expuesto directamente para pase de fotos múltiple)
    val localFilesModule = LocalFilesModule(
        httpServer = localHttpServer,
        registry = localMediaRegistry,
        controller = playbackController
    )

    // ⭐ Registro enchufable de módulos por tipo de contenido
    val moduleRegistry = ModuleRegistry(
        modules = listOf(
            VideoModule(playbackController),
            HlsModule(playbackController),
            AudioModule(playbackController),
            PhotoModule(playbackController),
            DashCastWebModule(playbackController),
            localFilesModule
        )
    )
}
