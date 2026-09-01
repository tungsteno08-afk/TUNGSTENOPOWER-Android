package com.tungstenopower.app

internal data class DatosTecnicosTrabajo(
    val presionAlta: String = "",
    val presionBaja: String = "",
    val refrigerante: String = "",
    val cargaRefrigeranteKg: Double = 0.0,
    val repuestos: String = "",
    val manoDeObra: Double = 0.0,
    val materiales: Double = 0.0,
    val total: Double = 0.0
) {
    fun tieneDatos(): Boolean = presionAlta.isNotBlank() || presionBaja.isNotBlank() ||
        refrigerante.isNotBlank() || cargaRefrigeranteKg > 0.0 || repuestos.isNotBlank() ||
        manoDeObra > 0.0 || materiales > 0.0 || total > 0.0
}

internal data class TrabajoTecnicoNuevo(
    val cliente: String,
    val equipo: String,
    val descripcion: String,
    val fecha: String,
    val hora: String,
    val datosTecnicos: DatosTecnicosTrabajo = DatosTecnicosTrabajo()
)

/**
 * Convierte un informe hablado en datos editables. Nunca inventa valores:
 * solamente completa lo que reconoce con una etiqueta o unidad inequívoca.
 */
internal object AnalizadorTecnico {
    private val opcionesRegex = setOf(RegexOption.IGNORE_CASE)

    private val repuestosConocidos = listOf(
        "capacitor", "compresor", "contactor", "filtro", "termostato",
        "ventilador", "motor", "placa", "sensor", "válvula", "valvula",
        "presostato", "relay", "relé", "burlete", "resistencia"
    )

    fun analizar(texto: String): DatosTecnicosTrabajo {
        val alta = capturar(
            texto,
            """\b(?:presi[oó]n\s*)?alta\s*(?:de|en|:)?\s*(\d+(?:[.,]\d+)?)\s*(psi|bar|libras?)?"""
        )
        val baja = capturar(
            texto,
            """\b(?:presi[oó]n\s*)?baja\s*(?:de|en|:)?\s*(\d+(?:[.,]\d+)?)\s*(psi|bar|libras?)?"""
        )
        val refrigerante = Regex("""\bR\s*-?\s*(\d{2,3}[A-Za-z]?)\b""", opcionesRegex)
            .find(texto)
            ?.groupValues
            ?.getOrNull(1)
            ?.uppercase()
            ?.let { "R$it" }
            .orEmpty()
        val carga = Regex(
            """\b(?:carg(?:a|ado|ué|ue)|refrigerante)\s*(?:de|:)?\s*(\d+(?:[.,]\d+)?)\s*(?:kg|kilos?)\b""",
            opcionesRegex
        ).find(texto)?.groupValues?.getOrNull(1)?.let { numeroFlexible(it) } ?: 0.0
        val encontrados = repuestosConocidos
            .filter { texto.contains(it, ignoreCase = true) }
            .map { if (it == "valvula") "válvula" else if (it == "relé") "relay" else it }
            .distinct()
        val manoObra = encontrarImporte(texto, """mano\s+de\s+[oa]bra""")
        val materiales = encontrarImporte(texto, """materiales""")
        val totalReconocido = encontrarImporte(texto, """(?:total|cobr[eé]|importe)""")

        val totalSuma = manoObra + materiales
        val total = if (totalSuma > totalReconocido) totalSuma else totalReconocido

        return DatosTecnicosTrabajo(
            presionAlta = alta,
            presionBaja = baja,
            refrigerante = refrigerante,
            cargaRefrigeranteKg = carga,
            repuestos = encontrados.joinToString(", "),
            manoDeObra = manoObra,
            materiales = materiales,
            total = total
        )
    }

    private fun capturar(texto: String, patron: String): String {
        val grupos = Regex(patron, opcionesRegex).find(texto)?.groupValues ?: return ""
        val valor = grupos.getOrNull(1).orEmpty().replace(',', '.')
        val unidad = grupos.getOrNull(2).orEmpty().lowercase()
        return when {
            valor.isBlank() -> ""
            unidad.startsWith("bar") -> "$valor bar"
            else -> "$valor psi"
        }
    }

    private fun encontrarImporte(texto: String, etiqueta: String): Double {
        val despues = Regex("""\b$etiqueta\s*(?:de|:|\$)?\s*\$?\s*([a-z0-9.,]+)""", opcionesRegex)
            .find(texto)?.groupValues?.getOrNull(1)?.let { numeroFlexible(it) }
        if (despues != null && despues > 0.0) return despues

        return Regex("""([a-z0-9.,]+)\s*(?:\$)?\s*de\s+$etiqueta\b""", opcionesRegex)
            .find(texto)?.groupValues?.getOrNull(1)?.let { numeroFlexible(it) } ?: 0.0
    }

    private fun numeroFlexible(valor: String): Double? {
        val limpio = valor.trim().replace(" ", "")
        if (limpio.isBlank()) return null
        
        // Si ya es numérico puro, lo procesamos directamente
        if (limpio.matches(Regex("""[\d.,]+"""))) {
            val normalizado = when {
                limpio.contains('.') && limpio.contains(',') -> {
                    if (limpio.lastIndexOf(',') > limpio.lastIndexOf('.')) {
                        limpio.replace(".", "").replace(',', '.')
                    } else limpio.replace(",", "")
                }
                limpio.count { it == '.' } > 1 -> limpio.replace(".", "")
                limpio.count { it == ',' } > 1 -> limpio.replace(",", "")
                limpio.contains(',') -> {
                    val decimales = limpio.substringAfterLast(',').length
                    if (decimales in 1..2) limpio.replace(',', '.') else limpio.replace(",", "")
                }
                limpio.contains('.') -> {
                    val decimales = limpio.substringAfterLast('.').length
                    if (decimales == 3) limpio.replace(".", "") else limpio
                }
                else -> limpio
            }
            return normalizado.toDoubleOrNull()
        }

        // Si no es numérico puro, usamos el motor de JarvisCommandParser (que maneja palabras)
        return JarvisCommandParser.interpretarComoNumero(valor)
    }
}
