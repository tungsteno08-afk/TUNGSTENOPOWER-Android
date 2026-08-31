package com.tungstenopower.app

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject

internal data class ItemCompra(
    val id: Int,
    val cantidad: String,
    val descripcion: String,
    val comprado: Boolean = false
)

internal object ListaComprasLocal {
    private const val PREFS = "lista_compras_temporal"
    private const val KEY = "items"

    fun cargar(context: Context): List<ItemCompra> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            List(array.length()) { indice ->
                array.getJSONObject(indice).let { item ->
                    ItemCompra(
                        id = item.getInt("id"),
                        cantidad = item.optString("cantidad", "1"),
                        descripcion = item.optString("descripcion"),
                        comprado = item.optBoolean("comprado", false)
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    fun guardar(context: Context, items: List<ItemCompra>) {
        val array = JSONArray()
        items.forEach { item ->
            array.put(JSONObject().apply {
                put("id", item.id)
                put("cantidad", item.cantidad)
                put("descripcion", item.descripcion)
                put("comprado", item.comprado)
            })
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putString(KEY, array.toString())
        }
    }

    fun borrar(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { remove(KEY) }
    }
}
