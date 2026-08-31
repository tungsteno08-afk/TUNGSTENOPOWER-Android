package com.tungstenopower.app

import android.content.Context
import java.util.UUID

/**
 * Gestiona el estado de privacidad de la etapa Beta, el consentimiento del usuario
 * y la identificación anónima de la instalación.
 */
internal object GestorConsentimientoBeta {
    private const val PREFS = "consentimiento_beta"
    private const val KEY_ESTADO = "consentimiento_aceptado"
    private const val KEY_VERSION = "consentimiento_version"
    private const val KEY_UUID = "uuid_instalacion"
    private const val KEY_MODO_PRUEBA = "modo_prueba"
    
    private const val VERSION_ACTUAL = 1

    fun obtenerUuidInstalacion(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        var uuid = prefs.getString(KEY_UUID, null)
        if (uuid == null) {
            uuid = UUID.randomUUID().toString()
            prefs.edit().putString(KEY_UUID, uuid).apply()
        }
        return uuid
    }

    /**
     * Política pura de decisión: solo autoriza si el flag es true y la versión es válida.
     */
    fun evaluarAutorizacion(aceptado: Boolean, version: Int): Boolean {
        return aceptado && version >= VERSION_ACTUAL
    }

    fun estaAceptado(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return evaluarAutorizacion(
            prefs.getBoolean(KEY_ESTADO, false),
            prefs.getInt(KEY_VERSION, 0)
        )
    }

    fun guardarConsentimiento(context: Context, aceptado: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_ESTADO, aceptado)
            .putInt(KEY_VERSION, VERSION_ACTUAL)
            .apply()
    }

    fun esModoPrueba(context: Context): Boolean {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_MODO_PRUEBA, false)
    }

    fun establecerModoPrueba(context: Context, activo: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_MODO_PRUEBA, activo)
            .apply()
    }

    fun obtenerVersionConsentimiento(): Int = VERSION_ACTUAL
}
