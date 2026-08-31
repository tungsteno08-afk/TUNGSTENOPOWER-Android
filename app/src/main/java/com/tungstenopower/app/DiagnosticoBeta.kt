package com.tungstenopower.app

import android.content.Context
import android.os.Build
import android.util.Log
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

internal data class ResumenDiagnosticoBeta(
    val sesiones: Int,
    val eventos: Int,
    val errores: Int,
    val ultimoEvento: String,
    val ultimaActualizacion: Long
)

/**
 * Telemetría local para la etapa BETA. No usa red ni almacena nombres,
 * teléfonos, importes, notas o el contenido de los dictados.
 */
internal object DiagnosticoBeta {
    private const val PREFS = "diagnostico_beta"
    private const val ARCHIVO = "diagnostico_beta.jsonl"
    private const val ARCHIVO_SENSIBLE = "diagnostico_sensible.bin"
    
    // Exponer para auditoría y aislamiento en pruebas
    internal fun obtenerArchivosGestionados() = setOf(ARCHIVO, ARCHIVO_SENSIBLE, "$ARCHIVO_SENSIBLE.tmp")

    private const val MAX_BYTES = 512L * 1024L
    private const val MAX_BYTES_SENSIBLE = 2 * 1024L * 1024L
    private const val MAX_REGISTROS_SENSIBLE = 500
    private const val LINEAS_CONSERVADAS = 300
    private const val MAX_DIAS_SENSIBLE = 30
    private val iniciado = AtomicBoolean(false)
    private val escritor = Executors.newSingleThreadExecutor()
    private val bloqueoArchivo = Any()
    private val bloqueoSensible = Any()
    @Volatile private var contexto: Context? = null

    /**
     * Lógica pura de clasificación para pruebas y producción.
     */
    internal object Clasificador {
        private val ESQUEMAS_TECNICOS = mapOf(
            "sesion_iniciada" to setOf("version", "android", "fabricante", "modelo", "hardware_cripto"),
            "actividad_creada" to setOf("restaurada"),
            "app_primer_plano" to emptySet(),
            "app_segundo_plano" to setOf("duracion_ms"),
            "autenticacion_correcta" to emptySet(),
            "autenticacion_cancelada" to setOf("codigo"),
            "autenticacion_no_reconocida" to emptySet(),
            "configuracion_modulos_guardada" to emptySet(),
            "herramienta_marcada" to emptySet(),
            "tarea_completada" to emptySet(),
            "tarea_editada" to emptySet(),
            "tarea_reabierta" to emptySet(),
            "cliente_eliminado" to emptySet(),
            "equipo_eliminado" to emptySet(),
            "factura_eliminada" to emptySet(),
            "servicio_voz_creado" to emptySet(),
            "servicio_voz_destruido" to emptySet(),
            "voz_estado" to setOf("estado"),
            "voz_error_ignorado" to setOf("codigo", "fase"),
            "voz_error_reconocimiento" to setOf("codigo", "fase"),
            "datos_recuperados" to setOf("area", "clave"),
            "datos_invalidos" to setOf("area", "clave"),
            "fallo_guardado" to setOf("area", "clave"),
            "fallo_respaldo_automatico" to emptySet(),
            "cierre_inesperado" to setOf("hilo", "excepcion", "origen")
        )

        private val PALABRAS_PROHIBIDAS_TECNICO = setOf(
            "nombre", "cliente", "telefono", "tel", "contacto", "nota", "desc", "dictado",
            "transc", "monto", "ingreso", "egreso", "saldo", "direccion", "equipo",
            "trabajo", "mensaje", "importe", "total", "repuesto", "mano", "precio", "pago"
        )

        fun esValorTecnicoValido(valor: Any?): Boolean {
            return when (valor) {
                is Boolean -> true
                is Number -> true
                is String -> {
                    valor.length <= 64 && !valor.contains(" ") && 
                        PALABRAS_PROHIBIDAS_TECNICO.none { valor.lowercase(Locale.ROOT).contains(it) }
                }
                else -> false
            }
        }

