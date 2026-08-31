package com.tungstenopower.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.Normalizer
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.ceil

internal object PresupuestoPdf {
    private const val ANCHO_A4 = 595
    private const val ALTO_A4 = 842
    private const val ITEMS_POR_PAGINA = 14

    fun nombreArchivo(presupuesto: Presupuesto): String {
        val cliente = presupuesto.cliente.ifBlank { "sin_cliente" }
        val normalizado = Normalizer.normalize(cliente, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace(Regex("[^A-Za-z0-9]+"), "_")
            .trim('_')
            .take(32)
            .ifBlank { "sin_cliente" }
        val numero = presupuesto.id.coerceAtLeast(0).toString().padStart(4, '0')
        return "Tungsteno_Presupuesto_${numero}_$normalizado.pdf"
    }

    fun guardar(context: Context, uri: Uri, presupuesto: Presupuesto): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { salida ->
            salida.write(crearBytes(context, presupuesto))
        } ?: error("No se pudo abrir el archivo seleccionado")
    }

    fun compartir(context: Context, presupuesto: Presupuesto): Result<Unit> = runCatching {
        val carpeta = File(context.cacheDir, "presupuestos").apply { mkdirs() }
        val archivo = File(carpeta, nombreArchivo(presupuesto))
        archivo.writeBytes(crearBytes(context, presupuesto))
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", archivo)
        val envio = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Presupuesto Tungsteno Power")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val selector = Intent.createChooser(envio, "Compartir presupuesto")
        if (context !is Activity) selector.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(selector)
    }

    fun imprimir(context: Context, presupuesto: Presupuesto): Result<Unit> = runCatching {
        val bytes = crearBytes(context, presupuesto)
        val paginas = maxOf(1, ceil(presupuesto.items.size / ITEMS_POR_PAGINA.toDouble()).toInt())
        val administrador = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        administrador.print(
            "Presupuesto ${presupuesto.cliente.ifBlank { presupuesto.id.toString() }}",
            AdaptadorPdf(nombreArchivo(presupuesto), bytes, paginas),
            PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                .build()
        )
    }

    private fun crearBytes(context: Context, presupuesto: Presupuesto): ByteArray {
        val documento = PdfDocument()
        val paginas = presupuesto.items.chunked(ITEMS_POR_PAGINA).ifEmpty { listOf(emptyList()) }
        paginas.forEachIndexed { indicePagina, items ->
            val pagina = documento.startPage(
                PdfDocument.PageInfo.Builder(ANCHO_A4, ALTO_A4, indicePagina + 1).create()
            )
            dibujarPagina(
                context = context,
                canvas = pagina.canvas,
                presupuesto = presupuesto,
                items = items,
                indicePagina = indicePagina,
                cantidadPaginas = paginas.size
            )
            documento.finishPage(pagina)
        }
        return ByteArrayOutputStream().use { salida ->
            documento.writeTo(salida)
            documento.close()
            salida.toByteArray()
        }
    }

