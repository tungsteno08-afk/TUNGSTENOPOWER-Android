package com.tungstenopower.app

internal data class EstadoDiagnosticoJarvis(
    val velocidadKmH: Float? = null,
    val proveedorUbicacion: String = "Sin datos",
    val ultimaFrase: String = "Todavía no escuchó una orden",
    val ultimaAccion: String = "Sin acciones recientes",
    val estadoServicio: String = JarvisVoiceService.STATE_WAITING,
    val actualizadoEn: Long = 0L
)

internal object DiagnosticoJarvis {
    @Volatile private var estado = EstadoDiagnosticoJarvis()

    fun actualizarUbicacion(velocidadKmH: Float, proveedor: String?) {
        estado = estado.copy(
            velocidadKmH = velocidadKmH,
            proveedorUbicacion = proveedor ?: "Desconocido",
            actualizadoEn = System.currentTimeMillis()
        )
    }

    fun registrarFrase(frase: String) {
        estado = estado.copy(
            ultimaFrase = frase.trim().take(100).ifBlank { "No se entendió la frase" },
            actualizadoEn = System.currentTimeMillis()
        )
        DiagnosticoBeta.registrarEvento(
            "voz_resultado",
            mapOf("vacio" to frase.isBlank(), "longitud" to frase.length.coerceAtMost(500))
        )
    }

    fun registrarAccion(accion: String) {
        estado = estado.copy(ultimaAccion = accion, actualizadoEn = System.currentTimeMillis())
        DiagnosticoBeta.registrarEvento("voz_accion", mapOf("tipo" to clasificarAccion(accion)))
    }

    fun actualizarServicio(nuevoEstado: String) {
        val anterior = estado.estadoServicio
        estado = estado.copy(estadoServicio = nuevoEstado, actualizadoEn = System.currentTimeMillis())
        if (anterior != nuevoEstado) {
            DiagnosticoBeta.registrarEvento("voz_estado", mapOf("estado" to nuevoEstado.take(40)))
        }
    }

    fun leer(): EstadoDiagnosticoJarvis = estado

    private fun clasificarAccion(accion: String): String = when {
        accion.startsWith("Agendó", true) -> "tarea_agendada"
        accion.startsWith("Completó", true) -> "tarea_completada"
        accion.contains("informe técnico", true) -> "informe_tecnico_guardado"
        accion.contains("movimiento financiero", true) -> "movimiento_guardado"
        accion.contains("presupuesto", true) -> "presupuesto_creado"
        accion.contains("cliente", true) -> "cliente_abierto"
        accion.contains("equipos", true) -> "equipos_abiertos"
        accion.contains("pendientes", true) -> "pendientes_consultados"
        accion.contains("cerró", true) -> "aplicacion_cerrada"
        accion.contains("detuvo", true) -> "voz_detenida"
        accion.contains("no encontró", true) -> "orden_sin_resultado"
        else -> "otra_accion"
    }
}
