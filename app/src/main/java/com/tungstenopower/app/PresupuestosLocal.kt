package com.tungstenopower.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

internal data class ItemPresupuesto(
    val descripcion: String,
    val cantidad: Double = 1.0,
    val precioUnitario: Double = 0.0
) {
    val subtotal: Double get() = cantidad * precioUnitario
}

internal data class Presupuesto(
    val id: Int,
    val fecha: String,
    val cliente: String = "",
    val equipo: String = "",
    val items: List<ItemPresupuesto> = emptyList(),
    val observaciones: String = "",
    val validezDias: Int = 15
) {
    val total: Double get() = items.sumOf(ItemPresupuesto::subtotal)
}

internal object PresupuestosLocal {
    private const val PREFS = "presupuestos_locales"
    private const val KEY = "presupuestos"

    fun cargar(context: Context): List<Presupuesto> {
        val raw = PersistenciaSeguraLocal.leerTexto(
            context,
            PREFS,
            KEY,
            PersistenciaSeguraLocal::esArrayJson
        ) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            List(array.length()) { indice ->
                val item = array.getJSONObject(indice)
                val conceptos = item.optJSONArray("items") ?: JSONArray()
                Presupuesto(
                    id = item.getInt("id"),
                    fecha = item.optString("fecha"),
                    cliente = item.optString("cliente"),
                    equipo = item.optString("equipo"),
                    items = List(conceptos.length()) { posicion ->
                        conceptos.getJSONObject(posicion).let { concepto ->
                            ItemPresupuesto(
                                descripcion = concepto.optString("descripcion"),
                                cantidad = concepto.optDouble("cantidad", 1.0),
                                precioUnitario = concepto.optDouble("precioUnitario", 0.0)
                            )
                        }
                    },
                    observaciones = item.optString("observaciones"),
                    validezDias = item.optInt("validezDias", 15)
                )
            }
        }.getOrElse { emptyList() }
    }

    fun guardar(context: Context, presupuestos: List<Presupuesto>) {
        val array = JSONArray()
        presupuestos.forEach { presupuesto ->
            array.put(JSONObject().apply {
                put("id", presupuesto.id)
                put("fecha", presupuesto.fecha)
                put("cliente", presupuesto.cliente)
                put("equipo", presupuesto.equipo)
                put("observaciones", presupuesto.observaciones)
                put("validezDias", presupuesto.validezDias)
                put("items", JSONArray().apply {
                    presupuesto.items.forEach { concepto ->
                        put(JSONObject().apply {
                            put("descripcion", concepto.descripcion)
                            put("cantidad", concepto.cantidad)
                            put("precioUnitario", concepto.precioUnitario)
                        })
                    }
                })
            })
        }
        PersistenciaSeguraLocal.guardarTexto(
            context,
            PREFS,
            KEY,
            array.toString(),
            PersistenciaSeguraLocal::esArrayJson
        )
    }
}