        fun esRealmenteSensible(tipo: String, datos: Map<String, Any?>, forzarSensible: Boolean): Boolean {
            if (forzarSensible) return true
            val esquema = ESQUEMAS_TECNICOS[tipo] ?: return true
            
            for ((clave, valor) in datos) {
                val cl = clave.lowercase(Locale.ROOT)
                if (cl !in esquema) return true
                if (!esValorTecnicoValido(valor)) return true
            }
            return false
        }
        
        fun esTipoTecnico(tipo: String) = tipo in ESQUEMAS_TECNICOS
        fun obtenerEsquema(tipo: String) = ESQUEMAS_TECNICOS[tipo] ?: emptySet()
    }

    fun inicializar(context: Context) {
        contexto = context.applicationContext
        if (!iniciado.compareAndSet(false, true)) return
        val app = contexto ?: return
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit().putInt("sesiones", prefs.getInt("sesiones", 0) + 1).apply()
        registrarEvento(
            "sesion_iniciada",
            mapOf(
                "version" to versionAplicacion(app),
                "android" to Build.VERSION.SDK_INT,
                "fabricante" to Build.MANUFACTURER.take(32),
                "modelo" to Build.MODEL.take(48),
                "hardware_cripto" to CriptografiaBeta.obtenerInformacionHardware()
            )
        )
        instalarCapturaDeCierresInesperados()
        escritor.execute { 
            purgarRegistrosViejos(app) 
            limpiarTemporalesVencidos(app)
        }
    }

    fun leerRegistrosTecnicos(context: Context): List<String> = synchronized(bloqueoArchivo) {
        val archivo = File(context.filesDir, ARCHIVO)
        if (!archivo.exists()) return emptyList()
        return archivo.readLines(Charsets.UTF_8)
    }

    fun leerRegistrosSensibles(context: Context): List<String> = synchronized(bloqueoSensible) {
        val archivo = File(context.filesDir, ARCHIVO_SENSIBLE)
        if (!archivo.exists()) return emptyList()
        val bytes = archivo.readBytes()
        val uuid = GestorConsentimientoBeta.obtenerUuidInstalacion(context)
        val aad = (uuid + "v" + GestorConsentimientoBeta.obtenerVersionConsentimiento()).toByteArray(Charsets.UTF_8)
        
        val resultados = mutableListOf<String>()
        var offset = 0
        while (offset + 9 <= bytes.size) {
            val len = (bytes[offset+5].toInt() and 0xFF shl 24) or 
                      (bytes[offset+6].toInt() and 0xFF shl 16) or 
                      (bytes[offset+7].toInt() and 0xFF shl 8) or 
                      (bytes[offset+8].toInt() and 0xFF)
            
            if (offset + len > bytes.size || len <= 0) break
            val registro = bytes.copyOfRange(offset, offset + len)
            runCatching {
                val json = CriptografiaBeta.descifrar(registro, aad).toString(Charsets.UTF_8)
                resultados.add(json)
            }.onFailure {
                Log.w("TungstenoBeta", "No se pudo descifrar un registro sensible")
            }
            offset += len
        }
        return resultados
    }

    fun borrarTodo(context: Context) {
        synchronized(bloqueoArchivo) { File(context.filesDir, ARCHIVO).delete() }
        synchronized(bloqueoSensible) { File(context.filesDir, ARCHIVO_SENSIBLE).delete() }
        actualizarResumen(context, "borrado_total", false)
    }

    fun borrarSensible(context: Context) {
        synchronized(bloqueoSensible) { File(context.filesDir, ARCHIVO_SENSIBLE).delete() }
        actualizarResumen(context, "borrado_sensible", false)
    }

