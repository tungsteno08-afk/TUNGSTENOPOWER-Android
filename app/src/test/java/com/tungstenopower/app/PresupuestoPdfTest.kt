package com.tungstenopower.app

import org.junit.Assert.assertEquals
import org.junit.Test

class PresupuestoPdfTest {
    @Test
    fun generaUnNombreDeArchivoSeguroYReconocible() {
        val presupuesto = Presupuesto(
            id = 7,
            fecha = "20/08/2026",
            cliente = "José Pérez / Comercio"
        )

        assertEquals(
            "Tungsteno_Presupuesto_0007_Jose_Perez_Comercio.pdf",
            PresupuestoPdf.nombreArchivo(presupuesto)
        )
    }
}
