package com.tungstenopower.app

internal object AccionesTareasVoz {
    fun buscarPendiente(tareas: List<Tarea>, referencia: String): Int? {
        val buscada = JarvisCommandParser.normalizar(referencia)
            .removePrefix("la ")
            .trim()
        if (buscada.isBlank()) return null

        return tareas.withIndex()
            .filter { !it.value.completada }
            .map { indexado ->
                val descripcion = JarvisCommandParser.normalizar(indexado.value.descripcion)
                val puntaje = when {
                    descripcion == buscada -> 3
                    descripcion.contains(buscada) -> 2
                    buscada.contains(descripcion) -> 1
                    else -> 0
                }
                indexado.index to puntaje
            }
            .filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<Int, Int>> { it.second }.thenBy { it.first })
            .firstOrNull()
            ?.first
    }
}