    fun prepararArchivoExportacion(context: Context, incluirSensible: Boolean): File? = runCatching {
        val dir = File(context.cacheDir, "beta_export").apply { mkdirs() }
        val tempFile = File(dir, "diagnostico_tungsteno_${System.currentTimeMillis()}.txt")
        
        tempFile.bufferedWriter().use { writer ->
            writer.write("DIAGNÓSTICO TUNGSTENO POWER - BETA\n")
            writer.write("ID Instalación: ${GestorConsentimientoBeta.obtenerUuidInstalacion(context)}\n")
            writer.write("Fecha: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())}\n")
            writer.write("--------------------------------------------------\n\n")
            
            writer.write("=== REGISTROS TÉCNICOS ===\n")
            leerRegistrosTecnicos(context).forEach { writer.write("$it\n") }
            
            if (incluirSensible && GestorConsentimientoBeta.estaAceptado(context)) {
                writer.write("\n=== REGISTROS SENSIBLES (DESCIFRADOS) ===\n")
                leerRegistrosSensibles(context).forEach { writer.write("$it\n") }
            }
        }
        tempFile
    }.getOrNull()

    fun limpiarTemporalesVencidos(context: Context) {
        val dir = File(context.cacheDir, "beta_export")
        if (!dir.exists()) return
        val limite = System.currentTimeMillis() - (60 * 60 * 1000) // 1 hora
        dir.listFiles()?.forEach { file ->
            if (file.lastModified() < limite) file.delete()
        }
    }

    fun registrarEvento(tipo: String, datos: Map<String, Any?> = emptyMap(), esSensible: Boolean = false) {
        val app = contexto ?: return
        val sensible = Clasificador.esRealmenteSensible(tipo, datos, esSensible)
        
        if (sensible && !GestorConsentimientoBeta.estaAceptado(app)) {
            // Descartar datos sensibles si no hay consentimiento.
            // Registramos el evento anonimizado solo si el tipo es técnico conocido.
            if (Clasificador.esTipoTecnico(tipo)) {
                registrarEventoTecnicoAnonimizado(app, tipo)
            }
            return
        }

        val tipoSeguro = tipo.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9_]+"), "_").take(48)
        if (tipoSeguro.isBlank()) return
        
        actualizarResumen(app, tipoSeguro, esError = false)
        val evento = crearEvento(app, tipoSeguro, datos)
        
