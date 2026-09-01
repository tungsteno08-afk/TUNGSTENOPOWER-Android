package com.tungstenopower.app

import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

internal sealed interface JarvisCommand {
    data class AgregarTarea(val descripcion: String, val hora: String, val fecha: String = "", val cliente: String = "") : JarvisCommand
    data object ListarPendientes : JarvisCommand
    data object MostrarPendientes : JarvisCommand
    data class CompletarTarea(val referencia: String) : JarvisCommand
    data object Desactivar : JarvisCommand
    data object CerrarAplicacion : JarvisCommand
    data class Desconocido(val textoOriginal: String) : JarvisCommand
}

internal enum class DestinoVoz {
    CLIENTES, EQUIPOS, PROXIMA_TAREA, PRESUPUESTOS, HISTORIAL, LISTA_COMPRAS
}
internal data class MovimientoVoz(val tipo: TipoMovimientoFinanciero, val importe: Double, val concepto: String)
internal data class PresupuestoVoz(val cliente: String, val concepto: String)
internal data class InformeTecnicoVoz(
    val cliente: String,
    val equipo: String,
    val descripcion: String,
    val fecha: String,
    val importeCobrado: Double,
    val cobradoConfirmado: Boolean,
    val datosTecnicos: DatosTecnicosTrabajo
)

internal object JarvisCommandParser {
    private val expresionHora = Regex(
        """\b(?:a\s+las?\s+)([01]?\d|2[0-3])(?:[:.]([0-5]\d))?\s*(?:horas?)?\b|\b([01]?\d|2[0-3])[:.]([0-5]\d)\b"""
    )
    private val expresionHoraOriginal = Regex(
        """(?i)\b(?:a\s+las?\s+)([01]?\d|2[0-3])(?:[:.]([0-5]\d))?\s*(?:horas?)?\b|\b([01]?\d|2[0-3])[:.]([0-5]\d)\b"""
    )
    private val expresionFechaOriginal = Regex("""(?i)\b(?:el\s+)?([0-3]?\d)[/-]([01]?\d)(?:[/-](\d{2}|\d{4}))?\b""")
    private val expresionFechaRelativa = Regex("""(?i)\b(?:para\s+)?(hoy|mañana|manana)\b""")

    fun contieneActivacion(texto: String): Boolean {
        val limpio = normalizar(texto)
        if (Regex("""\batento\s+(?:jarvis|yarvis|yarbis|llarvis)\b""").containsMatchIn(limpio)) {
            return true
        }
        // En algunos motores de Google, "Atento, Jarvis" se transcribe como
        // "atentos", "atento" o "atentos a Luis". La longitud corta evita
        // activar Jarvis por una conversación normal que solo contenga la palabra.
        val palabras = limpio.split(' ').filter { it.isNotBlank() }
        return palabras.size <= 4 && palabras.firstOrNull() in setOf("atento", "atentos", "atenta", "atentas")
    }

