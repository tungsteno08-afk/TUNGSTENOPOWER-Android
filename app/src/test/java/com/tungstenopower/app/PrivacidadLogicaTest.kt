package com.tungstenopower.app

import org.junit.Assert.*
import org.junit.Test

/**
 * Pruebas reales utilizando la lógica de producción extraída en DiagnosticoBeta.Clasificador.
 */
class PrivacidadLogicaTest {

    @Test
    fun politicaPorDefectoEsSensibleParaTiposDesconocidos() {
        val tipoDesconocido = "pago_recibido"
        val esSensible = DiagnosticoBeta.Clasificador.esRealmenteSensible(tipoDesconocido, emptyMap(), false)
        assertTrue("Los tipos desconocidos deben ser sensibles por defecto", esSensible)
    }

    @Test
    fun politicaDePrivacidadOffPorDefectoYRevocacion() {
        // 1. OFF por defecto (aceptado=false, version=0)
        assertFalse("Debe estar OFF por defecto", 
            GestorConsentimientoBeta.evaluarAutorizacion(false, 0))
        
        // 2. ON cuando se acepta versión actual
        val versionActual = GestorConsentimientoBeta.obtenerVersionConsentimiento()
        assertTrue("Debe estar ON tras aceptar", 
            GestorConsentimientoBeta.evaluarAutorizacion(true, versionActual))
            
        // 3. Revocación inmediata
        assertFalse("Debe estar OFF inmediatamente tras revocar", 
            GestorConsentimientoBeta.evaluarAutorizacion(false, versionActual))
    }

    @Test
    fun aislamientoRealDeArchivos() {
        // Obtenemos los archivos reales que administra el diagnóstico
        val archivosDiagnostico = DiagnosticoBeta.obtenerArchivosGestionados()
        
        // Lista conocida de prefijos o nombres de almacenamiento operativo
        val archivosOperativos = setOf(
            "agenda_local", "operaciones_locales", "configuracion_finanzas", 
            "presupuestos_locales", "respaldo_automatico.json"
        )
        
        for (archivo in archivosDiagnostico) {
            assertFalse("El archivo de diagnóstico '$archivo' no debe colisionar con el operativo",
                archivosOperativos.contains(archivo))
        }
    }

    @Test
    fun validacionDeValoresTecnicosEstrictos() {
        assertTrue(DiagnosticoBeta.Clasificador.esValorTecnicoValido(100))
        assertTrue(DiagnosticoBeta.Clasificador.esValorTecnicoValido(true))
        assertTrue(DiagnosticoBeta.Clasificador.esValorTecnicoValido("v0.6.1"))
        
        assertFalse("No se permiten espacios en valores técnicos", 
            DiagnosticoBeta.Clasificador.esValorTecnicoValido("Error en el sistema"))
        assertFalse("No se permiten palabras sensibles en valores técnicos", 
            DiagnosticoBeta.Clasificador.esValorTecnicoValido("cliente_fox"))
        assertFalse("No se permiten estructuras complejas", 
            DiagnosticoBeta.Clasificador.esValorTecnicoValido(mapOf("a" to 1)))
    }
}
