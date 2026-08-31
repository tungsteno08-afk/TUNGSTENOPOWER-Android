package com.tungstenopower.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalizadorTecnicoTest {
    @Test
    fun extraeInformeTecnicoDeUnDictadoNatural() {
        val datos = AnalizadorTecnico.analizar(
            "Presión alta 250 psi, baja 65 psi, refrigerante R410A, carga 1,2 kg, " +
                "cambié capacitor y contactor, mano de obra 50.000, total 120.000"
        )

        assertEquals("250 psi", datos.presionAlta)
        assertEquals("65 psi", datos.presionBaja)
        assertEquals("R410A", datos.refrigerante)
        assertEquals(1.2, datos.cargaRefrigeranteKg, 0.001)
        assertTrue(datos.repuestos.contains("capacitor"))
        assertTrue(datos.repuestos.contains("contactor"))
        assertEquals(50_000.0, datos.manoDeObra, 0.001)
        assertEquals(120_000.0, datos.total, 0.001)
    }

    @Test
    fun noInventaDatosQueNoFueronDictados() {
        assertEquals(DatosTecnicosTrabajo(), AnalizadorTecnico.analizar("Limpieza general del equipo"))
    }

}
