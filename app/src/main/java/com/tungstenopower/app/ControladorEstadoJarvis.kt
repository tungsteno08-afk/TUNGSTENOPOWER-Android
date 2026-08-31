package com.tungstenopower.app

import android.util.Log

internal enum class EstadoMic {
    APAGADO,
    PREPARANDO,
    ESCUCHANDO,
    PROCESANDO,
    RESPONDIENDO,
    ERROR
}

/**
 * Gestiona el ciclo de vida del micrófono y el asistente mediante una máquina de estados.
 * Asegura que las transiciones sean válidas y maneja identificadores de sesión
 * para ignorar callbacks obsoletos.
 */
internal class ControladorEstadoJarvis(
    private val onCambioEstado: (EstadoMic, String) -> Unit,
    private val onDetenerReconocedor: () -> Unit
) {
    private var estadoActual = EstadoMic.APAGADO
    private var sessionId = 0L

    fun obtenerEstado() = estadoActual
    fun obtenerSessionId() = sessionId

    @Synchronized
    fun iniciarNuevaSesion(): Long {
        sessionId++
        transicionarA(EstadoMic.PREPARANDO, "Inicio de nueva sesión")
        return sessionId
    }

    @Synchronized
    fun transicionarA(nuevoEstado: EstadoMic, motivo: String, idRecibido: Long = sessionId) {
        if (idRecibido != sessionId) {
            // Ignorar callbacks de sesiones viejas sin excepciones
            return
        }

        if (esTransicionValida(estadoActual, nuevoEstado)) {
            estadoActual = nuevoEstado
            
            // Acciones automáticas al entrar en ciertos estados
            when (nuevoEstado) {
                EstadoMic.APAGADO, EstadoMic.RESPONDIENDO, EstadoMic.PROCESANDO, EstadoMic.ERROR -> {
                    onDetenerReconocedor()
                }
                else -> Unit
            }

            onCambioEstado(nuevoEstado, motivo)
        } else {
            // Log de transición inválida (opcional, para depuración)
        }
    }

    @Synchronized
    fun forzarApagado(motivo: String) {
        sessionId++ // Invalidar cualquier callback pendiente
        transicionarA(EstadoMic.APAGADO, motivo)
    }

    private fun esTransicionValida(actual: EstadoMic, nuevo: EstadoMic): Boolean {
        if (nuevo == EstadoMic.APAGADO) return true // Siempre se puede apagar
        if (nuevo == EstadoMic.ERROR) return true   // Siempre puede haber un error

        return when (actual) {
            EstadoMic.APAGADO -> nuevo == EstadoMic.PREPARANDO
            EstadoMic.PREPARANDO -> nuevo == EstadoMic.ESCUCHANDO
            EstadoMic.ESCUCHANDO -> nuevo == EstadoMic.PROCESANDO || nuevo == EstadoMic.PREPARANDO
            EstadoMic.PROCESANDO -> nuevo == EstadoMic.RESPONDIENDO || nuevo == EstadoMic.PREPARANDO || nuevo == EstadoMic.APAGADO
            EstadoMic.RESPONDIENDO -> nuevo == EstadoMic.PREPARANDO || nuevo == EstadoMic.APAGADO
            EstadoMic.ERROR -> nuevo == EstadoMic.PREPARANDO || nuevo == EstadoMic.APAGADO
        }
    }
}
