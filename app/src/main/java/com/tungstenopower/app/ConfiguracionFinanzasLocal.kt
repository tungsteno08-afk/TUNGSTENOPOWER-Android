package com.tungstenopower.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

internal data class NombresModulos(
    val clientes: String = "CLIENTES",
    val equipos: String = "EQUIPOS",
    val facturacion: String = "FACTURACIÓN",
    val historial: String = "HISTORIAL"
) {
    fun nombreDe(modulo: ModuloTitanio): String = when (modulo) {
        ModuloTitanio.CLIENTES -> clientes
        ModuloTitanio.EQUIPOS -> equipos
        ModuloTitanio.FACTURACION -> facturacion
        ModuloTitanio.HISTORIAL -> historial
    }
}

internal enum class TipoMovimientoFinanciero { INGRESO, SALIDA }

internal data class MovimientoFinanciero(
    val id: Int,
    val tipo: TipoMovimientoFinanciero,
    val concepto: String,
    val importe: Double,
    val fecha: String,
    val pagoProgramadoId: Int = 0,
    val facturaId: Int = 0,
    val periodo: String = "",
    val realId: String = ""
)

internal data class PagoProgramado(
    val id: Int,
    val nombre: String,
    val importe: Double = 0.0,
    val diaVencimiento: Int = 10,
    val periodoPagado: String = ""
)

internal object ConfiguracionFinanzasLocal {
    private const val PREFS = "configuracion_finanzas"
    private const val KEY_NOMBRES = "nombres_modulos"
    private const val KEY_MOVIMIENTOS = "movimientos"
    private const val KEY_PAGOS = "pagos_programados"

    fun cargarNombres(context: Context): NombresModulos {
        val raw = PersistenciaSeguraLocal.leerTexto(
            context,
            PREFS,
            KEY_NOMBRES,
            PersistenciaSeguraLocal::esObjetoJson
        ) ?: return NombresModulos()
        return runCatching {
            val item = JSONObject(raw)
            NombresModulos(
                clientes = item.optString("clientes", "CLIENTES"),
                equipos = item.optString("equipos", "EQUIPOS"),
                facturacion = item.optString("facturacion", "FACTURACIÓN"),
                historial = item.optString("historial", "HISTORIAL")
            )
        }.getOrElse { NombresModulos() }
    }

    fun guardarNombres(context: Context, nombres: NombresModulos) {
        val item = JSONObject().apply {
            put("clientes", nombres.clientes)
            put("equipos", nombres.equipos)
            put("facturacion", nombres.facturacion)
            put("historial", nombres.historial)
        }
        guardarTexto(context, KEY_NOMBRES, item.toString())
    }

    fun cargarMovimientos(context: Context): List<MovimientoFinanciero> =
        leerArray(context, KEY_MOVIMIENTOS) { item ->
            MovimientoFinanciero(
                id = item.getInt("id"),
                tipo = runCatching {
                    TipoMovimientoFinanciero.valueOf(item.getString("tipo"))
                }.getOrDefault(TipoMovimientoFinanciero.SALIDA),
                concepto = item.optString("concepto"),
                importe = item.optDouble("importe", 0.0),
                fecha = item.optString("fecha"),
                pagoProgramadoId = item.optInt("pagoProgramadoId", 0),
                facturaId = item.optInt("facturaId", 0),
                periodo = item.optString("periodo")
            )
        }

    fun guardarMovimientos(context: Context, movimientos: List<MovimientoFinanciero>) {
        guardarArray(context, KEY_MOVIMIENTOS, movimientos.map { movimiento ->
            JSONObject().apply {
                put("id", movimiento.id)
                put("tipo", movimiento.tipo.name)
                put("concepto", movimiento.concepto)
                put("importe", movimiento.importe)
                put("fecha", movimiento.fecha)
                put("pagoProgramadoId", movimiento.pagoProgramadoId)
                put("facturaId", movimiento.facturaId)
                put("periodo", movimiento.periodo)
            }
        })
    }

    fun cargarPagos(context: Context): List<PagoProgramado> {
        val existenPagosGuardados = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .contains(KEY_PAGOS)
        val guardados = leerArray(context, KEY_PAGOS) { item ->
            PagoProgramado(
                id = item.getInt("id"),
                nombre = item.optString("nombre"),
                importe = item.optDouble("importe", 0.0),
                diaVencimiento = item.optInt("diaVencimiento", 10).coerceIn(1, 31),
                periodoPagado = item.optString("periodoPagado")
            )
        }
        return if (existenPagosGuardados) guardados else {
            listOf(
                PagoProgramado(1, "Celular", diaVencimiento = 10),
                PagoProgramado(2, "Internet", diaVencimiento = 12),
                PagoProgramado(3, "EPEC", diaVencimiento = 15)
            )
        }
    }

    fun guardarPagos(context: Context, pagos: List<PagoProgramado>) {
        guardarArray(context, KEY_PAGOS, pagos.map { pago ->
            JSONObject().apply {
                put("id", pago.id)
                put("nombre", pago.nombre)
                put("importe", pago.importe)
                put("diaVencimiento", pago.diaVencimiento)
                put("periodoPagado", pago.periodoPagado)
            }
        })
    }

    private fun <T> leerArray(
        context: Context,
        clave: String,
        convertir: (JSONObject) -> T
    ): List<T> {
        val raw = PersistenciaSeguraLocal.leerTexto(
            context,
            PREFS,
            clave,
            PersistenciaSeguraLocal::esArrayJson
        ) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            List(array.length()) { indice -> convertir(array.getJSONObject(indice)) }
        }.getOrElse { emptyList() }
    }

    private fun guardarArray(context: Context, clave: String, objetos: List<JSONObject>) {
        val array = JSONArray()
        objetos.forEach(array::put)
        guardarTexto(context, clave, array.toString())
    }

    private fun guardarTexto(context: Context, clave: String, valor: String) {
        val validacion = if (clave == KEY_NOMBRES) {
            PersistenciaSeguraLocal::esObjetoJson
        } else {
            PersistenciaSeguraLocal::esArrayJson
        }
        PersistenciaSeguraLocal.guardarTexto(context, PREFS, clave, valor, validacion)
    }
}