        if (sensible) {
            escritor.execute { escribirEventoSensible(app, evento) }
        } else {
            escritor.execute { escribirEvento(app, evento) }
        }
    }

    private fun registrarEventoTecnicoAnonimizado(context: Context, tipo: String) {
        val tipoSeguro = tipo.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9_]+"), "_").take(48)
        val evento = crearEvento(context, tipoSeguro, mapOf("aviso" to "datos_sensibles_omitidos_por_privacidad"))
        escritor.execute { escribirEvento(context, evento) }
    }

    fun registrarError(tipo: String, error: Throwable? = null, datos: Map<String, Any?> = emptyMap(), esSensible: Boolean = false) {
        val app = contexto ?: return
        val sensiblePorEstructura = Clasificador.esRealmenteSensible(tipo, datos, esSensible)
        val sensibleFinal = sensiblePorEstructura || error?.message != null

        if (sensibleFinal && !GestorConsentimientoBeta.estaAceptado(app)) {
            val esquema = Clasificador.obtenerEsquema(tipo)
            val datosTecnicos = mutableMapOf<String, Any?>()
            error?.let {
                datosTecnicos["excepcion"] = it.javaClass.simpleName.take(60)
                it.stackTrace.firstOrNull { frame -> frame.className.startsWith("com.tungstenopower") }?.let { frame ->
                    datosTecnicos["origen"] = "${frame.className.substringAfterLast('.')}.${frame.methodName}:${frame.lineNumber}".take(120)
                }
            }
            datos.forEach { (k, v) -> 
                val kl = k.lowercase(Locale.ROOT)
                if (kl in esquema && Clasificador.esValorTecnicoValido(v)) datosTecnicos[k] = v 
            }
            
            val tipoSeguro = tipo.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9_]+"), "_").take(48)
            actualizarResumen(app, tipoSeguro, esError = true)
            val eventoTecnico = crearEvento(app, tipoSeguro, datosTecnicos, nivel = "error")
            escritor.execute { escribirEvento(app, eventoTecnico) }
            return
        }

        val detalleCompleto = datos.toMutableMap().apply {
            error?.let {
                put("excepcion", it.javaClass.simpleName.take(60))
                put("mensaje", it.message?.take(200) ?: "")
                it.stackTrace.firstOrNull { frame -> frame.className.startsWith("com.tungstenopower") }?.let { frame ->
                    put("origen", "${frame.className.substringAfterLast('.')}.${frame.methodName}:${frame.lineNumber}".take(120))
                }



            }
        }
        
        val tipoSeguro = tipo.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9_]+"), "_").take(48)
        actualizarResumen(app, tipoSeguro, esError = true)
        val evento = crearEvento(app, tipoSeguro, detalleCompleto, nivel = "error")
        
        if (sensibleFinal) {
            escritor.execute { escribirEventoSensible(app, evento) }
        } else {
            escritor.execute { escribirEvento(app, evento) }
        }
    }

    fun resumen(context: Context): ResumenDiagnosticoBeta {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return ResumenDiagnosticoBeta(
            sesiones = prefs.getInt("sesiones", 0),
            eventos = prefs.getInt("eventos", 0),
            errores = prefs.getInt("errores", 0),
            ultimoEvento = prefs.getString("ultimo_evento", "Sin datos").orEmpty(),
            ultimaActualizacion = prefs.getLong("ultima_actualizacion", 0L)
        )
    }

    private fun instalarCapturaDeCierresInesperados() {
        val anterior = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { hilo, error ->
            contexto?.let { app ->
                val evento = crearEvento(
                    app,
                    "cierre_inesperado",
                    mapOf(
                        "hilo" to hilo.name.take(40),
                        "excepcion" to error.javaClass.simpleName.take(60),
                        "origen" to error.stackTrace
                            .firstOrNull { it.className.startsWith("com.tungstenopower") }
                            ?.let { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }
                            .orEmpty()
                            .take(120)
                    ),
                    nivel = "fatal"
                )
                actualizarResumen(app, "cierre_inesperado", esError = true)
                escribirEvento(app, evento)
            }
            anterior?.uncaughtException(hilo, error)
        }
    }

    private fun crearEvento(
        context: Context,
        tipo: String,
        datos: Map<String, Any?>,
        nivel: String = "info"
    ): JSONObject = JSONObject().apply {
        put("fecha", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.US).format(Date()))
        put("tipo", tipo)
        put("nivel", nivel)
        put("version", versionAplicacion(context))
        put("id_instalacion", GestorConsentimientoBeta.obtenerUuidInstalacion(context))
        put("ambiente", if (GestorConsentimientoBeta.esModoPrueba(context)) "prueba" else "real")
        put("datos", JSONObject().apply {
            datos.entries.take(12).forEach { (clave, valor) ->
                val claveSegura = clave.replace(Regex("[^A-Za-z0-9_]+"), "_").take(40)
                when (valor) {
                    null -> put(claveSegura, JSONObject.NULL)
                    is Number, is Boolean -> put(claveSegura, valor)
                    else -> put(claveSegura, valor.toString().take(160))
                }
            }
        })
    }

    private fun actualizarResumen(context: Context, tipo: String, esError: Boolean) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val editor = prefs.edit()
            .putInt("eventos", prefs.getInt("eventos", 0) + 1)
            .putInt("contador_$tipo", prefs.getInt("contador_$tipo", 0) + 1)
            .putString("ultimo_evento", tipo)
            .putLong("ultima_actualizacion", System.currentTimeMillis())
        if (esError) editor.putInt("errores", prefs.getInt("errores", 0) + 1)
        editor.apply()
    }

    private fun escribirEvento(context: Context, evento: JSONObject) = runCatching {
        synchronized(bloqueoArchivo) {
            val archivo = File(context.filesDir, ARCHIVO)
            if (archivo.length() > MAX_BYTES) {
                val ultimas = archivo.readLines(Charsets.UTF_8).takeLast(LINEAS_CONSERVADAS)
                archivo.writeText(ultimas.joinToString(separator = "\n", postfix = "\n"), Charsets.UTF_8)
            }
            archivo.appendText(evento.toString() + "\n", Charsets.UTF_8)
        }
    }

    private fun escribirEventoSensible(context: Context, evento: JSONObject) = runCatching {
        synchronized(bloqueoSensible) {
            val uuid = GestorConsentimientoBeta.obtenerUuidInstalacion(context)
            val aad = (uuid + "v" + GestorConsentimientoBeta.obtenerVersionConsentimiento()).toByteArray(Charsets.UTF_8)
            val cifrado = CriptografiaBeta.cifrar(evento.toString().toByteArray(Charsets.UTF_8), aad)
            
            val archivo = File(context.filesDir, ARCHIVO_SENSIBLE)
            if (archivo.length() > MAX_BYTES_SENSIBLE) {
                rotarArchivoSensible(context)
            }
            
            archivo.appendBytes(cifrado)
        }
    }.onFailure {
        Log.e("TungstenoBeta", "Error al escribir evento sensible", it)
        registrarError("fallo_escritura_sensible", it)
    }

    private fun rotarArchivoSensible(context: Context) {
        val archivo = File(context.filesDir, ARCHIVO_SENSIBLE)
        if (!archivo.exists()) return
        
        runCatching {
            val bytes = archivo.readBytes()
            val registros = mutableListOf<ByteArray>()
            var offset = 0
            while (offset + 9 <= bytes.size) {
                val magic = (bytes[offset].toInt() and 0xFF shl 24) or 
                            (bytes[offset+1].toInt() and 0xFF shl 16) or 
                            (bytes[offset+2].toInt() and 0xFF shl 8) or 
                            (bytes[offset+3].toInt() and 0xFF)
                if (magic != 0x544E4750) break
                
                val len = (bytes[offset+5].toInt() and 0xFF shl 24) or 
                          (bytes[offset+6].toInt() and 0xFF shl 16) or 
                          (bytes[offset+7].toInt() and 0xFF shl 8) or 
                          (bytes[offset+8].toInt() and 0xFF)
                
                if (offset + len > bytes.size || len <= 0) break
                registros.add(bytes.copyOfRange(offset, offset + len))
                offset += len
            }
            
            if (registros.size > MAX_REGISTROS_SENSIBLE / 2) {
                val nuevos = registros.takeLast(MAX_REGISTROS_SENSIBLE / 2)
                val tempFile = File(context.filesDir, ARCHIVO_SENSIBLE + ".tmp")
                tempFile.outputStream().use { out ->
                    nuevos.forEach { out.write(it) }
                }
                if (!tempFile.renameTo(archivo)) {
                    tempFile.copyTo(archivo, overwrite = true)
                    tempFile.delete()
                }
            }
        }
    }

    private fun purgarRegistrosViejos(context: Context) {
        val archivo = File(context.filesDir, ARCHIVO_SENSIBLE)
        if (archivo.exists() && System.currentTimeMillis() - archivo.lastModified() > MAX_DIAS_SENSIBLE * 24L * 3600 * 1000) {
            val alias = "inactivo_" + System.currentTimeMillis()
            archivo.renameTo(File(context.filesDir, "$ARCHIVO_SENSIBLE.$alias"))
        }
    }

    @Suppress("DEPRECATION")
    private fun versionAplicacion(context: Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }.getOrDefault("desconocida")
}
