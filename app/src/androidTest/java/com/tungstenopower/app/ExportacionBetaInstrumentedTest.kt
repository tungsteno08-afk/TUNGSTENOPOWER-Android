package com.tungstenopower.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ExportacionBetaInstrumentedTest {

    @Test
    fun preparaArchivoExportacionEnCacheDir() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = DiagnosticoBeta.prepararArchivoExportacion(context, false)
        
        assertNotNull(file)
        assertTrue(file!!.exists())
        assertTrue(file.absolutePath.contains("cache/beta_export"))
    }

    @Test
    fun limpiezaPurgerArchivosViejos() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dir = File(context.cacheDir, "beta_export").apply { mkdirs() }
        val oldFile = File(dir, "old_test.txt")
        oldFile.writeText("test")
        
        // Forzar fecha antigua (más de 1 hora)
        oldFile.setLastModified(System.currentTimeMillis() - (2 * 60 * 60 * 1000))
        
        DiagnosticoBeta.limpiarTemporalesVencidos(context)
        
        assertFalse(oldFile.exists())
    }
}
