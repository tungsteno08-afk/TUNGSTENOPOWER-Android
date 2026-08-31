package com.tungstenopower.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

internal data class Cliente(
    val id: Int,
    val nombre: String,
    val telefono: String = "",
    val direccion: String = "",
    val notas: String = "",
    val empresa: String = "",
    val cuitDni: String = "",
    val condicionFiscal: String = ""
)

internal data class Equipo(
    val id: Int,
    val nombre: String,
    val cliente: String = "",
    val marcaModelo: String = "",
    val serie: String = "",
    val estado: String = "En servicio",
    val refrigerante: String = "",
    val ubicacion: String = "",
    val fechaInstalacion: String = ""
)

internal data class Factura(
    val id: Int,
    val cliente: String,
    val concepto: String,
    val importe: Double,
    val vencimiento: String = "",
    val cobrada: Boolean = false,
    val entregado: Double = 0.0
)

internal object OperacionesLocal {
    private const val PREFS = "operaciones_locales"
    private const val KEY_CLIENTES = "clientes"
    private const val KEY_EQUIPOS = "equipos"
    private const val KEY_FACTURAS = "facturas"

    fun cargarClientes(context: Context): List<Cliente> = leerArray(context, KEY_CLIENTES) { item ->
        Cliente(
            id = item.getInt("id"),
            nombre = item.getString("nombre"),
            telefono = item.optString("telefono"),
            direccion = item.optString("direccion"),
            notas = item.optString("notas"),
            empresa = item.optString("empresa"),
            cuitDni = item.optString("cuitDni"),
            condicionFiscal = item.optString("condicionFiscal")
        )
    }

    fun guardarClientes(context: Context, clientes: List<Cliente>) = guardarArray(
        context,
        KEY_CLIENTES,
        clientes.map { cliente ->
            JSONObject().apply {
                put("id", cliente.id)
                put("nombre", cliente.nombre)
                put("telefono", cliente.telefono)
                put("direccion", cliente.direccion)
                put("notas", cliente.notas)
                put("empresa", cliente.empresa)
                put("cuitDni", cliente.cuitDni)
                put("condicionFiscal", cliente.condicionFiscal)
            }
        }
    )

    fun cargarEquipos(context: Context): List<Equipo> = leerArray(context, KEY_EQUIPOS) { item ->
        Equipo(
            id = item.getInt("id"),
            nombre = item.getString("nombre"),
            cliente = item.optString("cliente"),
            marcaModelo = item.optString("marcaModelo"),
            serie = item.optString("serie"),
            estado = item.optString("estado", "En servicio"),
            refrigerante = item.optString("refrigerante"),
            ubicacion = item.optString("ubicacion"),
            fechaInstalacion = item.optString("fechaInstalacion")
        )
    }

    fun guardarEquipos(context: Context, equipos: List<Equipo>) = guardarArray(
        context,
        KEY_EQUIPOS,
        equipos.map { equipo ->
            JSONObject().apply {
                put("id", equipo.id)
                put("nombre", equipo.nombre)
                put("cliente", equipo.cliente)
                put("marcaModelo", equipo.marcaModelo)
                put("serie", equipo.serie)
                put("estado", equipo.estado)
                put("refrigerante", equipo.refrigerante)
                put("ubicacion", equipo.ubicacion)
                put("fechaInstalacion", equipo.fechaInstalacion)
            }
        }
    )

    fun cargarFacturas(context: Context): List<Factura> = leerArray(context, KEY_FACTURAS) { item ->
        Factura(
            id = item.getInt("id"),
            cliente = item.optString("cliente"),
            concepto = item.getString("concepto"),
            importe = item.optDouble("importe", 0.0),
            vencimiento = item.optString("vencimiento"),
            cobrada = item.optBoolean("cobrada", false),
            entregado = item.optDouble("entregado", 0.0)
        )
    }

    fun guardarFacturas(context: Context, facturas: List<Factura>) = guardarArray(
        context,
        KEY_FACTURAS,
        facturas.map { factura ->
            JSONObject().apply {
                put("id", factura.id)
                put("cliente", factura.cliente)
                put("concepto", factura.concepto)
                put("importe", factura.importe)
                put("vencimiento", factura.vencimiento)
                put("cobrada", factura.cobrada)
                put("entregado", factura.entregado)
            }
        }
    )

    private fun <T> leerArray(context: Context, clave: String, convertir: (JSONObject) -> T): List<T> {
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
        PersistenciaSeguraLocal.guardarTexto(
            context,
            PREFS,
            clave,
            array.toString(),
            PersistenciaSeguraLocal::esArrayJson
        )
    }
}