    private fun dibujarPagina(
        context: Context,
        canvas: Canvas,
        presupuesto: Presupuesto,
        items: List<ItemPresupuesto>,
        indicePagina: Int,
        cantidadPaginas: Int
    ) {
        val azul = Color.rgb(4, 65, 115)
        val celeste = Color.rgb(0, 174, 239)
        val gris = Color.rgb(77, 97, 111)
        val claro = Color.rgb(239, 247, 251)
        val verde = Color.rgb(0, 130, 92)
        val pintura = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(Color.WHITE)

        pintura.color = azul
        canvas.drawRect(0f, 0f, ANCHO_A4.toFloat(), 132f, pintura)
        pintura.color = celeste
        canvas.drawRect(0f, 126f, ANCHO_A4.toFloat(), 132f, pintura)

        runCatching {
            val logo = BitmapFactory.decodeResource(context.resources, R.drawable.tungsteno_logo_reference)
            canvas.drawBitmap(logo, null, RectF(38f, 22f, 132f, 116f), pintura)
        }
        texto(canvas, "TUNGSTENO POWER", 154f, 56f, 23f, Color.WHITE, true)
        texto(canvas, "SERVICIO TÉCNICO PROFESIONAL", 155f, 82f, 10f, Color.rgb(184, 228, 248), true)
        val numero = presupuesto.id.coerceAtLeast(0).toString().padStart(4, '0')
        texto(canvas, "PRESUPUESTO N.º $numero", 557f, 54f, 15f, Color.WHITE, true, Paint.Align.RIGHT)
        texto(canvas, "Página ${indicePagina + 1} de $cantidadPaginas", 557f, 80f, 9f, Color.rgb(184, 228, 248), false, Paint.Align.RIGHT)

        pintura.color = claro
        canvas.drawRoundRect(RectF(38f, 151f, 557f, 213f), 10f, 10f, pintura)
        texto(canvas, "FECHA", 55f, 174f, 8f, gris, true)
        texto(canvas, presupuesto.fecha.ifBlank { "—" }, 55f, 195f, 11f, azul, true)
        texto(canvas, "CLIENTE", 175f, 174f, 8f, gris, true)
        texto(canvas, presupuesto.cliente.ifBlank { "Sin especificar" }.take(42), 175f, 195f, 11f, azul, true)
        texto(canvas, "EQUIPO", 395f, 174f, 8f, gris, true)
        texto(canvas, presupuesto.equipo.ifBlank { "Sin especificar" }.take(26), 395f, 195f, 11f, azul, true)

        pintura.color = azul
        canvas.drawRoundRect(RectF(38f, 232f, 557f, 260f), 5f, 5f, pintura)
        texto(canvas, "CONCEPTO / TRABAJO", 50f, 251f, 9f, Color.WHITE, true)
        texto(canvas, "CANT.", 377f, 251f, 9f, Color.WHITE, true, Paint.Align.RIGHT)
        texto(canvas, "PRECIO", 463f, 251f, 9f, Color.WHITE, true, Paint.Align.RIGHT)
        texto(canvas, "SUBTOTAL", 545f, 251f, 9f, Color.WHITE, true, Paint.Align.RIGHT)

        var y = 282f
        val moneda = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-AR"))
        items.forEachIndexed { indice, item ->
            if (indice % 2 == 0) {
                pintura.color = Color.rgb(247, 251, 253)
                canvas.drawRect(38f, y - 17f, 557f, y + 17f, pintura)
            }
            texto(canvas, elipsis(item.descripcion, 54), 50f, y + 4f, 9.5f, Color.rgb(31, 54, 70), false)
            texto(canvas, numero(item.cantidad), 377f, y + 4f, 9.5f, gris, false, Paint.Align.RIGHT)
            texto(canvas, moneda.format(item.precioUnitario), 463f, y + 4f, 9.5f, gris, false, Paint.Align.RIGHT)
            texto(canvas, moneda.format(item.subtotal), 545f, y + 4f, 9.5f, azul, true, Paint.Align.RIGHT)
            y += 34f
        }

        if (indicePagina == cantidadPaginas - 1) {
            val totalY = 702f
            pintura.color = claro
            canvas.drawRoundRect(RectF(342f, totalY - 24f, 557f, totalY + 24f), 8f, 8f, pintura)
            texto(canvas, "TOTAL", 365f, totalY + 6f, 11f, azul, true)
            texto(canvas, moneda.format(presupuesto.total), 542f, totalY + 6f, 15f, verde, true, Paint.Align.RIGHT)
            if (presupuesto.observaciones.isNotBlank()) {
                texto(canvas, "OBSERVACIONES", 38f, 688f, 8f, gris, true)
                texto(canvas, elipsis(presupuesto.observaciones, 73), 38f, 708f, 9f, Color.rgb(31, 54, 70), false)
            }
            texto(canvas, "Validez de la propuesta: ${presupuesto.validezDias} días.", 38f, 742f, 9f, gris, false)
        }

        pintura.color = azul
        canvas.drawRect(0f, 780f, ANCHO_A4.toFloat(), ALTO_A4.toFloat(), pintura)
        texto(canvas, "TUNGSTENO POWER", 38f, 808f, 10f, Color.WHITE, true)
        texto(canvas, "Documento generado por Tungsteno Power", 38f, 827f, 8f, Color.rgb(184, 228, 248), false)
        texto(canvas, "Profesional · Claro · Confiable", 557f, 816f, 8f, Color.WHITE, true, Paint.Align.RIGHT)
    }

    private fun texto(
        canvas: Canvas,
        valor: String,
        x: Float,
        y: Float,
        tamanio: Float,
        color: Int,
        negrita: Boolean,
        alineacion: Paint.Align = Paint.Align.LEFT
    ) {
        val pintura = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = tamanio
            textAlign = alineacion
            typeface = Typeface.create("sans-serif", if (negrita) Typeface.BOLD else Typeface.NORMAL)
        }
        canvas.drawText(valor, x, y, pintura)
    }

    private fun numero(valor: Double): String =
        if (valor % 1.0 == 0.0) valor.toInt().toString() else String.format(Locale.US, "%.2f", valor)

    private fun elipsis(valor: String, maximo: Int): String =
        if (valor.length <= maximo) valor else valor.take(maximo - 1).trimEnd() + "…"

    private class AdaptadorPdf(
        private val nombre: String,
        private val contenido: ByteArray,
        private val paginas: Int
    ) : PrintDocumentAdapter() {
        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes?,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: Bundle?
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }
            callback.onLayoutFinished(
                PrintDocumentInfo.Builder(nombre)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(paginas)
                    .build(),
                true
            )
        }

        override fun onWrite(
            pages: Array<out android.print.PageRange>?,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onWriteCancelled()
                return
            }
            runCatching {
                FileOutputStream(destination.fileDescriptor).use { it.write(contenido) }
            }.onSuccess {
                callback.onWriteFinished(arrayOf(android.print.PageRange.ALL_PAGES))
            }.onFailure {
                callback.onWriteFailed(it.message)
            }
        }
    }
}