    fun interpretar(texto: String): JarvisCommand {
        val original = texto.trim()
        val limpio = normalizar(original)

        if (Regex("""\b(?:hasta\s+el\s+lunes)\b(?:\s+(?:jarvis|yarvis|yarbis))?\b""").containsMatchIn(limpio) ||
            Regex("""\b(?:jarvis|yarvis|yarbis)\s+hasta\s+el\s+lunes\b""").containsMatchIn(limpio)
        ) {
            return JarvisCommand.CerrarAplicacion
        }

        if (Regex("""\b(?:apagate|apaga|desactivate|desactiva|detente|dormite)(?:\s+(?:jarvis|yarvis|yarbis))?\b""").containsMatchIn(limpio) ||
            Regex("""\bpara\s+(?:jarvis|yarvis|yarbis)\b""").containsMatchIn(limpio) ||
            limpio in setOf("desactivar jarvis", "apagar jarvis", "jarvis descansa")
        ) {
            return JarvisCommand.Desactivar
        }

        if (Regex("""\b(?:mostra|mostrar|abri|abrir|desplega|desplegar)\b.*\b(?:tareas?|pendientes?)\b""").containsMatchIn(limpio)) {
            return JarvisCommand.MostrarPendientes
        }

        if (Regex("""\b(?:que|cuales|cuantas|decime|lee|leer)\b.*\b(?:tareas?|pendientes?)\b""").containsMatchIn(limpio) ||
            limpio in setOf("tareas pendientes", "mis pendientes")
        ) {
            return JarvisCommand.ListarPendientes
        }

        val completar = Regex("""\b(?:completa|completar|termina|terminar|marca|marcar)\b(?:\s+como)?(?:\s+realizada)?(?:\s+la)?(?:\s+tarea)?\s+(.+)""")
            .find(limpio)
        if (completar != null) {
            return JarvisCommand.CompletarTarea(completar.groupValues[1].trim())
        }

        val inicioTarea = Regex(
            """^(?:por\s+favor\s+)?(?:agenda|agendar|agrega|agregar|anota|anotar|recordame|recuerdame|crea|crear|nueva\s+tarea)(?:\s+una)?(?:\s+tarea)?(?:\s+que)?\s+"""
        )
        val coincidenciaInicio = inicioTarea.find(limpio)
        if (coincidenciaInicio != null) {
            val descripcionOriginal = original
                .drop(coincidenciaInicio.range.last + 1)
                .trim()
            construirTarea(descripcionOriginal)?.let { return it }
        }

        return JarvisCommand.Desconocido(original)
    }

    fun interpretarDictadoComoTarea(texto: String): JarvisCommand.AgregarTarea? {
        val original = texto.trim()
        if (original.isBlank()) return null
        val interpretada = interpretar(original)
        return if (interpretada is JarvisCommand.AgregarTarea) interpretada
        else construirTarea(original)
    }

    fun clienteSolicitado(texto: String): String? {
        val limpio = normalizar(texto)
        val patrones = listOf(
            Regex("""^(?:abrir|abri|mostrar|mostra|ver)\s+(?:el\s+)?cliente\s+(.+)$"""),
            Regex("""^(?:abrir|abri|mostrar|mostra|ver)\s+(?:los\s+)?equipos\s+(?:de|del cliente)\s+(.+)$""")
        )
        return patrones.firstNotNullOfOrNull { patron ->
            patron.find(limpio)?.groupValues?.getOrNull(1)?.trim()?.takeIf(String::isNotBlank)
        }
    }

    fun destinoSolicitado(texto: String): DestinoVoz? {
        val limpio = normalizar(texto)
        return when {
            Regex("""\b(?:vamos|ir|anda|abre|abri)\b.*\b(?:compras|ferreteria)\b""").containsMatchIn(limpio) -> DestinoVoz.LISTA_COMPRAS
            Regex("""\b(?:mostra|mostrame|mostrar|abri|abrime|abrir|ver|ir|anda)\b.*\bclientes\b""").containsMatchIn(limpio) -> DestinoVoz.CLIENTES
            Regex("""\b(?:mostra|mostrame|mostrar|abri|abrime|abrir|ver|ir|anda)\b.*\bequipos\b""").containsMatchIn(limpio) -> DestinoVoz.EQUIPOS
            Regex("""\b(?:mostra|mostrame|mostrar|abri|abrime|abrir|ver)\b.*\bproxima tarea\b""").containsMatchIn(limpio) -> DestinoVoz.PROXIMA_TAREA
            Regex("""\b(?:mostra|mostrame|mostrar|abri|abrime|abrir|ver)\b.*\bhistorial\b""").containsMatchIn(limpio) -> DestinoVoz.HISTORIAL
            Regex("""\b(?:crea|crear|nuevo|nueva|abri|abrir)\b.*\bpresupuesto\b""").containsMatchIn(limpio) -> DestinoVoz.PRESUPUESTOS
            else -> null
        }
    }

