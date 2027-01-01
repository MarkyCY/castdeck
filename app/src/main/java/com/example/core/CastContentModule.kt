package com.example.core

/**
 * Contrato base para cualquier módulo de tipo de contenido.
 *
 * Para añadir un tipo de contenido nuevo (p. ej. subtítulos, IPTV, presentaciones PDF, etc.),
 * basta con implementar [CastContentModule] y registrarlo en [ModuleRegistry] dentro de
 * AppContainer, sin modificar la interfaz principal ni el ViewModel.
 */
interface CastContentModule {
    /** Metadatos visibles para generar botones, chips y etiquetas dinámicamente. */
    val descriptor: ModuleDescriptor

    /** Prioridad de detección automática (mayor valor = se evalúa antes). */
    val detectionPriority: Int get() = 0

    /** Indica si este módulo reconoce la URL o MIME como suya. */
    fun canHandleUrl(url: String, mimeType: String? = null): Boolean

    /** Indica si el módulo puede despachar esta petición concreta. */
    fun canExecute(request: CastRequest): Boolean =
        request.contentType == descriptor.contentType

    /** Ejecuta el envío al Chromecast (directo o añadiendo a la cola). */
    suspend fun execute(request: CastRequest, addToQueue: Boolean = false): CastDispatchResult
}
