package com.tungstenopower.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccionesTareasVozTest {
    private val tareas = listOf(
        Tarea(1, "Instalar aire acondicionado en lo de Pedro", "09:00"),
        Tarea(2, "Reparar heladera comercial", "11:00"),
        Tarea(3, "Comprar repuestos", "Sin hora", completada = true)
    )

    @Test
    fun encuentraUnaTareaPendientePorReferenciaParcial() {
        assertEquals(1, AccionesTareasVoz.buscarPendiente(tareas, "heladera comercial"))
        assertEquals(0, AccionesTareasVoz.buscarPendiente(tareas, "instalar aire acondicionado"))
    }

    @Test
    fun noDevuelveTareasYaCompletadasNiReferenciasDesconocidas() {
        assertNull(AccionesTareasVoz.buscarPendiente(tareas, "comprar repuestos"))
        assertNull(AccionesTareasVoz.buscarPendiente(tareas, "cambiar compresor"))
    }
}
