package com.tungstenopower.app

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.ToneGenerator
import android.os.Build
import android.os.PowerManager
import android.util.Log
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

internal object AlarmaTareaProgramador {
    private const val ANTICIPACION_MILLIS = 10 * 60 * 1_000L
    private const val ACTION_ALARMA = "com.tungstenopower.app.ALARMA_TAREA"
    const val EXTRA_TAREA_ID = "tarea_id"
    const val EXTRA_DESCRIPCION = "descripcion"
    const val EXTRA_FECHA_HORA = "fecha_hora"

    fun sincronizar(context: Context, tareas: List<Tarea>) {
        tareas.forEach { tarea ->
            if (tarea.completada) cancelar(context, tarea.id) else programar(context, tarea)
        }
    }

    @SuppressLint("MissingPermission")
    fun programar(context: Context, tarea: Tarea) {
        cancelar(context, tarea.id)
        if (tarea.completada || tarea.fecha.isBlank() || tarea.hora.equals("Sin hora", true)) return

        val comienzo = convertirAInstante(tarea.fecha, tarea.hora) ?: return
        if (comienzo <= System.currentTimeMillis()) return
        val aviso = (comienzo - ANTICIPACION_MILLIS).coerceAtLeast(System.currentTimeMillis() + 1_000)
        val alarma = context.getSystemService(AlarmManager::class.java) ?: return
        val pendiente = crearPendiente(context, tarea, PendingIntent.FLAG_UPDATE_CURRENT)

        runCatching {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarma.canScheduleExactAlarms()) {
                alarma.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, aviso, pendiente)
            } else {
                alarma.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, aviso, pendiente)
            }
        }.onFailure {
            alarma.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, aviso, pendiente)
        }
    }

    fun cancelar(context: Context, tareaId: Int) {
        val alarma = context.getSystemService(AlarmManager::class.java) ?: return
        val intento = Intent(context, AlarmaTareaReceiver::class.java).setAction("$ACTION_ALARMA.$tareaId")
        val pendiente = PendingIntent.getBroadcast(
            context,
            tareaId,
            intento,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        alarma.cancel(pendiente)
        pendiente.cancel()
    }

    private fun crearPendiente(context: Context, tarea: Tarea, bandera: Int): PendingIntent {
        val intento = Intent(context, AlarmaTareaReceiver::class.java)
            .setAction("$ACTION_ALARMA.${tarea.id}")
            .putExtra(EXTRA_TAREA_ID, tarea.id)
            .putExtra(EXTRA_DESCRIPCION, tarea.descripcion)
            .putExtra(EXTRA_FECHA_HORA, "${tarea.fecha} · ${tarea.hora}")
        return PendingIntent.getBroadcast(
            context,
            tarea.id,
            intento,
            bandera or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun convertirAInstante(fecha: String, hora: String): Long? {
        val texto = "$fecha $hora"
        val formato = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.forLanguageTag("es-AR")).apply {
            isLenient = false
        }
        val posicion = ParsePosition(0)
        val resultado = formato.parse(texto, posicion) ?: return null
        return resultado.time.takeIf { posicion.index == texto.length }
    }
}

class AlarmaTareaReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val descripcion = intent.getStringExtra(AlarmaTareaProgramador.EXTRA_DESCRIPCION)
            ?.takeIf { it.isNotBlank() } ?: "Próxima tarea"
        val fechaHora = intent.getStringExtra(AlarmaTareaProgramador.EXTRA_FECHA_HORA).orEmpty()
        mostrarNotificacion(context, descripcion, fechaHora)

        val pendiente = goAsync()
        Thread {
            val energia = context.getSystemService(PowerManager::class.java)
                ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TungstenoPower:AlarmaTarea")
                ?.apply { acquire(5_000) }
            reproducirAlarmaFuturista()
            if (energia?.isHeld == true) energia.release()
            pendiente.finish()
        }.start()
    }

    @Suppress("DEPRECATION")
    private fun mostrarNotificacion(context: Context, descripcion: String, fechaHora: String) {
        val canalId = "alarmas_tareas"
        val administrador = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            administrador?.createNotificationChannel(
                NotificationChannel(canalId, "Alarmas de tareas", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Avisos sonoros diez minutos antes de una tarea"
                    setSound(null, null)
                    enableVibration(false)
                }
            )
        }
        val abrir = PendingIntent.getActivity(
            context,
            7_000,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val constructor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(context, canalId)
        } else {
            Notification.Builder(context)
        }
        constructor
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Tarea en 10 minutos")
            .setContentText(descripcion)
            .setStyle(Notification.BigTextStyle().bigText("$descripcion\n$fechaHora"))
            .setCategory(Notification.CATEGORY_ALARM)
            .setContentIntent(abrir)
            .setAutoCancel(true)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            constructor.setPriority(Notification.PRIORITY_MAX)
        }
        val notificacion = constructor.build()
        administrador?.notify(intentId(descripcion), notificacion)
    }

    private fun intentId(descripcion: String): Int = 30_000 + (descripcion.hashCode() and 0x3FFF)

    internal fun reproducirAlarmaFuturista() {
        val frecuenciaMuestreo = 44_100
        val duracionSegundos = 3
        val cantidad = frecuenciaMuestreo * duracionSegundos
        val muestras = ShortArray(cantidad)
        var fase = 0.0

        for (indice in muestras.indices) {
            val tiempo = indice.toDouble() / frecuenciaMuestreo
            val bloque = tiempo % 0.50
            val activa = bloque < 0.40
            val barrido = 820.0 + (bloque / 0.40).coerceIn(0.0, 1.0) * 980.0
            val frecuencia = if ((tiempo / 0.50).toInt() % 2 == 0) barrido else 2_150.0 - barrido * 0.55
            fase += 2.0 * PI * frecuencia / frecuenciaMuestreo
            val pulso = (0.74 + 0.26 * sin(2.0 * PI * 7.0 * tiempo))
            val envolvente = when {
                !activa -> 0.0
                bloque < 0.035 -> bloque / 0.035
                bloque > 0.365 -> (0.40 - bloque) / 0.035
                else -> 1.0
            }
            val armonico = sin(fase) * 0.78 + sin(fase * 2.01) * 0.22
            muestras[indice] = (armonico * pulso * envolvente * Short.MAX_VALUE * 0.62)
                .toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }

        var pista: AudioTrack? = null
        val reproduccion = runCatching {
            val bufferMinimo = AudioTrack.getMinBufferSize(
                frecuenciaMuestreo,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            check(bufferMinimo > 0) { "Buffer de audio no disponible: $bufferMinimo" }

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(frecuenciaMuestreo)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(maxOf(bufferMinimo, 8_192))
                .build()
            pista = track
            check(track.state == AudioTrack.STATE_INITIALIZED) { "AudioTrack no inicializado" }
            track.setVolume(1f)
            track.play()

            var posicion = 0
            while (posicion < muestras.size) {
                val escritos = track.write(
                    muestras,
                    posicion,
                    muestras.size - posicion,
                    AudioTrack.WRITE_BLOCKING
                )
                check(escritos > 0) { "No se pudieron enviar muestras: $escritos" }
                posicion += escritos
            }
            Thread.sleep(150)
        }.onFailure {
            Log.e("TungstenoAlarma", "Falló el audio PCM; se usa respaldo tonal", it)
        }

        runCatching {
            if (pista?.playState == AudioTrack.PLAYSTATE_PLAYING) pista?.stop()
        }
        pista?.release()

        if (reproduccion.isFailure) reproducirRespaldoTonal()
    }

    private fun reproducirRespaldoTonal() {
        val generador = runCatching { ToneGenerator(AudioManager.STREAM_ALARM, 100) }
            .getOrNull() ?: return
        runCatching {
            repeat(7) { indice ->
                val tono = if (indice % 2 == 0) {
                    ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD
                } else {
                    ToneGenerator.TONE_PROP_BEEP2
                }
                generador.startTone(tono, 340)
                Thread.sleep(420)
            }
        }
        generador.release()
    }
}

class ReprogramarAlarmasReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val accionesValidas = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED
        )
        if (intent?.action !in accionesValidas) return
        AlarmaTareaProgramador.sincronizar(context, AgendaLocal.cargar(context))
    }
}