    fun movimientoSolicitado(texto: String): MovimientoVoz? {
        val limpio = normalizar(texto)
        val tipo = when {
            Regex("""\b(?:salida|gasto|debe)\b""").containsMatchIn(limpio) -> TipoMovimientoFinanciero.SALIDA
            Regex("""\b(?:ingreso|cobro|haber)\b""").containsMatchIn(limpio) -> TipoMovimientoFinanciero.INGRESO
            else -> return null
        }
        if (!Regex("""\b(?:registra|registrar|anota|anotar|agrega|agregar)\b""").containsMatchIn(limpio)) return null
        val numero = Regex("""\b(\d[\d.]*(?:,\d{1,2})?)\b""").find(limpio)?.groupValues?.get(1) ?: return null
        val importe = numero.replace(".", "").replace(',', '.').toDoubleOrNull() ?: return null
        val concepto = Regex("""(?i)\bpor\s+(.+)$""").find(texto)?.groupValues?.getOrNull(1)?.trim()
            ?: Regex("""(?i)\bdel?\s+(.+)$""").find(texto)?.groupValues?.getOrNull(1)?.trim()
            ?: "Movimiento por voz"
        return MovimientoVoz(tipo, importe, concepto)
    }

    fun informeTecnicoSolicitado(texto: String): InformeTecnicoVoz? {
        val original = texto.trim()
        val limpio = normalizar(original)
        val verbosAccion = """instal[eé]|repar[eé]|arregl[eé]|revis[eé]|cambi[eé]|hice\s+mantenimiento"""
        
        val esInforme = Regex("""\binforme\s+tecnico\b""").containsMatchIn(limpio) || 
                       Regex("""\b($verbosAccion)\b""").containsMatchIn(limpio) ||
                       (limpio.contains("mano de obra") || limpio.contains("materiales") || limpio.contains("le cobre"))

        if (!esInforme) return null

        val clienteMatch = Regex(
            """(?i)(?:al\s+cliente|para\s+el\s+cliente|a|para)\s+([a-záéíóúñ\s]+?)(?=\s+(?:le\s+)?(?:repar|arregl|revis|instal|hic|realic|cambi|cobr|factur|me\s+pago|un|el|la|en|por)\b|$)"""
        ).find(original)
        
        var cliente = clienteMatch?.groupValues?.getOrNull(1)?.trim(' ', ',', '.') ?: "Cliente Desconocido"

        // Si no se encontró con el patrón "a [cliente]", intentamos buscar al principio de la frase
        if (cliente == "Cliente Desconocido") {
            val inicio = original.split(" ").take(3).joinToString(" ")
            if (!Regex("""\b($verbosAccion|le|el|un|una)\b""", RegexOption.IGNORE_CASE).containsMatchIn(inicio)) {
                cliente = Regex("""^([a-záéíóúñ\s]+?)(?=\s+(?:le\s+)?(?:repar|arregl|revis|instal|hic|realic|cambi|cobr|factur|me\s+pago)\b|$)""", RegexOption.IGNORE_CASE)
                    .find(original)?.groupValues?.getOrNull(1)?.trim(' ', ',', '.') ?: "Cliente Desconocido"
            }
        }

        val equipo = Regex(
            """(?i)(?:repar\p{L}*|arregl\p{L}*|revis\p{L}*|instal\p{L}*|hice\s+mantenimiento\s+(?:a|en))\s+(?:el|la|un|una)?\s*([a-záéíóúñ\s]+?)(?=\s+(?:al\s+cliente|para\s+el\s+cliente|a|para|le\s+)?(?:cambi|reemplac|cobr|factur|me\s+pago)\b|$)"""
        ).find(original)?.groupValues?.getOrNull(1)?.trim(' ', ',', '.') ?: "Equipo Desconocido"

        val descripcion = Regex(
            """(?i)((?:repar\p{L}*|arregl\p{L}*|revis\p{L}*|instal\p{L}*|hice\s+mantenimiento|realic\p{L}*).+?)(?=\s+(?:le\s+)?(?:cobr|factur|me\s+pago|a|para)\p{L}*|$)"""
        ).find(original)?.groupValues?.getOrNull(1)?.trim(' ', ',', '.')
            ?: "Trabajo realizado"
        
        val mePago = Regex("""\bme\s+pag[oó]\b""", RegexOption.IGNORE_CASE).containsMatchIn(original)
        val datosReconocidos = AnalizadorTecnico.analizar(original)

        return InformeTecnicoVoz(
            cliente = cliente.trim(),
            equipo = equipo.trim().replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.forLanguageTag("es-AR")) else it.toString() },
            descripcion = descripcion.trim().replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.forLanguageTag("es-AR")) else it.toString() },
            fecha = fechaDelInforme(limpio),
            importeCobrado = datosReconocidos.total,
            cobradoConfirmado = mePago,
            datosTecnicos = datosReconocidos
        )
    }

    fun presupuestoSolicitado(texto: String): PresupuestoVoz? {
        if (destinoSolicitado(texto) != DestinoVoz.PRESUPUESTOS) return null
        val original = texto.trim()
        val cliente = Regex("""(?i)\bpara\s+(?:el\s+cliente\s+)?(.+?)(?=\s+por\s+|$)""")
            .find(original)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val concepto = Regex("""(?i)\bpor\s+(.+)$""").find(original)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        return PresupuestoVoz(cliente, concepto)
    }

    private fun construirTarea(descripcionOriginal: String): JarvisCommand.AgregarTarea? {
        val clienteCoincidente = Regex(
            """(?i)\bpara\s+(?:el\s+)?cliente\s+(.+?)\s+(?=(?:instalar|reparar|revisar|visitar|buscar|llevar|cambiar|hacer|realizar|colocar|retirar)\b)"""
        ).find(descripcionOriginal)
        val cliente = clienteCoincidente?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val descripcionSinCliente = clienteCoincidente?.let { descripcionOriginal.removeRange(it.range) } ?: descripcionOriginal
        val descripcionLimpia = normalizar(descripcionSinCliente)
        val coincidenciaHora = expresionHora.find(descripcionLimpia)
        val hora = coincidenciaHora?.let {
            val h = it.groupValues[1].ifBlank { it.groupValues[3] }.toInt()
            val m = it.groupValues[2].ifBlank { it.groupValues[4] }.ifBlank { "00" }.toInt()
            String.format(Locale.ROOT, "%02d:%02d", h, m)
        } ?: "Sin hora"
        val fecha = extraerFecha(descripcionSinCliente)
        val descripcion = descripcionSinCliente
            .replace(expresionHoraOriginal, " ")
            .replace(expresionFechaOriginal, " ")
            .replace(expresionFechaRelativa, " ")
            .replace(Regex("\\s+"), " ")
            .trim(' ', ',', '.')
            .ifBlank { descripcionOriginal }
        return descripcion.takeIf { it.isNotBlank() }
            ?.let { JarvisCommand.AgregarTarea(it, hora, fecha, cliente) }
    }

    private fun extraerFecha(texto: String): String {
        val relativa = expresionFechaRelativa.find(texto)?.groupValues?.get(1)?.lowercase()
        if (relativa != null) {
            val calendario = Calendar.getInstance()
            if (relativa != "hoy") calendario.add(Calendar.DAY_OF_MONTH, 1)
            return SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("es-AR")).format(calendario.time)
        }
        val numerica = expresionFechaOriginal.find(texto) ?: return ""
        val dia = numerica.groupValues[1].toIntOrNull() ?: return ""
        val mes = numerica.groupValues[2].toIntOrNull() ?: return ""
        var anio = numerica.groupValues[3].toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
        if (anio in 0..99) anio += 2_000
        val calendario = Calendar.getInstance().apply {
            isLenient = false
            set(Calendar.YEAR, anio)
            set(Calendar.MONTH, mes - 1)
            set(Calendar.DAY_OF_MONTH, dia)
        }
        return runCatching {
            calendario.time
            String.format(Locale.ROOT, "%02d/%02d/%04d", dia, mes, anio)
        }.getOrDefault("")
    }

    private fun fechaDelInforme(textoNormalizado: String): String {
        val calendario = Calendar.getInstance()
        when {
            Regex("""\banteayer\b""").containsMatchIn(textoNormalizado) -> calendario.add(Calendar.DAY_OF_MONTH, -2)
            Regex("""\bayer\b""").containsMatchIn(textoNormalizado) -> calendario.add(Calendar.DAY_OF_MONTH, -1)
        }
        return SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("es-AR")).format(calendario.time)
    }

    internal fun interpretarComoNumero(valor: String): Double? {
        val limpio = normalizar(valor)
            .replace(Regex("""\b(?:de|pesos?|peso)\b"""), "")
            .replace(" ", "")
        if (limpio.isBlank()) return null
        if (limpio.matches(Regex("""[\d.,]+"""))) {
            val normalizado = when {
                limpio.contains('.') && limpio.contains(',') -> limpio.replace(".", "").replace(',', '.')
                limpio.contains(',') -> limpio.replace(".", "").replace(',', '.')
                limpio.substringAfterLast('.', "").length == 3 -> limpio.replace(".", "")
                else -> limpio
            }
            return normalizado.toDoubleOrNull()
        }

        var restante = limpio
        var total = 0.0
        val marcaMillon = listOf("millones", "millon").firstOrNull { restante.contains(it) }
        if (marcaMillon != null) {
            val partes = restante.split(marcaMillon, limit = 2)
            total += (menorQueMil(partes[0]).takeIf { it > 0 } ?: 1) * 1_000_000.0
            restante = partes.getOrElse(1) { "" }
        }
        if (restante.contains("mil")) {
            val partes = restante.split("mil", limit = 2)
            total += (menorQueMil(partes[0]).takeIf { it > 0 } ?: 1) * 1_000.0
            restante = partes.getOrElse(1) { "" }
        }
        total += menorQueMil(restante)
        return total.takeIf { it > 0.0 }
    }

    private fun menorQueMil(valor: String): Int {
        var restante = valor
        if (restante.isBlank()) return 0
        restante.toIntOrNull()?.let { return it }

        var total = 0
        val centenas = linkedMapOf(
            "novecientos" to 900, "ochocientos" to 800, "setecientos" to 700,
            "seiscientos" to 600, "quinientos" to 500, "cuatrocientos" to 400,
            "trescientos" to 300, "doscientos" to 200, "ciento" to 100, "cien" to 100
        )
        centenas.entries.firstOrNull { restante.startsWith(it.key) }?.let {
            total += it.value
            restante = restante.removePrefix(it.key)
        }
        if (restante.isBlank()) return total

        val directos = mapOf(
            "cero" to 0, "uno" to 1, "un" to 1, "dos" to 2, "tres" to 3,
            "cuatro" to 4, "cinco" to 5, "seis" to 6, "siete" to 7, "ocho" to 8,
            "nueve" to 9, "diez" to 10, "once" to 11, "doce" to 12, "trece" to 13,
            "catorce" to 14, "quince" to 15, "dieciseis" to 16, "diecisiete" to 17,
            "dieciocho" to 18, "diecinueve" to 19, "veinte" to 20,
            "veintiuno" to 21, "veintidos" to 22, "veintitres" to 23,
            "veinticuatro" to 24, "veinticinco" to 25, "veintiseis" to 26,
            "veintisiete" to 27, "veintiocho" to 28, "veintinueve" to 29
        )
        directos[restante]?.let { return total + it }
        val decenas = linkedMapOf(
            "noventa" to 90, "ochenta" to 80, "setenta" to 70,
            "sesenta" to 60, "cincuenta" to 50, "cuarenta" to 40, "treinta" to 30
        )
        decenas.entries.firstOrNull { restante.startsWith(it.key) }?.let {
            total += it.value
            restante = restante.removePrefix(it.key).removePrefix("y")
        }
        total += directos[restante] ?: 0
        return total
    }

    internal fun normalizar(texto: String): String = Normalizer
        .normalize(texto.lowercase(Locale.forLanguageTag("es-AR")), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .replace(Regex("[^a-z0-9: .]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
}
