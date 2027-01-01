package com.example.core

/**
 * Registro central de módulos enchufables.
 * La UI y el controlador consultan este registro para:
 * - Listar botones por tipo de contenido.
 * - Detectar automáticamente el tipo de un enlace pegado o compartido.
 * - Despachar la petición al módulo adecuado sin condicionales rígidos en la UI.
 */
class ModuleRegistry(
    modules: List<CastContentModule>
) {
    private val orderedModules: List<CastContentModule> = modules.toList()
    private val detectionOrder: List<CastContentModule> =
        modules.sortedByDescending { it.detectionPriority }

    /** Lista de módulos en orden de presentación para la interfaz. */
    fun allModules(): List<CastContentModule> = orderedModules

    /** Descriptores de todos los módulos registrados. */
    fun descriptors(): List<ModuleDescriptor> = orderedModules.map { it.descriptor }

    /** Busca el módulo por tipo de contenido. */
    fun moduleForType(type: CastContentType): CastContentModule? =
        orderedModules.firstOrNull { it.descriptor.contentType == type }

    /** Busca el módulo por su identificador único. */
    fun moduleById(id: String): CastContentModule? =
        orderedModules.firstOrNull { it.descriptor.id == id }

    /**
     * Detecta automáticamente el módulo más apropiado para una URL o tipo MIME.
     */
    fun detectModule(rawInput: String, mimeType: String? = null): CastContentModule {
        val normalized = UrlTypeDetector.normalizeUrl(rawInput) ?: rawInput.trim()
        return detectionOrder.firstOrNull { it.canHandleUrl(normalized, mimeType) }
            ?: moduleForType(CastContentType.WEB)
            ?: orderedModules.last()
    }

    /** Despacha una petición al módulo correspondiente. */
    suspend fun dispatch(request: CastRequest, addToQueue: Boolean = false): CastDispatchResult {
        val module = orderedModules.firstOrNull { it.canExecute(request) }
            ?: moduleForType(request.contentType)
            ?: return CastDispatchResult.Error(
                "No hay ningún módulo registrado para el tipo ${request.contentType.displayLabel}."
            )
        return module.execute(request, addToQueue)
    }
}
