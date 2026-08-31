package com.tungstenopower.app

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.content.Intent
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID

internal enum class AppScreen(val label: String) {
    INICIO("INICIO"),
    CLIENTES("CLIENTES"),
    EQUIPOS("EQUIPOS"),
    FACTURACION("FACTURACIÓN"),
    HISTORIAL("HISTORIAL")
}

internal data class MasterUiState(
    val currentScreen: AppScreen = AppScreen.INICIO,
    val isRecording: Boolean = false,
    val lastCommand: String = "TOCÁ EL LOGO Y DICTÁ",
    val expensesToday: String = "$ 0,00",
    val incomeToday: String = "$ 0,00",
    val feedbackMessage: String? = null,
    
    // Datos Compatibles con Jarvis
    val tareas: List<Tarea> = emptyList(),
    val clientes: List<Cliente> = emptyList(),
    val equipos: List<Equipo> = emptyList(),
    val facturas: List<Factura> = emptyList(),
    val movimientos: List<MovimientoFinanciero> = emptyList(),
    val pagos: List<PagoProgramado> = emptyList(),
    val nombresModulos: NombresModulos = NombresModulos(),
    val allContacts: List<ContactItem> = emptyList()
)

internal class MainViewModel(application: Application) : AndroidViewModel(application), LocationListener, TextToSpeech.OnInitListener {

    private val _uiState = MutableStateFlow(MasterUiState())
    val uiState: StateFlow<MasterUiState> = _uiState.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private val database = AppDatabase.getInstance(application)
    private val jarvisDao = database.jarvisDao()
    private val expenseDao = database.expenseDao()
    private val taskDao = database.taskDao()
    private val contactsRepo = PhoneContactsRepository(application)
    private val locationManager = application.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    private val currencyFormatter = NumberFormat.getCurrencyInstance(Locale("es", "AR"))

    init {
        viewModelScope.launch {
            try {
                textToSpeech = TextToSpeech(application, this@MainViewModel)
                initSpeechRecognizer(application.applicationContext)
                observeDatabaseFlows()
                initLocationUpdates()
            } catch (e: Exception) {}
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val locale = Locale("es", "AR")
            textToSpeech?.language = locale
            textToSpeech?.setPitch(1.0f)
            textToSpeech?.setSpeechRate(1.05f)
        }
    }

