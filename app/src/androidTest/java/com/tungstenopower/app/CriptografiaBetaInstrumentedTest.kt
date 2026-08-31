package com.tungstenopower.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CriptografiaBetaInstrumentedTest {

    @Test
    fun cifradoYDescifradoCompleto() {
        val aad = "test-uuid-aad".toByteArray()
        val original = "Mensaje secreto de prueba".toByteArray()
        
        val paquete = CriptografiaBeta.cifrar(original, aad)
        assertNotNull(paquete)
        
        val recuperado = CriptografiaBeta.descifrar(paquete, aad)
        assertArrayEquals(original, recuperado)
    }

    @Test
    fun fallaConAadIncorrecto() {
        val aadCorrecto = "aad-1".toByteArray()
        val aadIncorrecto = "aad-2".toByteArray()
        val original = "datos".toByteArray()
        
        val paquete = CriptografiaBeta.cifrar(original, aadCorrecto)
        
        try {
            CriptografiaBeta.descifrar(paquete, aadIncorrecto)
            fail("Debería haber fallado por AAD incorrecto (Tag mismatch)")
        } catch (e: Exception) {
            // Éxito: GCM detecta la manipulación o AAD incorrecto
        }
    }

    @Test
    fun detectaTruncamiento() {
        val aad = "aad".toByteArray()
        val original = "datos".toByteArray()
        val paquete = CriptografiaBeta.cifrar(original, aad)
        
        val truncado = paquete.copyOfRange(0, paquete.size - 5)
        
        try {
            CriptografiaBeta.descifrar(truncado, aad)
            fail("Debería haber fallado por paquete incompleto")
        } catch (e: Exception) {
            // Éxito
        }
    }

    @Test
    fun recuperacionTrasClaveInvalidada() {
        val aad = "aad".toByteArray()
        val original = "datos".toByteArray()
        
        CriptografiaBeta.cifrar(original, aad)
        CriptografiaBeta.invalidarClave()
        
        // Debe poder cifrar de nuevo generando una clave nueva
        val paqueteNuevo = CriptografiaBeta.cifrar(original, aad)
        val recuperado = CriptografiaBeta.descifrar(paqueteNuevo, aad)
        assertArrayEquals(original, recuperado)
    }

    @Test(expected = IllegalArgumentException::class)
    fun fallaConLongitudTotalDiferenteAPaqueteSize() {
        val original = "test".toByteArray()
        val aad = "aad".toByteArray()
        val paquete = CriptografiaBeta.cifrar(original, aad)
        
        // Alterar la longitud declarada en el buffer (offset 5 es la longitud en Int)
        val alterado = paquete.copyOf()
        val buffer = java.nio.ByteBuffer.wrap(alterado)
        buffer.position(5) 
        buffer.putInt(paquete.size + 1)
        
        CriptografiaBeta.descifrar(alterado, aad)
    }

    @Test(expected = IllegalArgumentException::class)
    fun fallaConIvSizeInvalido() {
        val original = "test".toByteArray()
        val aad = "aad".toByteArray()
        val paquete = CriptografiaBeta.cifrar(original, aad)
        
        // Alterar el byte del tamaño del IV (offset 17 en el nuevo formato)
        val alterado = paquete.copyOf()
        alterado[17] = 8.toByte() // Se espera 12
        
        CriptografiaBeta.descifrar(alterado, aad)
    }

    @Test(expected = IllegalArgumentException::class)
    fun fallaConPaqueteTruncadoAntesDelIv() {
        val original = "test".toByteArray()
        val aad = "aad".toByteArray()
        val paquete = CriptografiaBeta.cifrar(original, aad)
        
        val truncado = paquete.copyOfRange(0, 15) // Menor que HEADER_SIZE_FIXED (18)
        CriptografiaBeta.descifrar(truncado, aad)
    }

    @Test(expected = IllegalArgumentException::class)
    fun fallaConContenidoCifradoMenorDe16Bytes() {
        val aad = "aad".toByteArray()
        // Crear un paquete manual con ciphertext muy corto
        val buffer = java.nio.ByteBuffer.allocate(18 + 12 + 5)
        buffer.putInt(0x544E4750) // Magic
        buffer.put(1.toByte()) // Version
        buffer.putInt(buffer.capacity()) // Len
        buffer.putLong(System.currentTimeMillis()) // Fecha
        buffer.put(12.toByte()) // IV Size
        buffer.put(ByteArray(12)) // IV
        buffer.put(ByteArray(5)) // Ciphertext corto (min 16)
        
        CriptografiaBeta.descifrar(buffer.array(), aad)
    }
}
