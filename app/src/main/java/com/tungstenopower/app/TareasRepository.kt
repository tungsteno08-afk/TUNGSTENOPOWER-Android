package com.tungstenopower.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

internal data class Tarea(
    val id: Int,
    val descripcion: String,
    val hora: String,
    val cliente: String = "",
    val equipo: String = "",
    val completada: Boolean = false,
    val fecha: String = "",
    val herramientas: List<String> = emptyList(),
    val herramientasMarcadas: List<String> = emptyList(),
    val presionAlta: String = "",
    val presionBaja: String = "",
    val refrigerante: String = "",
    val cargaRefrigeranteKg: Double = 0.0,
    val repuestos: String = "",
    val manoDeObra: Double = 0.0,
    val materiales: Double = 0.0,
    val total: Double = 0.0,
    val realId: String = ""
)

internal interface RepositorioTareas {
    fun cargar(context: Context): List<Tarea>
    fun guardar(context: Context, tareas: List<Tarea>)
}

/** Repositorio compatible con los datos creados por todas las versiones previas. */
internal object AgendaLocal : RepositorioTareas {
    private const val PREFS = "agenda_local"
    private const val KEY = "tareas"

    override fun cargar(context: Context): List<Tarea> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = PersistenciaSeguraLocal.leerTexto(
            context,
            PREFS,
            KEY,
            PersistenciaSeguraLocal::esArrayJson
        ) ?: return if (!prefs.contains(KEY)) tareasIniciales() else emptyList()
        return TareasJson.decodificar(raw).getOrElse { emptyList() }
    }

    override fun guardar(context: Context, tareas: List<Tarea>) {
        val guardado = PersistenciaSeguraLocal.guardarTexto(
            context,
            PREFS,
            KEY,
            TareasJson.codificar(tareas),
            PersistenciaSeguraLocal::esArrayJson
        )
        if (guardado) AlarmaTareaProgramador.sincronizar(context, tareas)
    }

    private fun tareasIniciales(): List<Tarea> = listOf(
        Tarea(1, "Buscar a Camila", "12:45"),
        Tarea(2, "Llevar a Emilia a la escuela", "13:00"),
        Tarea(3, "Viajar a Río Cuarto", "13:30")
    )
}

/** Conversión aislada para poder probar y evolucionar el formato sin tocar la UI. */
internal object TareasJson {
    fun decodificar(raw: String): Result<List<Tarea>> = runCatching {
        val array = JSONArray(raw)
        List(array.length()) { index ->
            val item = array.getJSONObject(index)
            Tarea(
                id = item.getInt("id"),
                descripcion = item.getString("descripcion"),
                hora = item.optString("hora", "Sin hora"),
                cliente = item.optString("cliente", ""),
                equipo = item.optString("equipo", ""),
                completada = item.optBoolean("completada", false),
                fecha = item.optString("fecha", ""),
                herramientas = item.optJSONArray("herramientas").aListaDeTexto(),
                herramientasMarcadas = item.optJSONArray("herramientasMarcadas").aListaDeTexto(),
                presionAlta = item.optString("presionAlta", ""),
                presionBaja = item.optString("presionBaja", ""),
                refrigerante = item.optString("refrigerante", ""),
                cargaRefrigeranteKg = item.optDouble("cargaRefrigeranteKg", 0.0),
                repuestos = item.optString("repuestos", ""),
                manoDeObra = item.optDouble("manoDeObra", 0.0),
                total = item.optDouble("total", 0.0)
            )
        }
    }

    fun codificar(tareas: List<Tarea>): String = JSONArray().apply {
        tareas.forEach { tarea ->
            put(JSONObject().apply {
                put("id", tarea.id)
                put("descripcion", tarea.descripcion)
                put("hora", tarea.hora)
                put("cliente", tarea.cliente)
                put("equipo", tarea.equipo)
                put("completada", tarea.completada)
                put("fecha", tarea.fecha)
                put("herramientas", JSONArray(tarea.herramientas))
                put("herramientasMarcadas", JSONArray(tarea.herramientasMarcadas))
                put("presionAlta", tarea.presionAlta)
                put("presionBaja", tarea.presionBaja)
                put("refrigerante", tarea.refrigerante)
                put("cargaRefrigeranteKg", tarea.cargaRefrigeranteKg)
                put("repuestos", tarea.repuestos)
                put("manoDeObra", tarea.manoDeObra)
                put("total", tarea.total)
            })
        }
    }.toString()

    private fun JSONArray?.aListaDeTexto(): List<String> = this?.let { array ->
        List(array.length()) { posicion -> array.optString(posicion) }
    }.orEmpty()
}