    private fun speakNatural(text: String) {
        textToSpeech?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "TTS_ID")
    }

    private fun observeDatabaseFlows() {
        val startOfDay = getStartOfDayTimestamp()

        viewModelScope.launch {
            expenseDao.getTodayTotalExpensesFlow(startOfDay).collect { total ->
                _uiState.update { it.copy(expensesToday = currencyFormatter.format(total ?: 0.0)) }
            }
        }
        viewModelScope.launch {
            expenseDao.getTodayTotalIncomeFlow(startOfDay).collect { total ->
                _uiState.update { it.copy(incomeToday = currencyFormatter.format(total ?: 0.0)) }
            }
        }

        // Tareas
        viewModelScope.launch {
            taskDao.getAllTasksFlow().collect { entities ->
                _uiState.update { it.copy(tareas = entities.map { it.toTarea() }) }
            }
        }

        // Clientes
        viewModelScope.launch {
            jarvisDao.getAllClientes().collect { entities ->
                _uiState.update { it.copy(clientes = entities.map { it.toCliente() }) }
            }
        }

        // Equipos
        viewModelScope.launch {
            jarvisDao.getAllEquipos().collect { entities ->
                _uiState.update { it.copy(equipos = entities.map { it.toEquipo() }) }
            }
        }

        // Facturas
        viewModelScope.launch {
            jarvisDao.getAllFacturas().collect { entities ->
                _uiState.update { it.copy(facturas = entities.map { it.toFactura() }) }
            }
        }

        // Movimientos
        viewModelScope.launch {
            jarvisDao.getAllMovimientos().collect { entities ->
                _uiState.update { it.copy(movimientos = entities.map { it.toMovimiento() }) }
            }
        }

        // Pagos
        viewModelScope.launch {
            jarvisDao.getAllPagos().collect { entities ->
                _uiState.update { it.copy(pagos = entities.map { it.toPago() }) }
            }
        }
    }

    // --- Funciones del Motor Spark vinculadas a la UI Jarvis ---

    fun startListening(context: Context) {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-AR")
        }
        speechRecognizer?.startListening(intent)
        _uiState.update { it.copy(isRecording = true, lastCommand = "Escuchando...") }
    }

    private fun processSpokenCommand(text: String) {
        _uiState.update { it.copy(lastCommand = "\"$text\"") }

        viewModelScope.launch {
            val resultado = SmartVoiceDispatcher.procesar(text)
            val fechaActual = java.text.SimpleDateFormat("dd/MM/yyyy • HH:mm 'hs'", java.util.Locale("es", "AR")).format(java.util.Date())

            when (resultado.tipo) {
                TipoComandoVoz.INGRESO_TRABAJO -> {
                    val montoTotal = resultado.monto
                    var clienteNombre = resultado.cliente ?: "Cliente Taller"
                    var mensajeSugerencia = ""

                    // 1. Búsqueda Inteligente de Cliente (Fuzzy Search por palabras)
                    if (resultado.cliente != null) {
                        val busquedaLimpia = resultado.cliente.lowercase()
                        val palabrasBusqueda = busquedaLimpia.split(" ").filter { it.length > 2 }
                        
                        // Unificar lista de candidatos (DB + Contactos)
                        val candidatos = (_uiState.value.clientes.map { it.nombre to "DB" } + 
                                         _uiState.value.allContacts.map { it.name to "Contact" })
                        
                        // Buscar el que tenga más coincidencia de palabras
                        val mejorCoincidencia = candidatos.map { (nombre, origen) ->
                            val nombreLow = nombre.lowercase()
                            val coincidencias = palabrasBusqueda.count { nombreLow.contains(it) }
                            Triple(nombre, origen, coincidencias)
                        }.filter { it.third > 0 }
                         .maxByOrNull { it.third }

                        if (mejorCoincidencia != null && mejorCoincidencia.third >= (palabrasBusqueda.size.coerceAtMost(1))) {
                            if (mejorCoincidencia.first.lowercase() != busquedaLimpia) {
                                mensajeSugerencia = "Entendí $clienteNombre, pero lo agendé para ${mejorCoincidencia.first}. "
                            }
                            clienteNombre = mejorCoincidencia.first
                        } else {
                            // Si no hay coincidencia, crear nuevo cliente
                            jarvisDao.insertCliente(
                                ClienteEntity(
                                    id = UUID.randomUUID().toString(),
                                    nombre = clienteNombre,
                                    direccion = "La Carlota",
                                    notas = "Registrado por voz"
                                )
                            )
                        }
                    }

                    // 2. Guardar en Movimientos de Jarvis
                    jarvisDao.insertMovimiento(
                        MovimientoEntity(
                            tipo = TipoMovimientoFinanciero.INGRESO.name,
                            concepto = "${resultado.concepto} ($clienteNombre)",
                            importe = montoTotal,
                            fecha = fechaActual
                        )
                    )

                    // 3. Guardar en Facturación/Cobros
                    jarvisDao.insertFactura(
                        FacturaEntity(
                            cliente = clienteNombre,
                            concepto = resultado.concepto,
                            importe = montoTotal,
                            vencimiento = fechaActual,
                            cobrada = true,
                            entregado = montoTotal
                        )
                    )

                    // 4. Sumar a totales del día
                    expenseDao.insertExpense(
                        ExpenseEntity(
                            amount = montoTotal,
                            concept = "${resultado.concepto} - $clienteNombre",
                            category = "Ingreso Taller",
                            rawVoiceText = text,
                            isIncome = true
                        )
                    )

                    val mensajeVoz = if (resultado.montoMateriales > 0 && resultado.montoManoObra > 0) {
                        "${mensajeSugerencia}Registrado trabajo para $clienteNombre: ${resultado.montoMateriales.toInt()} pesos de materiales y ${resultado.montoManoObra.toInt()} de mano de obra. Total ${montoTotal.toInt()} pesos."
                    } else {
                        "${mensajeSugerencia}Registrado trabajo para $clienteNombre por un total de ${montoTotal.toInt()} pesos."
                    }

                    _uiState.update { it.copy(feedbackMessage = mensajeVoz) }
                    speakNatural(mensajeVoz)
                }

                TipoComandoVoz.GASTO -> {
                    jarvisDao.insertMovimiento(
                        MovimientoEntity(
                            tipo = TipoMovimientoFinanciero.SALIDA.name,
                            concepto = resultado.concepto,
                            importe = resultado.monto,
                            fecha = fechaActual
                        )
                    )
                    expenseDao.insertExpense(
                        ExpenseEntity(
                            amount = resultado.monto,
                            concept = resultado.concepto,
                            category = resultado.categoria,
                            rawVoiceText = text,
                            isIncome = false
                        )
                    )
                    val mensajeVoz = "Gasto registrado de ${resultado.monto.toInt()} pesos en ${resultado.categoria}."
                    _uiState.update { it.copy(feedbackMessage = mensajeVoz) }
                    speakNatural(mensajeVoz)
                }

                TipoComandoVoz.PRESUPUESTO -> {
                    jarvisDao.insertFactura(
                        FacturaEntity(
                            cliente = resultado.cliente ?: "Presupuesto",
                            concepto = resultado.concepto,
                            importe = resultado.monto,
                            vencimiento = fechaActual,
                            cobrada = false,
                            entregado = 0.0
                        )
                    )
                    val mensajeVoz = "Presupuesto guardado por ${resultado.monto.toInt()} pesos."
                    _uiState.update { it.copy(feedbackMessage = mensajeVoz) }
                    speakNatural(mensajeVoz)
                }

                TipoComandoVoz.TAREA_PENDIENTE -> {
                    taskDao.insertTask(
                        TaskEntity(
                            title = resultado.concepto,
                            isCompleted = false,
                            createdAt = System.currentTimeMillis()
                        )
                    )
                    val mensajeVoz = "Tarea agendada: ${resultado.concepto}."
                    _uiState.update { it.copy(feedbackMessage = mensajeVoz) }
                    speakNatural(mensajeVoz)
                }
            }
        }
    }

    fun guardarCliente(cliente: Cliente) = viewModelScope.launch { jarvisDao.insertCliente(cliente.toEntity()) }
    fun eliminarCliente(id: Int) = viewModelScope.launch { jarvisDao.deleteCliente(id.toString()) }
    fun guardarEquipo(equipo: Equipo) = viewModelScope.launch { jarvisDao.insertEquipo(equipo.toEntity()) }
    fun eliminarEquipo(id: Int) = viewModelScope.launch { jarvisDao.deleteEquipo(id.toString()) }
    fun guardarFactura(factura: Factura) = viewModelScope.launch { jarvisDao.insertFactura(factura.toEntity()) }
    fun eliminarFactura(id: Int) = viewModelScope.launch { jarvisDao.deleteFactura(id.toString()) }
    fun agregarMovimiento(tipo: TipoMovimientoFinanciero, concepto: String, importe: Double, fecha: String) = 
        viewModelScope.launch { jarvisDao.insertMovimiento(MovimientoEntity(tipo = tipo.name, concepto = concepto, importe = importe, fecha = fecha)) }
    fun eliminarMovimiento(id: Int) = viewModelScope.launch { jarvisDao.deleteMovimiento(id.toString()) }
    fun crearTarea(desc: String, fecha: String, hora: String) = 
        viewModelScope.launch { taskDao.insertTask(TaskEntity(title = desc, isCompleted = false)) }
    fun completarTarea(id: String) = viewModelScope.launch { taskDao.updateTaskStatus(id, true) }

    // --- Helpers y Mappers ---

    private fun initSpeechRecognizer(context: Context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(p: Bundle?) { _uiState.update { it.copy(isRecording = true) } }
                    override fun onEndOfSpeech() { _uiState.update { it.copy(isRecording = false) } }
                    override fun onError(e: Int) { _uiState.update { it.copy(isRecording = false) } }
                    override fun onResults(r: Bundle?) {
                        val matches = r?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        if (!matches.isNullOrEmpty()) processSpokenCommand(matches[0])
                    }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun initLocationUpdates() {
        try {
            locationManager.requestLocationUpdates(LocationManager.PASSIVE_PROVIDER, 5000L, 5f, this)
        } catch (e: Exception) {}
    }
    override fun onLocationChanged(l: Location) {}
    override fun onCleared() { super.onCleared(); textToSpeech?.shutdown(); speechRecognizer?.destroy() }

    private fun getStartOfDayTimestamp(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun TaskEntity.toTarea() = Tarea(id.hashCode(), title, "", completada = isCompleted, fecha = "", herramientas = emptyList(), realId = id)
    private fun ClienteEntity.toCliente() = Cliente(id.hashCode(), nombre, telefono, direccion, notas, empresa, cuitDni, condicionFiscal)
    private fun EquipoEntity.toEquipo() = Equipo(id.hashCode(), nombre, cliente, marcaModelo, serie, estado, refrigerante, ubicacion, fechaInstalacion)
    private fun FacturaEntity.toFactura() = Factura(id.hashCode(), cliente, concepto, importe, vencimiento, cobrada, entregado)
    private fun MovimientoEntity.toMovimiento() = MovimientoFinanciero(id.hashCode(), TipoMovimientoFinanciero.valueOf(tipo), concepto, importe, fecha, 0, 0, periodo, realId = id)
    private fun PagoProgramadoEntity.toPago() = PagoProgramado(id.hashCode(), nombre, importe, diaVencimiento, periodoPagado)

    private fun Cliente.toEntity() = ClienteEntity(id.toString(), nombre, telefono, direccion, notas, empresa, cuitDni, condicionFiscal)
    private fun Equipo.toEntity() = EquipoEntity(id.toString(), nombre, cliente, marcaModelo, serie, estado, refrigerante, ubicacion, fechaInstalacion)
    private fun Factura.toEntity() = FacturaEntity(id.toString(), cliente, concepto, importe, vencimiento, cobrada, entregado)
}
