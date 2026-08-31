package com.tungstenopower.app

import java.util.Locale
import java.util.regex.Pattern

enum class TipoComandoVoz {
    GASTO,
    INGRESO_TRABAJO,
    PRESUPUESTO,
    TAREA_PENDIENTE
}

data class ResultadoVoz(
    val tipo: TipoComandoVoz,
    val monto: Double,
    val montoMateriales: Double = 0.0,
    val montoManoObra: Double = 0.0,
    val concepto: String,
    val cliente: String? = null,
    val categoria: String = "Varios",
    val textoOriginal: String
)

object SmartVoiceDispatcher {

    fun procesar(texto: String): ResultadoVoz {
        val lower = texto.lowercase().trim()
        val cliente = extraerNombreCliente(texto)

        // 1. Detección de Desglose: Materiales + Mano de Obra
        val mat = extraerMontoCercano(lower, "material", "materiales", "repuesto", "repuestos")
        val mo = extraerMontoCercano(lower, "mano de obra", "mano obra", "trabajo", "instalacion", "reparacion")

        if (mat > 0 || mo > 0) {
            val total = mat + mo
            val concepto = if (mat > 0 && mo > 0) {
                "Instalación/Trabajo ($mat mat. + $mo m.o.)"
            } else if (mat > 0) {
                "Materiales/Repuestos ($mat)"
            } else {
                "Mano de obra ($mo)"
            }
            return ResultadoVoz(
                tipo = TipoComandoVoz.INGRESO_TRABAJO,
                monto = total,
                montoMateriales = mat,
                montoManoObra = mo,
                concepto = concepto,
                cliente = cliente,
                categoria = "Servicio Técnico",
                textoOriginal = texto
            )
        }

        val montoTotal = extraerMontoRobusto(texto)

        return when {
            // 2. Cobro / Ingreso general
            (lower.containsAny("cobre", "cobré", "le cobre", "le cobré", "facture", "facturé", "ingreso", "cobrele") ||
             lower.containsAny("instale", "instalé", "repare", "reparé", "cambie", "cambié")) && montoTotal > 0 -> {
                ResultadoVoz(
                    tipo = TipoComandoVoz.INGRESO_TRABAJO,
                    monto = montoTotal,
                    concepto = texto.replace(Regex("""(?i)\s*(y\s+)?(le\s+)?cobr[eé]\s*(\$)?\s*[\d.,]+\s*(pesos|mil)?"""), "").trim().ifEmpty { "Trabajo de taller" },
                    cliente = cliente,
                    categoria = "Ingreso Taller",
                    textoOriginal = texto
                )
            }

            // 3. Gasto
            lower.containsAny("cargue", "cargué", "gaste", "gasté", "compre", "compré", "pague", "pagué", "nafta", "gasoil") && montoTotal > 0 -> {
                val cat = when {
                    lower.containsAny("nafta", "gasoil", "ypf", "shell", "axion", "combustible", "gnc") -> "Combustible"
                    lower.containsAny("capacitor", "filtro", "gas", "r22", "r410", "141b", "valvula", "contactor", "repuesto", "cobre", "herramienta") -> "Repuestos"
                    else -> "Gastos Varios"
                }
                ResultadoVoz(
                    tipo = TipoComandoVoz.GASTO,
                    monto = montoTotal,
                    concepto = texto,
                    categoria = cat,
                    textoOriginal = texto
                )
            }

            // 4. Presupuesto
            lower.containsAny("presupuesto", "presupueste", "presupuesté", "le pase", "le pasé", "le mande", "le mandé") && montoTotal > 0 -> {
                ResultadoVoz(
                    tipo = TipoComandoVoz.PRESUPUESTO,
                    monto = montoTotal,
                    concepto = texto,
                    cliente = cliente,
                    categoria = "Presupuesto",
                    textoOriginal = texto
                )
            }

            // 5. Tarea
            else -> {
                val cleanTask = texto.replace(Regex("""(?i)^(tarea|recordar|anotar|pendiente|agendar)\s+"""), "")
                ResultadoVoz(
                    tipo = TipoComandoVoz.TAREA_PENDIENTE,
                    monto = montoTotal,
                    concepto = cleanTask,
                    cliente = cliente,
                    categoria = "Taller",
                    textoOriginal = texto
                )
            }
        }
    }

