package com.tungstenopower.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JarvisCommandParserTest {
    @Test
    fun reconoceFraseDeActivacionConVariantes() {
        assertTrue(JarvisCommandParser.contieneActivacion("Atento, Jarvis"))
        assertTrue(JarvisCommandParser.contieneActivacion("atento yarbis"))
        assertTrue(JarvisCommandParser.contieneActivacion("¡ATENTO YARVIS!"))
        assertTrue(JarvisCommandParser.contieneActivacion("atentos"))
        assertTrue(JarvisCommandParser.contieneActivacion("atentos a Luis"))
        assertFalse(JarvisCommandParser.contieneActivacion("Jarvis aparece en una película"))
        assertFalse(JarvisCommandParser.contieneActivacion("atentos al trabajo que vamos a realizar esta mañana"))
    }

    @Test
    fun creaTareaConHora() {
        val orden = JarvisCommandParser.interpretar("Agendá llamar a Pedro a las 15:30")
        assertEquals(JarvisCommand.AgregarTarea("llamar a Pedro", "15:30"), orden)
    }

    @Test
    fun noConfundeCantidadConHora() {
        val orden = JarvisCommandParser.interpretar("Agendá comprar 2 tornillos")
        assertEquals(JarvisCommand.AgregarTarea("comprar 2 tornillos", "Sin hora"), orden)
    }

    @Test
    fun interpretaHoraSinMinutos() {
        val orden = JarvisCommandParser.interpretar("Recordame buscar a Emilia a las 8")
        assertEquals(JarvisCommand.AgregarTarea("buscar a Emilia", "08:00"), orden)
    }

    @Test
    fun convierteDictadoDirectoConFechaYHoraEnTarea() {
        val orden = JarvisCommandParser.interpretarDictadoComoTarea(
            "Comprar filtros el 21/08/2026 a las 15:30"
        )
        assertEquals(
            JarvisCommand.AgregarTarea("Comprar filtros", "15:30", "21/08/2026"),
            orden
        )
    }

    @Test
    fun convierteDictadoDirectoSinPalabraAgendar() {
        val orden = JarvisCommandParser.interpretarDictadoComoTarea("Retirar el repuesto")
        assertEquals(JarvisCommand.AgregarTarea("Retirar el repuesto", "Sin hora"), orden)
    }

    @Test
    fun interpretaConsultaYFinalizacion() {
        assertEquals(JarvisCommand.ListarPendientes, JarvisCommandParser.interpretar("qué tareas tengo pendientes"))
        assertEquals(JarvisCommand.MostrarPendientes, JarvisCommandParser.interpretar("mostrá mis tareas pendientes"))
        assertEquals(
            JarvisCommand.CompletarTarea("llamar a pedro"),
            JarvisCommandParser.interpretar("marcá como realizada la tarea llamar a Pedro")
        )
    }


    @Test
    fun interpretaApagadoSinConfundirUnaTareaComun() {
        assertEquals(JarvisCommand.Desactivar, JarvisCommandParser.interpretar("Jarvis descansa"))
        assertEquals(
            JarvisCommand.AgregarTarea("parar para comprar nafta", "Sin hora"),
            JarvisCommandParser.interpretar("Agendá parar para comprar nafta")
        )
    }

    @Test
    fun hastaElLunesCierraLaAplicacionEnAmbosOrdenes() {
        assertEquals(
            JarvisCommand.CerrarAplicacion,
            JarvisCommandParser.interpretar("Hasta el lunes Jarvis")
        )
        assertEquals(
            JarvisCommand.CerrarAplicacion,
            JarvisCommandParser.interpretar("Jarvis, hasta el lunes")
        )
    }

    @Test
    fun reconoceClienteParaAbrirSuFichaSinCrearTarea() {
        assertEquals("jere trey", JarvisCommandParser.clienteSolicitado("Abrir cliente Jere Trey"))
        assertEquals("pedro", JarvisCommandParser.clienteSolicitado("Mostrá los equipos de Pedro"))
        assertEquals(null, JarvisCommandParser.clienteSolicitado("Llamar al cliente Pedro"))
    }

    @Test
    fun reconoceLosAccesosPrincipalesPorVoz() {
        assertEquals(DestinoVoz.PROXIMA_TAREA, JarvisCommandParser.destinoSolicitado("Mostrame la próxima tarea"))
        assertEquals(DestinoVoz.HISTORIAL, JarvisCommandParser.destinoSolicitado("Abrir historial"))
        assertEquals(DestinoVoz.PRESUPUESTOS, JarvisCommandParser.destinoSolicitado("Crear presupuesto para Pedro"))
        assertEquals(DestinoVoz.LISTA_COMPRAS, JarvisCommandParser.destinoSolicitado("Jarvis, vamos de compras"))
        assertEquals(DestinoVoz.CLIENTES, JarvisCommandParser.destinoSolicitado("Abrime clientes"))
        assertEquals(DestinoVoz.EQUIPOS, JarvisCommandParser.destinoSolicitado("Mostrame los equipos"))
    }

    @Test
    fun asociaClienteAlTrabajoDictado() {
        val tarea = JarvisCommandParser.interpretarDictadoComoTarea(
            "Agendá para el cliente Pedro instalar aire acondicionado el 21/08/2026 a las 09:00"
        )
        assertEquals("Pedro", tarea?.cliente)
        assertEquals("instalar aire acondicionado", tarea?.descripcion)
    }

    @Test
    fun reconoceMovimientoConImporteNumerico() {
        val movimiento = JarvisCommandParser.movimientoSolicitado(
            "Registrá una salida de 20.000 por repuestos"
        )
        assertEquals(TipoMovimientoFinanciero.SALIDA, movimiento?.tipo)
        assertEquals(20_000.0, movimiento?.importe)
        assertEquals("repuestos", movimiento?.concepto)
    }

    @Test
    fun interpretaInformeTecnicoCompuestoConImporteEnPalabras() {
        val informe = JarvisCommandParser.informeTecnicoSolicitado(
            "Informe técnico ayer le trabajé a Sergio Fox le reparé el aire acondicionado de la habitación " +
                "le cambié el capacitor de arranque le cobré cientoveintemil pesos"
        )

        assertEquals("Sergio Fox", informe?.cliente)
        assertEquals("Aire acondicionado de la habitación", informe?.equipo)
        assertTrue(informe?.descripcion.orEmpty().contains("capacitor", ignoreCase = true))
        assertEquals(120_000.0, informe?.importeCobrado)
        assertTrue(informe?.datosTecnicos?.repuestos.orEmpty().contains("capacitor"))
        assertEquals(120_000.0, informe?.datosTecnicos?.total)
    }

    @Test
    fun interpretaImporteSeparadoComoLoEntregaGoogleVoz() {
        val informe = JarvisCommandParser.informeTecnicoSolicitado(
            "Informe técnico le trabajé para Pedro López le arreglé la heladera comercial " +
                "le cambié el relay y le cobré ciento veinte mil pesos"
        )

        assertEquals("Pedro López", informe?.cliente)
        assertEquals(120_000.0, informe?.importeCobrado)
    }
}
