package com.tungstenopower.app

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.media.MediaRecorder
import android.media.ToneGenerator
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.core.content.ContextCompat
import java.util.Locale

class JarvisVoiceService : Service(), RecognitionListener, LocationListener {
    companion object {
        const val ACTION_START = "com.tungstenopower.app.jarvis.START"
        const val ACTION_STOP = "com.tungstenopower.app.jarvis.STOP"
        const val ACTION_START_DRIVING = "com.tungstenopower.app.jarvis.START_DRIVING"
        const val ACTION_STOP_DRIVING = "com.tungstenopower.app.jarvis.STOP_DRIVING"
        const val ACTION_STATE = "com.tungstenopower.app.jarvis.STATE"
        const val ACTION_TASKS_CHANGED = "com.tungstenopower.app.jarvis.TASKS_CHANGED"
        const val ACTION_SHOW_PENDING = "com.tungstenopower.app.jarvis.SHOW_PENDING"
        const val ACTION_OPEN_CLIENT = "com.tungstenopower.app.jarvis.OPEN_CLIENT"
        const val ACTION_OPEN_SECTION = "com.tungstenopower.app.jarvis.OPEN_SECTION"
        const val ACTION_FINANCES_CHANGED = "com.tungstenopower.app.jarvis.FINANCES_CHANGED"
        const val ACTION_OPERATIONS_CHANGED = "com.tungstenopower.app.jarvis.OPERATIONS_CHANGED"
        const val ACTION_CLOSE_APP = "com.tungstenopower.app.jarvis.CLOSE_APP"
        const val EXTRA_CLIENT_QUERY = "client_query"
        const val EXTRA_SECTION = "section"
        const val SECTION_BUDGETS = "budgets"
        const val SECTION_HISTORY = "history"
        const val SECTION_SHOPPING = "shopping"
        const val SECTION_CLIENTS = "clients"
        const val SECTION_EQUIPMENT = "equipment"
        const val EXTRA_ACTIVE = "active"
        const val EXTRA_STATE = "state"
        const val EXTRA_DRIVING = "driving"

        const val STATE_WAITING = "waiting"
        const val STATE_LISTENING = "listening"
        const val STATE_PROCESSING = "processing"
        const val STATE_AUDIO_PAUSED = "audio_paused"
        const val STATE_ERROR = "error"
        const val STATE_DRIVING_MONITORING = "driving_monitoring"

        private const val TAG = "TungstenoJarvis"

        fun estaActivo(context: Context): Boolean =
            ConfiguracionAplicacion.jarvisActivo(context)

        fun modoConduccionActivo(context: Context): Boolean =
            ConfiguracionAplicacion.modoConduccionActivo(context)
    }

    private enum class Fase { ACTIVACION, ORDEN, PREGUNTA_COBRO, CONFIRMACION_INFORME }

    private val handler = Handler(Looper.getMainLooper())
    private val audioManager by lazy { getSystemService(AudioManager::class.java) }
    private val locationManager by lazy { getSystemService(LocationManager::class.java) }
    private var reconocedor: SpeechRecognizer? = null
    private var informePendiente: InformeTecnicoVoz? = null
    private val controlador = ControladorEstadoJarvis(
        onCambioEstado = { estado, motivo ->
            handler.post { sincronizarEstadoConInterfaz(estado) }
        },
        onDetenerReconocedor = {
            handler.post {
                runCatching { 
                    reconocedor?.stopListening()
                    reconocedor?.cancel() 
                }
                escuchando = false
            }
        }
    )
    private var escuchando = false
    private var ignorarProximoError = false
    private var fase = Fase.ACTIVACION
    private var pausadoPorAudio = false
    private var audioLibreDesde = 0L
    private var pausaMinimaHasta = 0L
    private var salidaPropiaHasta = 0L
    private var ultimoInicioEscucha = 0L
    private var modoConduccion = false
    private var escuchaConduccionActiva = false
    private var debajoDeUmbralDesde = 0L
    private var ultimaUbicacion: Location? = null
    private var voz: TextToSpeech? = null
    private var vozLista = false

    private val comenzarEscuchaPendiente = Runnable { comenzarEscucha() }
    private val guardiaDeAudio = object : Runnable {
        override fun run() {
            if (controlador.obtenerEstado() != EstadoMic.APAGADO) evaluarDisponibilidadDeAudio()
            handler.postDelayed(this, 750)
        }
    }

    private fun sincronizarEstadoConInterfaz(estado: EstadoMic) {
        val (estaActivo, stringEstado) = when (estado) {
            EstadoMic.APAGADO -> false to STATE_WAITING
            EstadoMic.PREPARANDO -> true to (if (modoConduccion && !escuchaConduccionActiva) STATE_DRIVING_MONITORING else STATE_WAITING)
            EstadoMic.ESCUCHANDO -> true to STATE_LISTENING
            EstadoMic.PROCESANDO -> true to STATE_PROCESSING
            EstadoMic.RESPONDIENDO -> true to STATE_PROCESSING // Mantener compatible
            EstadoMic.ERROR -> true to STATE_ERROR
        }
        publicarEstado(estaActivo, stringEstado)
    }

    override fun onCreate() {
        super.onCreate()
        DiagnosticoBeta.inicializar(applicationContext)
        DiagnosticoBeta.registrarEvento("servicio_voz_creado")
        crearCanalNotificacion()
        voz = TextToSpeech(applicationContext) { resultado ->
            vozLista = resultado == TextToSpeech.SUCCESS
            if (vozLista) {
                val motor = voz ?: return@TextToSpeech
                configurarVozJarvis(motor)
            }
        }
        handler.post(guardiaDeAudio)
    }