    private fun extraerMontoCercano(texto: String, vararg palabrasClave: String): Double {
        for (clave in palabrasClave) {
            val idx = texto.indexOf(clave)
            if (idx != -1) {
                val sub = texto.substring(maxOf(0, idx - 30), minOf(texto.length, idx + 40))
                val m = extraerMontoRobusto(sub)
                if (m > 0) return m
            }
        }
        return 0.0
    }

    private fun extraerMontoRobusto(texto: String): Double {
        val milMatch = Regex("""(\d+(?:[.,]\d+)?)\s*mil""", RegexOption.IGNORE_CASE).find(texto)
        if (milMatch != null) {
            val valNum = milMatch.groupValues[1].replace(',', '.').toDoubleOrNull() ?: 0.0
            return if (valNum < 1000) valNum * 1000 else valNum
        }

        val candidates = mutableListOf<Double>()
        val pCurr = Pattern.compile("""(?:\$|\bpesos\b)\s*(\d+(?:[.,]\d+)?)|(\d+(?:[.,]\d+)?)\s*(?:pesos|\$)""", Pattern.CASE_INSENSITIVE).matcher(texto)
        while (pCurr.find()) {
            val raw = pCurr.group(1) ?: pCurr.group(2) ?: continue
            val clean = raw.replace(".", "").replace(",", "")
            clean.toDoubleOrNull()?.let { candidates.add(it) }
        }

        val pThousand = Pattern.compile("""\b(\d{1,3}[.,]\d{3}(?:[.,]\d{3})*)\b""").matcher(texto)
        while (pThousand.find()) {
            val raw = pThousand.group(1) ?: continue
            val clean = raw.replace(".", "").replace(",", "")
            clean.toDoubleOrNull()?.let { candidates.add(it) }
        }

        val pLarge = Pattern.compile("""\b(\d{4,9})\b""").matcher(texto)
        while (pLarge.find()) {
            val raw = pLarge.group(1) ?: continue
            raw.toDoubleOrNull()?.let { candidates.add(it) }
        }

        return candidates.maxOrNull() ?: 0.0
    }

    fun extraerNombreCliente(texto: String): String? {
        // Intentar encontrar con prefijos comunes
        val regexConPrefijo = Regex("""(?i)(?:de|a|para|cliente|del|don|doña)\s+([a-záéíóúñ]+(?:\s+[a-záéíóúñ]+)?)""")
        val matchPrefijo = regexConPrefijo.find(texto)
        var name = matchPrefijo?.groupValues?.get(1)?.trim()

        // Si no hay prefijo, intentar buscar palabras con mayúscula inicial (si el texto tiene formato)
        // O simplemente buscar la última palabra si no es un monto
        if (name == null) {
            val palabras = texto.split(" ")
            if (palabras.size > 1) {
                val ultima = palabras.last().trim()
                if (ultima.isNotEmpty() && !ultima.any { it.isDigit() } && ultima.lowercase() !in listOf("pesos", "mil", "pesitos")) {
                    name = ultima
                }
            }
        }

        val finalName = name ?: return null
        if (finalName.lowercase() in listOf("un", "una", "el", "la", "los", "las", "materiales", "mano", "obra", "taller", "trabajo", "pesos", "mil")) return null
        
        return finalName.split(" ").joinToString(" ") { word ->
            word.lowercase().replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        }
    }

    private fun String.containsAny(vararg keywords: String): Boolean {
        return keywords.any { this.contains(it) }
    }
}
