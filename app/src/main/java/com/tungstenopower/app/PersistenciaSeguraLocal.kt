package com.tungstenopower.app

import android.annotation.SuppressLint
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Mantiene el formato actual de SharedPreferences, pero agrega una copia anterior
 * recuperable y un respaldo integral, atómico y legible por la propia aplicación.
 */
@SuppressLint("ApplySharedPref", "UseKtx")
internal object PersistenciaSeguraLocal {
    private const val SUFIJO_RESPALDO = "_respaldo"
    private const val ARCHIVO_RESPALDO = "respaldo_automatico.json"
    private const val ARCHIVO_TEMPORAL = "respaldo_automatico.tmp"
    private val escritor = Executors.newSingleThreadExecutor()

    /**
     * Recupera un respaldo integral únicamente cuando las preferencias de
     * negocio están vacías. Nunca reemplaza información ya existente.
     */
    fun restaurarRespaldoSiEsNecesario(context: Context): Boolean = runCatching {
        val archivo = File(context.filesDir, ARCHIVO_RESPALDO)
        if (!archivo.isFile) return@runCatching false

        val raiz = JSONObject(archivo.readText(Charsets.UTF_8))
        var seRestauroAlgo = false
        val secciones = listOf(
            "agenda_local" to listOf("tareas"),
            "operaciones_locales" to listOf("clientes", "equipos", "facturas"),
            "configuracion_finanzas" to listOf(
                "nombres_modulos",
                "movimientos",
                "pagos_programados"
            ),
            "presupuestos_locales" to listOf("presupuestos")
        )

        secciones.forEach { (nombrePreferencias, claves) ->
            val seccion = raiz.optJSONObject(nombrePreferencias) ?: return@forEach
            val preferencias = context.getSharedPreferences(nombrePreferencias, Context.MODE_PRIVATE)
            val editor = preferencias.edit()
            var cambioSeccion = false
            claves.forEach { clave ->
                val valor = seccion.optString(clave, "")
                if (!preferencias.contains(clave) && valor.isNotBlank() && esJsonValido(valor)) {
                    editor.putString(clave, valor)
                    cambioSeccion = true
                }
            }
            if (cambioSeccion && editor.commit()) seRestauroAlgo = true
        }
        seRestauroAlgo
    }.getOrDefault(false)

    fun leerTexto(
        context: Context,
        preferencias: String,
        clave: String,
        esValido: (String) -> Boolean
    ): String? {
        val prefs = context.getSharedPreferences(preferencias, Context.MODE_PRIVATE)
        val principal = prefs.getString(clave, null)
        if (principal != null && esValido(principal)) return principal

        val respaldo = prefs.getString(clave + SUFIJO_RESPALDO, null)
        if (respaldo != null && esValido(respaldo)) {
            prefs.edit().putString(clave, respaldo).commit()
            DiagnosticoBeta.registrarEvento("datos_recuperados", mapOf("area" to preferencias, "clave" to clave))
            programarRespaldoAutomatico(context)
            return respaldo
        }
        return null
    }

    fun guardarTexto(
        context: Context,
        preferencias: String,
        clave: String,
        valor: String,
        esValido: (String) -> Boolean
    ): Boolean {
        if (!esValido(valor)) {
            DiagnosticoBeta.registrarError("datos_invalidos", datos = mapOf("area" to preferencias, "clave" to clave))
            return false
        }

        val prefs = context.getSharedPreferences(preferencias, Context.MODE_PRIVATE)
        val anterior = prefs.getString(clave, null)?.takeIf(esValido)
        val editor = prefs.edit().putString(clave, valor)
        if (anterior != null) editor.putString(clave + SUFIJO_RESPALDO, anterior)

        val guardado = editor.commit()
        if (guardado) programarRespaldoAutomatico(context)
        else DiagnosticoBeta.registrarError("fallo_guardado", datos = mapOf("area" to preferencias, "clave" to clave))
        return guardado
    }

    fun programarRespaldoAutomatico(context: Context) {
        val aplicacion = context.applicationContext
        escritor.execute { actualizarRespaldoAutomatico(aplicacion) }
    }

    private fun actualizarRespaldoAutomatico(context: Context): Boolean {
        val resultado = runCatching {
        val raiz = JSONObject().apply {
            put("version", 2)
            put(
                "creadoEn",
                SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).format(Date())
            )
            put("agenda_local", copiarPreferencias(context, "agenda_local", listOf("tareas")))
            put(
                "operaciones_locales",
                copiarPreferencias(context, "operaciones_locales", listOf("clientes", "equipos", "facturas"))
            )
            put(
                "configuracion_finanzas",
                copiarPreferencias(
                    context,
                    "configuracion_finanzas",
                    listOf("nombres_modulos", "movimientos", "pagos_programados")
                )
            )
            put(
                "presupuestos_locales",
                copiarPreferencias(context, "presupuestos_locales", listOf("presupuestos"))
            )
        }

        val temporal = File(context.filesDir, ARCHIVO_TEMPORAL)
        val definitivo = File(context.filesDir, ARCHIVO_RESPALDO)
        temporal.writeText(raiz.toString(2), Charsets.UTF_8)
        if (!temporal.renameTo(definitivo)) {
            temporal.copyTo(definitivo, overwrite = true)
            check(temporal.delete()) { "No se pudo retirar el archivo temporal" }
        }
            true
        }
        resultado.exceptionOrNull()?.let {
            DiagnosticoBeta.registrarError("fallo_respaldo_automatico", it)
        }
        return resultado.getOrDefault(false)
    }

    fun esArrayJson(valor: String): Boolean = runCatching {
        JSONArray(valor)
        true
    }.getOrDefault(false)

    fun esObjetoJson(valor: String): Boolean = runCatching {
        JSONObject(valor)
        true
    }.getOrDefault(false)

    private fun esJsonValido(valor: String): Boolean =
        esArrayJson(valor) || esObjetoJson(valor)

    private fun copiarPreferencias(
        context: Context,
        nombre: String,
        claves: List<String>
    ): JSONObject {
        val prefs = context.getSharedPreferences(nombre, Context.MODE_PRIVATE)
        return JSONObject().apply {
            claves.forEach { clave ->
                prefs.getString(clave, null)?.let { put(clave, it) }
            }
        }
    }
}
