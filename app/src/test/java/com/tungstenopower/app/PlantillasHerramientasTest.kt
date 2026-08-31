package com.tungstenopower.app

import org.junit.Assert.assertTrue
import org.junit.Test

class PlantillasHerramientasTest {
    @Test
    fun asignaHerramientasParaInstalacionDeAire() {
        val herramientas = PlantillasHerramientas.paraDescripcion("Instalar aire acondicionado split")
        assertTrue("Bomba de vacío" in herramientas)
        assertTrue("Escalera" in herramientas)
    }

    @Test
    fun asignaHerramientasParaHeladeraComercial() {
        val herramientas = PlantillasHerramientas.paraDescripcion("Reparación de heladera comercial")
        assertTrue("Detector de fugas" in herramientas)
        assertTrue("Termómetro" in herramientas)
    }
}