    private fun configurarVozJarvis(motor: TextToSpeech) {
        val localeArgentina = Locale.forLanguageTag("es-AR")
        motor.language = localeArgentina
        val indicadoresFemeninos = listOf("female", "femenina", "femenino", "mujer", "woman")
        val vocesEspanol = motor.voices.orEmpty().filter { it.locale.language == "es" }
        Log.i(TAG, "Voces españolas disponibles: ${vocesEspanol.joinToString { "${it.name}[${it.locale}]" }}")
        val elegida = vocesEspanol.maxByOrNull { candidata ->
            val nombre = candidata.name.lowercase(Locale.ROOT)
            var puntaje = candidata.quality
            if (indicadoresFemeninos.any(nombre::contains)) puntaje += 10_000
            if (candidata.locale.country.equals("AR", true)) puntaje += 1_000
            if (!candidata.isNetworkConnectionRequired) puntaje += 500
            puntaje
        }
        if (elegida != null) motor.voice = elegida
        val marcadaFemenina = elegida?.name
            ?.lowercase(Locale.ROOT)
            ?.let { nombre -> indicadoresFemeninos.any(nombre::contains) }
            ?: false
        // Una voz femenina instalada conserva su timbre natural. Si el motor no
        // informa el género, el leve ajuste evita que la alternativa suene grave.
        motor.setPitch(if (marcadaFemenina) 1.00f else 1.12f)
        motor.setSpeechRate(0.90f)
        Log.i(TAG, "Voz Jarvis configurada: ${elegida?.name ?: "predeterminada"}; femenina=$marcadaFemenina")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP || intent?.action == ACTION_STOP_DRIVING) {
            detenerServicioCompleto()
            return START_NOT_STICKY
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            publicarEstado(false, STATE_ERROR)
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_START_DRIVING || (intent == null && modoConduccionActivo(this))) {
            if (!tienePermisoUbicacion()) {
                controlador.transicionarA(EstadoMic.ERROR, "Falta permiso de ubicación")
                stopSelf()
                return START_NOT_STICKY
            }
            iniciarEnPrimerPlano(STATE_DRIVING_MONITORING, incluirUbicacion = true)
            modoConduccion = true
            escuchaConduccionActiva = false
            controlador.transicionarA(EstadoMic.PREPARANDO, "Iniciando monitoreo de conducción")
            guardarModoConduccion(true)
            guardarActivo(false)
            iniciarUbicacion()
            return START_STICKY
        }
        iniciarEnPrimerPlano(STATE_WAITING, incluirUbicacion = false)
        if (reconocedor == null) crearReconocedor()
        controlador.iniciarNuevaSesion()
        guardarActivo(true)
        fase = Fase.ORDEN
        pausadoPorAudio = false
        Log.i(TAG, "Dictado directo activado desde el logo")
        controlador.transicionarA(EstadoMic.ESCUCHANDO, "Inicio de dictado directo")
        reproducirSenalDeEscucha()
        handler.removeCallbacks(comenzarEscuchaPendiente)
        handler.postDelayed(comenzarEscuchaPendiente, 650)
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun iniciarEnPrimerPlano(estado: String, incluirUbicacion: Boolean) {
        val notificacion = construirNotificacion(estado)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val tipos = if (incluirUbicacion) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            } else ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            startForeground(42, notificacion, tipos)
        } else {
            startForeground(42, notificacion)
        }
    }

    private fun crearCanalNotificacion() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canal = NotificationChannel(
                "jarvis_escucha",
                "Dictado de tareas",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Indica cuándo Tungsteno Power escucha una tarea"
                setSound(null, null)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
        }
    }

    private fun construirNotificacion(estado: String): Notification {
        val abrir = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val detener = PendingIntent.getService(
            this,
            2,
            Intent(this, JarvisVoiceService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val texto = when (estado) {
            STATE_LISTENING -> "Escuchando tu orden"
            STATE_PROCESSING -> "Procesando la orden"
            STATE_AUDIO_PAUSED -> "En pausa mientras otra aplicación usa el audio"
            STATE_ERROR -> "La escucha necesita atención"
            STATE_DRIVING_MONITORING -> "Modo conducción: esperando superar 15 km/h"
            else -> "Dictado finalizado"
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, "jarvis_escucha")
        } else {
            @Suppress("DEPRECATION") Notification.Builder(this)
        }
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Tungsteno Power · Dictado de tareas")
            .setContentText(texto)
            .setContentIntent(abrir)
            .setOngoing(true)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, R.drawable.ic_launcher_foreground),
                    "Cancelar",
                    detener
                ).build()
            )
            .build()
    }

    private fun actualizarNotificacion(estado: String) {
        getSystemService(NotificationManager::class.java).notify(42, construirNotificacion(estado))
    }

    private fun publicarEstado(estaActivo: Boolean = (controlador.obtenerEstado() != EstadoMic.APAGADO), estado: String) {
        DiagnosticoJarvis.actualizarServicio(estado)
        actualizarNotificacion(estado)
        sendBroadcast(
            Intent(ACTION_STATE)
                .setPackage(packageName)
                .putExtra(EXTRA_ACTIVE, estaActivo)
                .putExtra(EXTRA_STATE, estado)
                .putExtra(EXTRA_DRIVING, modoConduccion)
        )
    }

    private fun guardarActivo(valor: Boolean) {
        ConfiguracionAplicacion.guardarJarvisActivo(this, valor)
    }

    private fun guardarModoConduccion(valor: Boolean) {
        ConfiguracionAplicacion.guardarModoConduccion(this, valor)
    }

    @Suppress("MissingPermission")
    private fun iniciarUbicacion() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            runCatching {
                if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 15_000L, 50f, this)
                }
            }.onFailure { Log.e(TAG, "No se pudo iniciar la ubicación precisa", it) }
        }
        runCatching {
            if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 30_000L, 100f, this)
            }
        }.onFailure { Log.e(TAG, "No se pudo iniciar la ubicación aproximada", it) }
    }

    private fun tienePermisoUbicacion(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    override fun onLocationChanged(location: Location) {
        if (!modoConduccion) return
        val anterior = ultimaUbicacion
        ultimaUbicacion = Location(location)
        val velocidadDirecta = location.speed.takeIf { location.hasSpeed() && it >= 0f }?.times(3.6f)
        val velocidadCalculada = anterior?.let {
            val segundos = (location.time - it.time) / 1_000f
            if (segundos in 2f..60f && location.accuracy <= 80f && it.accuracy <= 80f) {
                (it.distanceTo(location) / segundos) * 3.6f
            } else null
        }
        val velocidadKmH = velocidadDirecta ?: velocidadCalculada ?: run {
            Log.i(TAG, "Ubicación sin velocidad utilizable; proveedor=${location.provider}")
            return
        }
        DiagnosticoJarvis.actualizarUbicacion(velocidadKmH, location.provider)
        Log.i(TAG, "Modo conducción: velocidad=${"%.1f".format(velocidadKmH)} km/h proveedor=${location.provider}")
        when {
            velocidadKmH > 15f -> {
                debajoDeUmbralDesde = 0L
                if (!escuchaConduccionActiva) activarEscuchaConduccion()
            }
            velocidadKmH < 10f && escuchaConduccionActiva -> {
                if (debajoDeUmbralDesde == 0L) debajoDeUmbralDesde = SystemClock.elapsedRealtime()
                if (SystemClock.elapsedRealtime() - debajoDeUmbralDesde >= 120_000L) pausarEscuchaConduccion()
            }
            else -> debajoDeUmbralDesde = 0L
        }
    }

    private fun activarEscuchaConduccion() {
        if (reconocedor == null) crearReconocedor()
        escuchaConduccionActiva = true
        controlador.iniciarNuevaSesion()
        fase = Fase.ACTIVACION
        pausadoPorAudio = false
        guardarActivo(true)
        Log.i(TAG, "Umbral superado; activando Atento Jarvis")
        reproducirSenalDeEscucha()
        handler.removeCallbacks(comenzarEscuchaPendiente)
        handler.postDelayed(comenzarEscuchaPendiente, 500)
    }

    private fun pausarEscuchaConduccion() {
        escuchaConduccionActiva = false
        debajoDeUmbralDesde = 0L
        guardarActivo(false)
        handler.removeCallbacks(comenzarEscuchaPendiente)
        controlador.transicionarA(EstadoMic.PREPARANDO, "Pausa de escucha por baja velocidad")
    }

    private fun reproducirSenalDeEscucha() {
        // Da margen para que el tono termine por completo antes de comprobar
        // si otra aplicación está reproduciendo audio.
        salidaPropiaHasta = SystemClock.elapsedRealtime() + 2_500
        runCatching {
            ToneGenerator(AudioManager.STREAM_ALARM, 92).apply {
                startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 420)
                handler.postDelayed({ release() }, 520)
            }
        }
    }

    private fun finalizarDictado(estado: String = STATE_WAITING) {
        if (modoConduccion && escuchaConduccionActiva) {
            fase = Fase.ACTIVACION
            publicarEstado(true, estado)
            handler.removeCallbacks(comenzarEscuchaPendiente)
            handler.postDelayed(comenzarEscuchaPendiente, 900)
            return
        }
        detenerServicioCompleto()
    }

    private fun detenerServicioCompleto() {
        escuchaConduccionActiva = false
        modoConduccion = false
        guardarActivo(false)
        runCatching { locationManager.removeUpdates(this) }
        handler.removeCallbacks(comenzarEscuchaPendiente)
        controlador.forzarApagado("Detener servicio completo")
        stopSelf()
    }

    private fun cerrarAplicacionConDespedida() {
        escuchaConduccionActiva = false
        handler.removeCallbacks(comenzarEscuchaPendiente)
        SesionAplicacion.guardarAutenticada(applicationContext, false)

        fun finalizarCierre() {
            guardarModoConduccion(false)
            guardarActivo(false)
            sendBroadcast(Intent(ACTION_CLOSE_APP).setPackage(packageName))
            controlador.forzarApagado("Cierre con despedida")
            stopSelf()
        }

        val motor = voz
        if (!vozLista || motor == null) {
            finalizarCierre()
            return
        }
        controlador.transicionarA(EstadoMic.RESPONDIENDO, "Despedida")
        salidaPropiaHasta = SystemClock.elapsedRealtime() + 8_000L
        motor.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) { handler.post(::finalizarCierre) }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) { handler.post(::finalizarCierre) }
        })
        val resultado = motor.speak(
            "Perfecto, señor. No lo interrumpo más hasta el lunes.",
            TextToSpeech.QUEUE_FLUSH,
            null,
            "cerrar_tungsteno"
        )
        if (resultado == TextToSpeech.ERROR) finalizarCierre()
    }

    private fun hablarYFinalizar(mensaje: String) {
        handler.removeCallbacks(comenzarEscuchaPendiente)
        ignorarProximoError = escuchando
        controlador.transicionarA(EstadoMic.RESPONDIENDO, "Hablar y finalizar")
        val motor = voz
        if (!vozLista || motor == null) {
            finalizarDictado()
            return
        }
        salidaPropiaHasta = SystemClock.elapsedRealtime() + 20_000L
        motor.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) { handler.post { finalizarDictado() } }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) { handler.post { finalizarDictado(STATE_ERROR) } }
        })
        val resultado = motor.speak(mensaje, TextToSpeech.QUEUE_FLUSH, null, "respuesta_jarvis")
        if (resultado == TextToSpeech.ERROR) finalizarDictado(STATE_ERROR)
    }

    private fun resumenPendientes(): String {
        val pendientes = AgendaLocal.cargar(this).filterNot(Tarea::completada)
        if (pendientes.isEmpty()) return "No tenés tareas pendientes."
        val primeras = pendientes.take(5).mapIndexed { indice, tarea ->
            val momento = listOf(tarea.fecha, tarea.hora)
                .filter { it.isNotBlank() && it != "Sin hora" }
                .joinToString(" a las ")
                .takeIf(String::isNotBlank)
                ?.let { ", $it" }
                .orEmpty()
            "${indice + 1}: ${tarea.descripcion}$momento"
        }.joinToString(". ")
        val restantes = (pendientes.size - 5).takeIf { it > 0 }
            ?.let { ". Y hay $it tareas más" }
            .orEmpty()
        return "Tenés ${pendientes.size} tareas pendientes. $primeras$restantes."
    }

    private fun crearIntentReconocimiento(): Intent =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-AR")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "es-AR")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, fase == Fase.ACTIVACION)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1_200L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 3_000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 5_000L)
        }

    private fun crearReconocedor() {
        runCatching { reconocedor?.destroy() }
        reconocedor = if (SpeechRecognizer.isRecognitionAvailable(this)) {
            runCatching {
                SpeechRecognizer.createSpeechRecognizer(this).also {
                    it.setRecognitionListener(this)
                }
            }.onFailure { Log.e(TAG, "No se pudo crear el reconocedor", it) }.getOrNull()
        } else {
            Log.e(TAG, "Android informa que no hay reconocimiento de voz disponible")
            null
        }
    }

    private fun hayGrabacionExterna(): Boolean {
        val configuraciones = runCatching { audioManager.activeRecordingConfigurations }.getOrDefault(emptyList())
        if (configuraciones.isEmpty()) return false
        // Algunos teléfonos informan el reconocedor de Google como fuente MIC en vez de
        // VOICE_RECOGNITION. Mientras Jarvis ya está escuchando, una sola grabación es
        // la propia sesión y no debe provocar que el servicio se apague a sí mismo.
        if (escuchando) return configuraciones.size > 1
        return configuraciones.any {
            it.clientAudioSource != MediaRecorder.AudioSource.VOICE_RECOGNITION ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && it.isClientSilenced)
        }
    }

    private fun hayReproduccionExterna(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            SystemClock.elapsedRealtime() < salidaPropiaHasta
        ) return false
        return runCatching { audioManager.activePlaybackConfigurations.isNotEmpty() }.getOrDefault(false)
    }

    private fun hayConflictoDeAudio(): Boolean {
        val modoOcupado = audioManager.mode != AudioManager.MODE_NORMAL
        return modoOcupado || hayReproduccionExterna() || hayGrabacionExterna()
    }

    private fun pausarPorAudio(motivo: String, minimo: Long = 900) {
        if (controlador.obtenerEstado() == EstadoMic.APAGADO) return
        Log.i(TAG, "Dictado cancelado para liberar el audio: $motivo; mínimo=$minimo")
        controlador.transicionarA(EstadoMic.PREPARANDO, "Pausa por audio ocupado")
    }

    private fun evaluarDisponibilidadDeAudio() {
        if (controlador.obtenerEstado() == EstadoMic.APAGADO) return
        if (hayConflictoDeAudio()) {
            pausarPorAudio("otra aplicación está usando el micrófono o el sonido")
            return
        }
        if (!pausadoPorAudio) return
        val ahora = SystemClock.elapsedRealtime()
        if (ahora < pausaMinimaHasta) return
        if (audioLibreDesde == 0L) {
            audioLibreDesde = ahora
            return
        }
        if (ahora - audioLibreDesde < 1_500) return
        pausadoPorAudio = false
        audioLibreDesde = 0L
        ignorarProximoError = false
        Log.i(TAG, "Audio libre; Jarvis retoma la escucha")
        crearReconocedor()
        reanudarActivacion(300)
    }

    private fun recrearYReanudar(demora: Long = 1_000) {
        escuchando = false
        handler.postDelayed({
            if (controlador.obtenerEstado() == EstadoMic.APAGADO || pausadoPorAudio) return@postDelayed
            crearReconocedor()
            reanudarActivacion(350)
        }, demora)
    }

    private fun comenzarEscucha() {
        if (controlador.obtenerEstado() == EstadoMic.APAGADO || escuchando || pausadoPorAudio) return
        if (hayConflictoDeAudio()) {
            pausarPorAudio("audio ocupado antes de iniciar la escucha")
            return
        }
        val motor = reconocedor ?: run {
            controlador.transicionarA(EstadoMic.ERROR, "Reconocedor no disponible")
            return
        }
        runCatching {
            escuchando = true
            ultimoInicioEscucha = SystemClock.elapsedRealtime()
            Log.i(TAG, "Iniciando escucha; fase=$fase")
            motor.startListening(crearIntentReconocimiento())
            controlador.transicionarA(EstadoMic.ESCUCHANDO, "Comenzando escucha efectiva")
        }.onFailure {
            Log.e(TAG, "Falló el inicio del dictado", it)
            escuchando = false
            controlador.transicionarA(EstadoMic.ERROR, "Fallo al iniciar listening")
        }
    }

    private fun reanudarActivacion(demora: Long = 700, idSesion: Long = controlador.obtenerSessionId()) {
        if (controlador.obtenerEstado() == EstadoMic.APAGADO) return
        fase = Fase.ACTIVACION
        if (pausadoPorAudio) {
            return
        }
        controlador.transicionarA(EstadoMic.PREPARANDO, "Reanudando activación", idSesion)
        handler.removeCallbacks(comenzarEscuchaPendiente)
        handler.postDelayed(comenzarEscuchaPendiente, demora)
    }

    private fun activarEscuchaDeOrden(idSesion: Long = controlador.obtenerSessionId()) {
        if (controlador.obtenerEstado() == EstadoMic.APAGADO || fase == Fase.ORDEN) return
        ignorarProximoError = escuchando
        fase = Fase.ORDEN
        Log.i(TAG, "Frase Atento Jarvis reconocida; esperando orden")
        controlador.transicionarA(EstadoMic.ESCUCHANDO, "Atento Jarvis reconocido", idSesion)
        salidaPropiaHasta = SystemClock.elapsedRealtime() + 1_300
        runCatching {
            ToneGenerator(AudioManager.STREAM_ALARM, 100).apply {
                startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 520)
                handler.postDelayed({ release() }, 650)
            }
        }
        handler.postDelayed({
            ignorarProximoError = false
            comenzarEscucha()
        }, 850)
    }

    private fun procesarResultados(opciones: List<String>, idSesion: Long = controlador.obtenerSessionId()) {
        if (controlador.obtenerEstado() == EstadoMic.APAGADO || pausadoPorAudio) return
        Log.i(TAG, "Resultado del dictado: ${opciones.joinToString(" | ")}")
        controlador.transicionarA(EstadoMic.PROCESANDO, "Procesando resultados del dictado", idSesion)
        val texto = opciones.firstOrNull().orEmpty()
        DiagnosticoJarvis.registrarFrase(texto)

        if (fase == Fase.CONFIRMACION_INFORME) {
            manejarRespuestaConfirmacion(texto)
            return
        }

        if (fase == Fase.PREGUNTA_COBRO) {
            manejarRespuestaCobro(texto)
            return
        }

        JarvisCommandParser.informeTecnicoSolicitado(texto)?.let { informe ->
            iniciarConfirmacionInforme(informe)
            return
        }
        JarvisCommandParser.clienteSolicitado(texto)?.let { cliente ->
            sendBroadcast(
                Intent(ACTION_OPEN_CLIENT)
                    .setPackage(packageName)
                    .putExtra(EXTRA_CLIENT_QUERY, cliente)
            )
            DiagnosticoJarvis.registrarAccion("Abrió el cliente $cliente")
            finalizarDictado()
            return
        }
        JarvisCommandParser.movimientoSolicitado(texto)?.let { movimiento ->
            val actuales = ConfiguracionFinanzasLocal.cargarMovimientos(this).toMutableList()
            actuales.add(
                MovimientoFinanciero(
                    id = (actuales.maxOfOrNull { it.id } ?: 0) + 1,
                    tipo = movimiento.tipo,
                    concepto = movimiento.concepto,
                    importe = movimiento.importe,
                    fecha = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.forLanguageTag("es-AR")).format(java.util.Date())
                )
            )
            ConfiguracionFinanzasLocal.guardarMovimientos(this, actuales)
            DiagnosticoJarvis.registrarAccion("Registró un movimiento financiero")
            sendBroadcast(Intent(ACTION_FINANCES_CHANGED).setPackage(packageName))
            finalizarDictado()
            return
        }
        JarvisCommandParser.presupuestoSolicitado(texto)?.let { solicitud ->
            val actuales = PresupuestosLocal.cargar(this).toMutableList()
            actuales.add(
                Presupuesto(
                    id = (actuales.maxOfOrNull { it.id } ?: 0) + 1,
                    fecha = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.forLanguageTag("es-AR")).format(java.util.Date()),
                    cliente = solicitud.cliente,
                    items = solicitud.concepto.takeIf(String::isNotBlank)?.let { listOf(ItemPresupuesto(it)) }.orEmpty()
                )
            )
            PresupuestosLocal.guardar(this, actuales)
            DiagnosticoJarvis.registrarAccion("Creó un presupuesto")
            sendBroadcast(Intent(ACTION_OPEN_SECTION).setPackage(packageName).putExtra(EXTRA_SECTION, SECTION_BUDGETS))
            finalizarDictado()
            return
        }
        when (JarvisCommandParser.destinoSolicitado(texto)) {
            DestinoVoz.CLIENTES -> {
                sendBroadcast(Intent(ACTION_OPEN_SECTION).setPackage(packageName).putExtra(EXTRA_SECTION, SECTION_CLIENTS))
                DiagnosticoJarvis.registrarAccion("Abrió la lista de clientes")
                finalizarDictado()
                return
            }
            DestinoVoz.EQUIPOS -> {
                sendBroadcast(Intent(ACTION_OPEN_SECTION).setPackage(packageName).putExtra(EXTRA_SECTION, SECTION_EQUIPMENT))
                DiagnosticoJarvis.registrarAccion("Abrió la lista de equipos")
                finalizarDictado()
                return
            }
            DestinoVoz.PROXIMA_TAREA -> {
                sendBroadcast(Intent(ACTION_SHOW_PENDING).setPackage(packageName))
                finalizarDictado()
                return
            }
            DestinoVoz.HISTORIAL -> {
                sendBroadcast(Intent(ACTION_OPEN_SECTION).setPackage(packageName).putExtra(EXTRA_SECTION, SECTION_HISTORY))
                finalizarDictado()
                return
            }
            DestinoVoz.LISTA_COMPRAS -> {
                sendBroadcast(Intent(ACTION_OPEN_SECTION).setPackage(packageName).putExtra(EXTRA_SECTION, SECTION_SHOPPING))
                finalizarDictado()
                return
            }
            else -> Unit
        }
        when (val comando = JarvisCommandParser.interpretar(texto)) {
            JarvisCommand.MostrarPendientes -> {
                DiagnosticoJarvis.registrarAccion("Mostró las tareas pendientes")
                sendBroadcast(Intent(ACTION_SHOW_PENDING).setPackage(packageName))
                finalizarDictado()
                return
            }
            JarvisCommand.ListarPendientes -> {
                DiagnosticoJarvis.registrarAccion("Leyó las tareas pendientes")
                sendBroadcast(Intent(ACTION_SHOW_PENDING).setPackage(packageName))
                hablarYFinalizar(resumenPendientes())
                return
            }
            JarvisCommand.Desactivar -> {
                DiagnosticoJarvis.registrarAccion("Detuvo la escucha de Jarvis")
                finalizarDictado()
                stopSelf()
                return
            }
            JarvisCommand.CerrarAplicacion -> {
                DiagnosticoJarvis.registrarAccion("Cerró Tungsteno Power")
                cerrarAplicacionConDespedida()
                return
            }
            is JarvisCommand.CompletarTarea -> {
                val tareas = AgendaLocal.cargar(this).toMutableList()
                val indice = AccionesTareasVoz.buscarPendiente(tareas, comando.referencia)
                if (indice != null) {
                    tareas[indice] = tareas[indice].copy(completada = true)
                    AgendaLocal.guardar(this, tareas)
                    sendBroadcast(Intent(ACTION_TASKS_CHANGED).setPackage(packageName))
                    DiagnosticoJarvis.registrarAccion("Completó: ${tareas[indice].descripcion}")
                } else {
                    DiagnosticoJarvis.registrarAccion("No encontró la tarea solicitada")
                }
                finalizarDictado()
                return
            }
            else -> Unit
        }
        JarvisCommandParser.interpretarDictadoComoTarea(texto)?.let { tarea ->
            val actuales = AgendaLocal.cargar(this).toMutableList()
            val nuevoId = (actuales.maxOfOrNull { it.id } ?: 0) + 1
            actuales.add(
                Tarea(
                    id = nuevoId,
                    descripcion = tarea.descripcion,
                    hora = tarea.hora,
                    fecha = tarea.fecha,
                    cliente = tarea.cliente,
                    herramientas = PlantillasHerramientas.paraDescripcion(tarea.descripcion)
                )
            )
            AgendaLocal.guardar(this, actuales)
            DiagnosticoJarvis.registrarAccion("Agendó: ${tarea.descripcion}")
            sendBroadcast(Intent(ACTION_TASKS_CHANGED).setPackage(packageName))
        }
        finalizarDictado()
    }

    private fun iniciarConfirmacionInforme(informe: InformeTecnicoVoz) {
        informePendiente = informe
        fase = Fase.CONFIRMACION_INFORME

        val motor = voz
        if (!vozLista || motor == null) {
            registrarInformeTecnico(informe)
            finalizarDictado()
            return
        }

        val totalFormateado = java.text.NumberFormat.getCurrencyInstance(java.util.Locale.forLanguageTag("es-AR")).format(informe.importeCobrado)
        val mensaje = if (informe.cliente == "Cliente Desconocido") {
            "Entendí un informe de ${informe.equipo} por $totalFormateado, pero no capturé el cliente. ¿Es correcto?"
        } else {
            "¿Confirma el informe para ${informe.cliente} por un total de $totalFormateado?"
        }

        controlador.transicionarA(EstadoMic.RESPONDIENDO, "Confirmando informe")
        salidaPropiaHasta = SystemClock.elapsedRealtime() + 10_000L
        motor.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) {
                handler.post { comenzarEscucha() }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                handler.post { registrarInformeTecnico(informe); finalizarDictado() }
            }
        })
        motor.speak(mensaje, TextToSpeech.QUEUE_FLUSH, null, "confirmacion_informe")
    }

    private fun manejarRespuestaConfirmacion(texto: String) {
        val informe = informePendiente ?: return
        val limpio = JarvisCommandParser.normalizar(texto)

        if (limpio in setOf("si", "correcto", "confirmo", "dale", "bueno", "afirmativo", "ok")) {
            if (informe.importeCobrado > 0 && !informe.cobradoConfirmado) {
                preguntarPorCobro(informe)
            } else {
                registrarInformeTecnico(informe)
                hablarYFinalizar("Informe registrado correctamente.")
            }
        } else if (limpio.contains("no") || limpio.contains("error") || limpio.contains("mal")) {
            informePendiente = null
            hablarYFinalizar("Entendido, operación cancelada.")
        } else {
            // Intentar extraer un nuevo cliente si el usuario dijo un nombre
            val nuevoCliente = texto.trim().takeIf { it.length > 3 && !it.contains(" ") || it.split(" ").size <= 3 }
            if (nuevoCliente != null && (informe.cliente == "Cliente Desconocido" || limpio.contains("es para"))) {
                val clienteLimpio = nuevoCliente.replace(Regex("(?i)es para "), "").trim()
                val actualizado = informe.copy(cliente = clienteLimpio)
                iniciarConfirmacionInforme(actualizado)
            } else {
                hablarYFinalizar("No entendí la confirmación. Por favor, intente de nuevo.")
            }
        }
    }

    private fun preguntarPorCobro(informe: InformeTecnicoVoz) {
        informePendiente = informe
        fase = Fase.PREGUNTA_COBRO
        
        val motor = voz
        if (!vozLista || motor == null) {
            registrarInformeTecnico(informe)
            finalizarDictado()
            return
        }
        
        controlador.transicionarA(EstadoMic.RESPONDIENDO, "Preguntando por cobro")
        salidaPropiaHasta = SystemClock.elapsedRealtime() + 10_000L
        motor.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) {
                handler.post {
                    comenzarEscucha()
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                handler.post { registrarInformeTecnico(informe); finalizarDictado() }
            }
        })
        motor.speak("¿Cobraste el trabajo?", TextToSpeech.QUEUE_FLUSH, null, "pregunta_cobro")
    }

    private fun manejarRespuestaCobro(texto: String) {
        val informe = informePendiente ?: return
        val limpio = JarvisCommandParser.normalizar(texto)
        
        when {
            limpio in setOf("si", "me pago", "lo cobre", "afirmativo", "claro") -> {
                registrarInformeTecnico(informe.copy(cobradoConfirmado = true))
                hablarYFinalizar("Excelente, ya registré el ingreso.")
            }
            limpio.contains("entrego") || limpio.contains("pago") || limpio.contains("dio") -> {
                // Posible pago parcial: "me entregó 100000 y en 15 días el resto"
                val importeParcial = Regex("""(\d[\d.]*(?:,\d{1,2})?)""").find(limpio)?.groupValues?.get(1)
                    ?.replace(".", "")?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
                
                if (importeParcial > 0) {
                    val resto = (informe.importeCobrado - importeParcial).coerceAtLeast(0.0)
                    registrarInformeTecnico(informe.copy(importeCobrado = importeParcial, cobradoConfirmado = true))
                    
                    if (resto > 0) {
                        // Agregar tarea pendiente por el resto
                        val actuales = AgendaLocal.cargar(this).toMutableList()
                        val cal = java.util.Calendar.getInstance()
                        cal.add(java.util.Calendar.DAY_OF_YEAR, 15)
                        val fechaFutura = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.forLanguageTag("es-AR")).format(cal.time)

                        actuales.add(Tarea(
                            id = (actuales.maxOfOrNull { it.id } ?: 0) + 1,
                            descripcion = "Cobrar saldo de $resto a ${informe.cliente}",
                            cliente = informe.cliente,
                            hora = "Sin hora",
                            fecha = fechaFutura
                        ))
                        AgendaLocal.guardar(this, actuales)
                        sendBroadcast(Intent(ACTION_TASKS_CHANGED).setPackage(packageName))
                        hablarYFinalizar("Registrado el pago parcial de $importeParcial. Agendé cobrar el resto para más adelante.")
                    } else {
                        hablarYFinalizar("Entendido, pago completo registrado.")
                    }
                } else {
                    registrarInformeTecnico(informe.copy(importeCobrado = 0.0, cobradoConfirmado = false))
                    hablarYFinalizar("Entendido, queda como deuda.")
                }
            }
            else -> {
                registrarInformeTecnico(informe.copy(importeCobrado = 0.0, cobradoConfirmado = false))
                hablarYFinalizar("Entendido, queda pendiente el cobro.")
            }
        }
        informePendiente = null
    }

    private fun registrarInformeTecnico(informe: InformeTecnicoVoz) {
        val clientes = OperacionesLocal.cargarClientes(this).toMutableList()
        val consultaCliente = JarvisCommandParser.normalizar(informe.cliente)
        var indiceCliente = clientes.indexOfFirst {
            val guardado = JarvisCommandParser.normalizar(it.nombre)
            guardado == consultaCliente ||
                (guardado.length >= 4 && consultaCliente.length >= 4 &&
                    (guardado.contains(consultaCliente) || consultaCliente.contains(guardado)))
        }
        val cobroTexto = informe.importeCobrado.takeIf { it > 0.0 }?.let {
            java.text.NumberFormat.getCurrencyInstance(java.util.Locale.forLanguageTag("es-AR")).format(it)
        }
        val nota = buildString {
            append(informe.fecha)
            append(" · Informe técnico: ")
            append(informe.descripcion)
            cobroTexto?.let { append(" · Cobrado: ").append(it) }
        }
        val cliente = if (indiceCliente >= 0) {
            val actual = clientes[indiceCliente]
            val notasActualizadas = if (actual.notas.contains(nota, ignoreCase = true)) {
                actual.notas
            } else listOf(actual.notas.trim(), nota).filter(String::isNotBlank).joinToString("\n")
            actual.copy(notas = notasActualizadas).also { clientes[indiceCliente] = it }
        } else {
            Cliente(
                id = (clientes.maxOfOrNull { it.id } ?: 0) + 1,
                nombre = informe.cliente,
                notas = nota
            ).also {
                clientes.add(it)
                indiceCliente = clientes.lastIndex
            }
        }
        OperacionesLocal.guardarClientes(this, clientes)

        val equipos = OperacionesLocal.cargarEquipos(this).toMutableList()
        val consultaEquipo = JarvisCommandParser.normalizar(informe.equipo)
        val indiceEquipo = equipos.indexOfFirst {
            val nombre = JarvisCommandParser.normalizar(it.nombre)
            it.cliente.equals(cliente.nombre, ignoreCase = true) &&
                (nombre == consultaEquipo || nombre.contains(consultaEquipo) || consultaEquipo.contains(nombre))
        }
        val equipo = if (indiceEquipo >= 0) {
            val actual = equipos[indiceEquipo]
            val actualizado = if (actual.refrigerante.isBlank() && informe.datosTecnicos.refrigerante.isNotBlank()) {
                actual.copy(refrigerante = informe.datosTecnicos.refrigerante)
            } else actual
            equipos[indiceEquipo] = actualizado
            actualizado
        } else {
            Equipo(
                id = (equipos.maxOfOrNull { it.id } ?: 0) + 1,
                nombre = informe.equipo,
                cliente = cliente.nombre,
                refrigerante = informe.datosTecnicos.refrigerante
            ).also(equipos::add)
        }
        OperacionesLocal.guardarEquipos(this, equipos)

        val tareas = AgendaLocal.cargar(this).toMutableList()
        val yaRegistrado = tareas.any {
            it.completada && it.fecha == informe.fecha &&
                it.cliente.equals(cliente.nombre, true) &&
                it.equipo.equals(equipo.nombre, true) &&
                JarvisCommandParser.normalizar(it.descripcion) == JarvisCommandParser.normalizar(informe.descripcion)
        }
        if (!yaRegistrado) {
            val datos = informe.datosTecnicos
            tareas.add(
                Tarea(
                    id = (tareas.maxOfOrNull { it.id } ?: 0) + 1,
                    descripcion = informe.descripcion,
                    hora = "Sin hora",
                    cliente = cliente.nombre,
                    equipo = equipo.nombre,
                    completada = true,
                    fecha = informe.fecha,
                    herramientas = PlantillasHerramientas.paraDescripcion(informe.descripcion),
                    presionAlta = datos.presionAlta,
                    presionBaja = datos.presionBaja,
                    refrigerante = datos.refrigerante,
                    cargaRefrigeranteKg = datos.cargaRefrigeranteKg,
                    repuestos = datos.repuestos,
                    manoDeObra = datos.manoDeObra,
                    materiales = datos.materiales,
                    total = informe.importeCobrado.takeIf { it > 0.0 } ?: datos.total
                )
            )
            AgendaLocal.guardar(this, tareas)
        }

        if (informe.importeCobrado > 0.0) {
            val movimientos = ConfiguracionFinanzasLocal.cargarMovimientos(this).toMutableList()
            val concepto = "Trabajo técnico: ${cliente.nombre} · ${equipo.nombre}"
            val movimientoDuplicado = movimientos.any {
                it.tipo == TipoMovimientoFinanciero.INGRESO &&
                    it.fecha == informe.fecha && it.importe == informe.importeCobrado &&
                    it.concepto.equals(concepto, ignoreCase = true)
            }
            if (!movimientoDuplicado) {
                movimientos.add(
                    MovimientoFinanciero(
                        id = (movimientos.maxOfOrNull { it.id } ?: 0) + 1,
                        tipo = TipoMovimientoFinanciero.INGRESO,
                        concepto = concepto,
                        importe = informe.importeCobrado,
                        fecha = informe.fecha
                    )
                )
                ConfiguracionFinanzasLocal.guardarMovimientos(this, movimientos)
            }
        }

        DiagnosticoJarvis.registrarAccion("Guardó informe técnico de ${cliente.nombre} en ${equipo.nombre}")
        sendBroadcast(Intent(ACTION_OPERATIONS_CHANGED).setPackage(packageName))
        sendBroadcast(Intent(ACTION_TASKS_CHANGED).setPackage(packageName))
        sendBroadcast(Intent(ACTION_FINANCES_CHANGED).setPackage(packageName))
    }

    override fun onReadyForSpeech(params: Bundle?) {
        escuchando = true
        Log.i(TAG, "Micrófono listo; fase=$fase")
    }
    override fun onBeginningOfSpeech() = Unit
    override fun onRmsChanged(rmsdB: Float) = Unit
    override fun onBufferReceived(buffer: ByteArray?) = Unit
    override fun onEndOfSpeech() { escuchando = false }

    override fun onError(error: Int) {
        escuchando = false
        Log.w(TAG, "Error de reconocimiento=$error fase=$fase ignorar=$ignorarProximoError")
        if (ignorarProximoError) {
            DiagnosticoBeta.registrarEvento("voz_error_ignorado", mapOf("codigo" to error, "fase" to fase.name))
            ignorarProximoError = false
            return
        }
        
        DiagnosticoBeta.registrarError("voz_error_reconocimiento", datos = mapOf("codigo" to error, "fase" to fase.name))
        if (controlador.obtenerEstado() == EstadoMic.APAGADO) return
        controlador.transicionarA(EstadoMic.ERROR, "Error de reconocimiento: $error")
    }

    override fun onResults(results: Bundle?) {
        escuchando = false
        if (pausadoPorAudio) return
        val idSesionActual = controlador.obtenerSessionId()
        val opciones = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
        if (fase == Fase.ACTIVACION) {
            if (opciones.any(JarvisCommandParser::contieneActivacion)) activarEscuchaDeOrden(idSesionActual)
            else reanudarActivacion(250, idSesionActual)
            return
        }
        procesarResultados(opciones, idSesionActual)
    }

    override fun onPartialResults(partialResults: Bundle?) {
        if (fase != Fase.ACTIVACION || pausadoPorAudio) return
        val opciones = partialResults
            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            .orEmpty()
        if (opciones.any(JarvisCommandParser::contieneActivacion)) activarEscuchaDeOrden()
    }

    override fun onEvent(eventType: Int, params: Bundle?) = Unit

    override fun onTaskRemoved(rootIntent: Intent?) {
        SesionAplicacion.guardarAutenticada(applicationContext, false)
        detenerServicioCompleto()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        DiagnosticoBeta.registrarEvento("servicio_voz_destruido")
        pausadoPorAudio = false
        guardarActivo(false)
        runCatching { locationManager.removeUpdates(this) }
        handler.removeCallbacksAndMessages(null)
        controlador.forzarApagado("Destrucción del servicio")
        reconocedor?.destroy()
        reconocedor = null
        voz?.stop()
        voz?.shutdown()
        voz = null
        super.onDestroy()
    }
}
