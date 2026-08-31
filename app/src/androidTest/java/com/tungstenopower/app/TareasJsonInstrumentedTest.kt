package com.tungstenopower.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TareasJsonInstrumentedTest {
    @Test
    fun serializacionConservaTodosLosCampos() {
        val original = Tarea(
            id = 91,
            descripcion = "Instalar aire acondicionado",
            hora = "09:30",
            cliente = "Cliente de prueba",
            equipo = "Split oficina",
            fecha = "21/08/2026",
            herramientas = listOf("Bomba de vacío", "Manifold"),
            herramientasMarcadas = listOf("Manifold")
        )

        val resultado = TareasJson.decodificar(TareasJson.codificar(listOf(original))).getOrThrow()

        assertEquals(listOf(original), resultado)
    }

    @Test
    fun formatoAnteriorSigueSiendoCompatible() {
        val anterior = """[{"id":7,"descripcion":"Revisar heladera","hora":"Sin hora"}]"""

        val tarea = TareasJson.decodificar(anterior).getOrThrow().single()

        assertEquals(7, tarea.id)
        assertEquals("Revisar heladera", tarea.descripcion)
        assertFalse(tarea.completada)
        assertEquals(emptyList<String>(), tarea.herramientas)
    }
}
