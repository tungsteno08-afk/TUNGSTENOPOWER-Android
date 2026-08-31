package com.tungstenopower.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test

class ControladorEstadoJarvisTest {
    private lateinit var controlador: ControladorEstadoJarvis
    private var ultimoEstado = EstadoMic.APAGADO
    private var reconocedorDetenido = false

    @Before
    fun setup() {
        controlador = ControladorEstadoJarvis(
            onCambioEstado = { estado, _ -> ultimoEstado = estado },
            onDetenerReconocedor = { reconocedorDetenido = true }
        )
        ultimoEstado = EstadoMic.APAGADO
        reconocedorDetenido = false
    }

    @Test
    fun iniciaEnApagado() {
        assertEquals(EstadoMic.APAGADO, controlador.obtenerEstado())
    }

    @Test
    fun nuevaSesionIncrementaIdYCambiaEstado() {
        val id1 = controlador.iniciarNuevaSesion()
        assertEquals(EstadoMic.PREPARANDO, controlador.obtenerEstado())
        val id2 = controlador.iniciarNuevaSesion()
        assertNotEquals(id1, id2)
    }

    @Test
    fun impideDobleInicioSimultaneo() {
        controlador.iniciarNuevaSesion()
        controlador.transicionarA(EstadoMic.ESCUCHANDO, "Test")
        assertEquals(EstadoMic.ESCUCHANDO, controlador.obtenerEstado())
        
        // Intentar saltar de ESCUCHANDO a ESCUCHANDO (no debería hacer nada destructivo)
        controlador.transicionarA(EstadoMic.ESCUCHANDO, "Reintento")
        assertEquals(EstadoMic.ESCUCHANDO, controlador.obtenerEstado())
    }

    @Test
    fun impideEscucharMientrasResponde() {
        controlador.iniciarNuevaSesion()
        controlador.transicionarA(EstadoMic.ESCUCHANDO, "Test")
        controlador.transicionarA(EstadoMic.PROCESANDO, "Test")
        controlador.transicionarA(EstadoMic.RESPONDIENDO, "Test")
        
        reconocedorDetenido = false
        // Intentar pasar a ESCUCHANDO desde RESPONDIENDO directamente es inválido según la lógica
        controlador.transicionarA(EstadoMic.ESCUCHANDO, "Intento inválido")
        assertEquals(EstadoMic.RESPONDIENDO, controlador.obtenerEstado())
    }

    @Test
    fun ignoraCallbacksAntiguos() {
        val idViejo = controlador.iniciarNuevaSesion()
        controlador.iniciarNuevaSesion() // Nuevo ID generado
        
        controlador.transicionarA(EstadoMic.ESCUCHANDO, "Callback atrasado", idViejo)
        // No debe haber cambiado a ESCUCHANDO porque el ID es viejo
        assertEquals(EstadoMic.PREPARANDO, controlador.obtenerEstado())
    }

    @Test
    fun recuperacionDespuesDeError() {
        controlador.iniciarNuevaSesion()
        controlador.transicionarA(EstadoMic.ERROR, "Fallo")
        assertEquals(EstadoMic.ERROR, controlador.obtenerEstado())
        
        controlador.iniciarNuevaSesion()
        assertEquals(EstadoMic.PREPARANDO, controlador.obtenerEstado())
    }

    @Test
    fun cierreDefinitivoInvalidaSesiones() {
        val id = controlador.iniciarNuevaSesion()
        controlador.forzarApagado("Cierre")
        assertEquals(EstadoMic.APAGADO, controlador.obtenerEstado())
        
        controlador.transicionarA(EstadoMic.ESCUCHANDO, "Post cierre", id)
        assertEquals(EstadoMic.APAGADO, controlador.obtenerEstado())
    }

    @Test
    fun callbackAntiguoNoPuedeApagarSesionNueva() {
        val idSesionA = controlador.iniciarNuevaSesion()
        controlador.transicionarA(EstadoMic.ESCUCHANDO, "Sesión A escuchando", idSesionA)
        
        // Se inicia una nueva sesión B (por ejemplo, por una reactivación automática)
        val idSesionB = controlador.iniciarNuevaSesion()
        controlador.transicionarA(EstadoMic.ESCUCHANDO, "Sesión B escuchando", idSesionB)
        
        // Llega un callback de error o apagado atrasado de la Sesión A
        controlador.transicionarA(EstadoMic.APAGADO, "Error atrasado de A", idSesionA)
        
        // La sesión B debe permanecer activa
        assertEquals(EstadoMic.ESCUCHANDO, controlador.obtenerEstado())
        assertEquals(idSesionB, controlador.obtenerSessionId())
    }
}
