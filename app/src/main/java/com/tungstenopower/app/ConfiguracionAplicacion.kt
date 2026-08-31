package com.tungstenopower.app

import android.content.Context
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

private const val DATASTORE_CONFIGURACION = "configuracion_tungsteno"
private const val PREFS_SESION_ANTERIOR = "sesion_tungsteno"
private const val PREFS_JARVIS_ANTERIOR = "jarvis_estado"

private val Context.configuracionDataStore by preferencesDataStore(
    name = DATASTORE_CONFIGURACION,
    produceMigrations = { context ->
        listOf(
            SharedPreferencesMigration(context, PREFS_SESION_ANTERIOR),
            SharedPreferencesMigration(context, PREFS_JARVIS_ANTERIOR)
        )
    }
)

/**
 * Fuente única para el estado pequeño de la aplicación. DataStore aplica las
 * escrituras de forma transaccional y migra las preferencias de versiones
 * anteriores la primera vez que se accede.
 */
internal object ConfiguracionAplicacion {
    private val autenticada = booleanPreferencesKey("autenticada")
    private val jarvisActivo = booleanPreferencesKey("activo")
    private val modoConduccion = booleanPreferencesKey("modo_conduccion")

    fun sesionAutenticada(context: Context): Boolean = leer(context, autenticada)

    fun guardarSesionAutenticada(context: Context, valor: Boolean) =
        guardar(context, autenticada, valor)

    fun jarvisActivo(context: Context): Boolean = leer(context, jarvisActivo)

    fun guardarJarvisActivo(context: Context, valor: Boolean) =
        guardar(context, jarvisActivo, valor)

    fun modoConduccionActivo(context: Context): Boolean = leer(context, modoConduccion)

    fun guardarModoConduccion(context: Context, valor: Boolean) =
        guardar(context, modoConduccion, valor)

    private fun leer(
        context: Context,
        clave: Preferences.Key<Boolean>
    ): Boolean = runBlocking(Dispatchers.IO) {
        context.applicationContext.configuracionDataStore.data.first()[clave] ?: false
    }

    private fun guardar(
        context: Context,
        clave: Preferences.Key<Boolean>,
        valor: Boolean
    ) = runBlocking(Dispatchers.IO) {
        context.applicationContext.configuracionDataStore.edit { preferencias ->
            preferencias[clave] = valor
        }
    }
}
