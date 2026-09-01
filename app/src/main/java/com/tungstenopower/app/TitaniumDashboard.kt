package com.tungstenopower.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.ContactsContract
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Checkbox
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.text.NumberFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.sin

private val TitanioFondo = Color(0xFF030A12)
private val TitanioPanel = Color(0xFF0A1725)
private val TitanioAzul = Color(0xFF13BFF2)
private val TitanioAzulProfundo = Color(0xFF0874B8)
private val TitanioRojo = Color(0xFFE51731)
private val TitanioTexto = Color(0xFFEAF7FF)
private val TitanioTextoSecundario = Color(0xFF7F99AD)

@Composable
private fun coloresCampoTitanio() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = TitanioTexto,
    unfocusedTextColor = TitanioTexto,
    focusedContainerColor = Color(0xFF0D1C2A),
    unfocusedContainerColor = Color(0xFF0D1C2A),
    cursorColor = TitanioAzul,
    focusedBorderColor = TitanioAzul,
    unfocusedBorderColor = Color(0xFF557086),
    focusedLabelColor = TitanioAzul,
    unfocusedLabelColor = Color(0xFFB9CDDB),
    focusedPlaceholderColor = TitanioTextoSecundario,
    unfocusedPlaceholderColor = TitanioTextoSecundario
)

internal enum class ModuloTitanio {
    CLIENTES, EQUIPOS, FACTURACION, HISTORIAL
}

private enum class SeccionTitanio {
    INICIO, CLIENTES, EQUIPOS, FACTURACION, HISTORIAL
}

data class TareaPendienteVista(
    val id: Int,
    val descripcion: String,
    val hora: String,
    val fecha: String = "",
    val herramientas: List<String> = emptyList(),
    val herramientasMarcadas: List<String> = emptyList()
)

internal data class TrabajoVista(
    val id: Int,
    val descripcion: String,
    val hora: String,
    val cliente: String,
    val equipo: String,
    val completada: Boolean,
    val fecha: String = "",
    val datosTecnicos: DatosTecnicosTrabajo = DatosTecnicosTrabajo()
)

@Composable
internal fun TungstenoDashboardNuevo(
    pendientes: Int,
    tareasPendientes: List<TareaPendienteVista>,
    trabajos: List<TrabajoVista>,
    clientes: List<Cliente>,
    clientesUnificados: List<ClienteUnificado> = emptyList(),
    clientSearchQuery: String = "",
    onClientSearchQueryChange: (String) -> Unit = {},
    equipos: List<Equipo>,
    facturas: List<Factura>,
    nombresModulos: NombresModulos,
    movimientos: List<MovimientoFinanciero>,
    pagosProgramados: List<PagoProgramado>,
    jarvisActivo: Boolean,
    estadoJarvis: String,
    modoConduccionActivo: Boolean,
    solicitudPendientes: Int,
    solicitudClienteVoz: String?,
    onConsumirSolicitudClienteVoz: () -> Unit,
    solicitudSeccionVoz: String?,
    onConsumirSolicitudSeccionVoz: () -> Unit,
    onVoz: () -> Unit,
    onGuardarNombres: (NombresModulos) -> Unit,
    onAgregarMovimiento: (TipoMovimientoFinanciero, String, Double, String) -> Unit,
    onEliminarMovimiento: (Int) -> Unit,
    onGuardarPagoProgramado: (PagoProgramado) -> Unit,
    onEliminarPagoProgramado: (Int) -> Unit,
    onCambiarPagoProgramado: (Int, String, Boolean) -> Unit,
    onCrearTarea: (String, String, String) -> Unit,
    onAlternarHerramienta: (Int, String) -> Unit,
    onCrearTrabajoEquipo: (TrabajoTecnicoNuevo) -> Unit,
    onCompletarTarea: (Int) -> Unit,
    onEditarTarea: (Int, String, String, String) -> Unit,
    onReabrirTarea: (Int) -> Unit,
    onGuardarCliente: (Cliente) -> Unit,
    onEliminarCliente: (Int) -> Unit,
    onGuardarEquipo: (Equipo) -> Unit,
    onEliminarEquipo: (Int) -> Unit,
    onGuardarFactura: (Factura) -> Unit,
    onEliminarFactura: (Int) -> Unit,
    onCambiarCobro: (Int, Boolean) -> Unit,
    onVerDiagnostico: () -> Unit
) {
    var mostrarPendientes by remember { mutableStateOf(false) }
    var editarTareaPendienteId by remember { mutableStateOf<Int?>(null) }
    var mostrarEditorNombres by remember { mutableStateOf(false) }
    var panelFinanciero by remember { mutableStateOf<TipoMovimientoFinanciero?>(null) }
    var seccionActual by remember { mutableStateOf(SeccionTitanio.INICIO) }
    var clienteDetalleId by remember { mutableStateOf<Int?>(null) }
    var equipoDetalleId by remember { mutableStateOf<Int?>(null) }
    var abrirHistorialPresupuestos by remember { mutableStateOf(false) }
    var abrirPresupuestosDirecto by remember { mutableStateOf(false) }
    var mostrarListaCompras by remember { mutableStateOf(false) }
    var mostrarDiagnostico by remember { mutableStateOf(false) }
    BackHandler(enabled = true) {
        if (equipoDetalleId != null) equipoDetalleId = null
        else if (clienteDetalleId != null) clienteDetalleId = null
        else if (seccionActual != SeccionTitanio.INICIO) {
            seccionActual = SeccionTitanio.INICIO
        }
    }
    LaunchedEffect(solicitudPendientes) {
        if (solicitudPendientes > 0) mostrarPendientes = true
    }
    LaunchedEffect(solicitudClienteVoz, clientes) {
        val consulta = solicitudClienteVoz ?: return@LaunchedEffect
        val normalizada = JarvisCommandParser.normalizar(consulta)
        clientes.firstOrNull {
            val nombre = JarvisCommandParser.normalizar(it.nombre)
            nombre == normalizada || nombre.contains(normalizada) || normalizada.contains(nombre)
        }?.let {
            seccionActual = SeccionTitanio.CLIENTES
            clienteDetalleId = it.id
            equipoDetalleId = null
        }
        onConsumirSolicitudClienteVoz()
    }
    LaunchedEffect(solicitudSeccionVoz) {
        when (solicitudSeccionVoz) {
            JarvisVoiceService.SECTION_BUDGETS -> {
                abrirPresupuestosDirecto = true
                abrirHistorialPresupuestos = false
                seccionActual = SeccionTitanio.FACTURACION
            }
            JarvisVoiceService.SECTION_HISTORY -> seccionActual = SeccionTitanio.HISTORIAL
            JarvisVoiceService.SECTION_CLIENTS -> {
                clienteDetalleId = null
                equipoDetalleId = null
                seccionActual = SeccionTitanio.CLIENTES
            }
            JarvisVoiceService.SECTION_EQUIPMENT -> {
                equipoDetalleId = null
                seccionActual = SeccionTitanio.EQUIPOS
            }
            JarvisVoiceService.SECTION_SHOPPING -> {
                seccionActual = SeccionTitanio.INICIO
                mostrarListaCompras = true
            }
        }
        if (solicitudSeccionVoz != null) onConsumirSolicitudSeccionVoz()
    }
    val escuchando = estadoJarvis == JarvisVoiceService.STATE_LISTENING
    val procesando = estadoJarvis == JarvisVoiceService.STATE_PROCESSING
    val pausadoPorAudio = estadoJarvis == JarvisVoiceService.STATE_AUDIO_PAUSED
    var ahora by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            ahora = System.currentTimeMillis()
            delay(1_000)
        }
    }
    val hora = remember(ahora) {
        SimpleDateFormat("HH:mm", Locale.forLanguageTag("es-AR")).format(Date(ahora))
    }
    val fecha = remember(ahora) {
        SimpleDateFormat("EEEE d 'de' MMMM", Locale.forLanguageTag("es-AR"))
            .format(Date(ahora))
            .replaceFirstChar { it.uppercase() }
    }

    Scaffold(
        containerColor = TitanioFondo,
        bottomBar = {
            BarraInferiorTitanio(
                seleccion = seccionActual,
                nombresModulos = nombresModulos,
                onSeleccionar = { seccionActual = it }
            )
        }
    ) { insets ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(insets)
        ) {
            FondoTecnicoTitanio()
            if (seccionActual == SeccionTitanio.INICIO) LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    CabeceraTitanio(
                        hora = hora,
                        fecha = fecha,
                        pendientes = pendientes,
                        onPendientes = {
                            editarTareaPendienteId = null
                            mostrarPendientes = true
                        }
                    )
                }
                item {
                    Column {
                        Text(
                            "TUNGSTENO POWER · BETA",
                            color = TitanioAzul,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 2.4.sp
                        )
                        Text(
                            "Centro de operaciones",
                            color = TitanioTexto,
                            fontSize = 27.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            "Administración técnica inteligente",
                            color = TitanioTextoSecundario,
                            fontSize = 12.sp
                        )
                        Text(
                            "DIAGNÓSTICO LOCAL ACTIVO",
                            color = Color(0xFF42E8B1),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        TextButton(
                            onClick = { mostrarEditorNombres = true },
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)
                        ) {
                            Text(
                                "EDITAR NOMBRES DE BOTONES",
                                color = TitanioAzul,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.sp
                            )
                        }
                    }
                }
                item {
                    NucleoModulosTitanio(
                        nombresModulos = nombresModulos,
                        proximaTarea = tareasPendientes.minWithOrNull(
                            compareBy<TareaPendienteVista> { tarea ->
                                runCatching {
                                    SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).apply { isLenient = false }
                                        .parse(tarea.fecha)?.time
                                }.getOrNull() ?: Long.MAX_VALUE
                            }.thenBy { it.id }
                        ),
                        jarvisActivo = jarvisActivo,
                        escuchando = escuchando,
                        procesando = procesando,
                        pausadoPorAudio = pausadoPorAudio,
                        onModulo = { modulo ->
                            abrirHistorialPresupuestos = false
                            abrirPresupuestosDirecto = false
                            seccionActual = when (modulo) {
                                ModuloTitanio.CLIENTES -> SeccionTitanio.CLIENTES
                                ModuloTitanio.EQUIPOS -> SeccionTitanio.EQUIPOS
                                ModuloTitanio.FACTURACION -> SeccionTitanio.FACTURACION
                                ModuloTitanio.HISTORIAL -> SeccionTitanio.HISTORIAL
                            }
                        },
                        onProximaTarea = { tarea ->
                            editarTareaPendienteId = tarea?.id
                            mostrarPendientes = true
                        },
                        onFinanzas = { panelFinanciero = it },
                        onVoz = onVoz
                    )
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { mostrarListaCompras = true }) {
                            Text(
                                "LISTA DE COMPRAS",
                                color = TitanioAzul.copy(.78f),
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = .5.sp
                            )
                        }
                        TextButton(onClick = {
                            abrirHistorialPresupuestos = true
                            seccionActual = SeccionTitanio.FACTURACION
                        }) {
                            Text(
                                "HISTORIAL DE PRESUPUESTOS",
                                color = TitanioTextoSecundario.copy(.72f),
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = .5.sp
                            )
                        }
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { mostrarDiagnostico = true }) {
                            Text(
                                "ESTADO DE JARVIS",
                                color = TitanioAzul,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            if (modoConduccionActivo) "● MODO CONDUCCIÓN AUTOMÁTICO" else "○ MODO CONDUCCIÓN SIN PERMISO",
                            color = if (modoConduccionActivo) Color(0xFF42E8B1) else TitanioTextoSecundario,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.End
                        )
                    }
                }
                if (jarvisActivo) {
                    item { GuiaJarvisTitanio() }
                }
                item { Spacer(Modifier.height(4.dp)) }
            }
            if (seccionActual == SeccionTitanio.INICIO && mostrarPendientes) {
                ListaPendientesTitanio(
                    tareas = tareasPendientes,
                    editarInicialmenteId = editarTareaPendienteId,
                    onCerrar = {
                        mostrarPendientes = false
                        editarTareaPendienteId = null
                    },
                    onCrear = onCrearTarea,
                    onCompletar = onCompletarTarea,
                    onAlternarHerramienta = onAlternarHerramienta
                )
            }
            if (seccionActual != SeccionTitanio.INICIO) {
                when (seccionActual) {
                    SeccionTitanio.CLIENTES -> PantallaClientesTitanio(
                        clientes = clientes,
                        clientesUnificados = clientesUnificados,
                        filtro = clientSearchQuery,
                        onFiltroChange = onClientSearchQueryChange,
                        equipos = equipos,
                        trabajos = trabajos,
                        facturas = facturas,
                        movimientos = movimientos,
                        clienteDetalleId = clienteDetalleId,
                        equipoDetalleId = equipoDetalleId,
                        onSeleccionarCliente = { clienteDetalleId = it; equipoDetalleId = null },
                        onSeleccionarEquipo = { equipoDetalleId = it },
                        onVolverDetalle = {
                            if (equipoDetalleId != null) equipoDetalleId = null
                            else clienteDetalleId = null
                        },
                        onVolver = { seccionActual = SeccionTitanio.INICIO },
                        onGuardar = onGuardarCliente,
                        onEliminar = onEliminarCliente,
                        onGuardarEquipo = onGuardarEquipo,
                        onGuardarFactura = onGuardarFactura,
                        onCrearTrabajoEquipo = onCrearTrabajoEquipo
                    )
                    SeccionTitanio.EQUIPOS -> PantallaEquiposTitanio(
                        equipos = equipos,
                        clientes = clientes,
                        onVolver = { seccionActual = SeccionTitanio.INICIO },
                        onGuardar = onGuardarEquipo,
                        onEliminar = onEliminarEquipo
                    )
                    SeccionTitanio.FACTURACION -> PantallaFacturacionTitanio(
                        facturas = facturas,
                        clientes = clientes,
                        abrirHistorialPresupuestos = abrirHistorialPresupuestos,
                        abrirPresupuestosDirecto = abrirPresupuestosDirecto,
                        onVolver = { seccionActual = SeccionTitanio.INICIO },
                        onGuardar = onGuardarFactura,
                        onEliminar = onEliminarFactura,
                        onCambiarCobro = onCambiarCobro
                    )
                    SeccionTitanio.HISTORIAL -> PantallaHistorialTitanio(
                        trabajos = trabajos,
                        facturas = facturas,
                        onVolver = { seccionActual = SeccionTitanio.INICIO },
                        onReabrir = onReabrirTarea
                    )
                    SeccionTitanio.INICIO -> Unit
                }
            }
        }
    }
    if (mostrarDiagnostico) {
        EstadoJarvisDialog(
            jarvisActivo = jarvisActivo,
            modoConduccionActivo = modoConduccionActivo,
            estadoServicio = estadoJarvis,
            onCerrar = { mostrarDiagnostico = false }
        )
    }
    if (mostrarEditorNombres) {
        EditorNombresModulosTitanio(
            actuales = nombresModulos,
            onCerrar = { mostrarEditorNombres = false },
            onGuardar = {
                onGuardarNombres(it)
                mostrarEditorNombres = false
            },
            onVerDiagnostico = onVerDiagnostico
        )
    }
    panelFinanciero?.let { tipoInicial ->
        PanelFinancieroTitanio(
            tipoInicial = tipoInicial,
            movimientos = movimientos,
            pagos = pagosProgramados,
            onCerrar = { panelFinanciero = null },
            onAgregarMovimiento = onAgregarMovimiento,
            onEliminarMovimiento = onEliminarMovimiento,
            onGuardarPago = onGuardarPagoProgramado,
            onEliminarPago = onEliminarPagoProgramado,
            onCambiarPago = onCambiarPagoProgramado
        )
    }
    if (mostrarListaCompras) {
        ListaComprasTitanio(onCerrar = { mostrarListaCompras = false })
    }
}

@Composable
private fun ListaComprasTitanio(onCerrar: () -> Unit) {
    val context = LocalContext.current
    var itemsCompra by remember { mutableStateOf(ListaComprasLocal.cargar(context)) }
    var cantidad by remember { mutableStateOf("1") }
    var descripcion by remember { mutableStateOf("") }
    var confirmarFin by remember { mutableStateOf(false) }
    val dictado = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { resultado ->
        resultado.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let {
            descripcion = it
        }
    }
    fun guardar(items: List<ItemCompra>) {
        itemsCompra = items
        ListaComprasLocal.guardar(context, items)
    }
    AlertDialog(
        onDismissRequest = onCerrar,
        containerColor = Color(0xFF07131F),
        title = { Text("LISTA DE COMPRAS", color = TitanioTexto, fontWeight = FontWeight.Black) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        OutlinedTextField(
                            cantidad,
                            { cantidad = it.take(12) },
                            label = { Text("Cantidad") },
                            colors = coloresCampoTitanio(),
                            modifier = Modifier.weight(.65f)
                        )
                        OutlinedTextField(
                            descripcion,
                            { descripcion = it },
                            label = { Text("Repuesto o material") },
                            colors = coloresCampoTitanio(),
                            modifier = Modifier.weight(1.35f)
                        )
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = {
                            runCatching {
                                dictado.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-AR")
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Decí qué necesitás comprar")
                                })
                            }
                        }) { Text("🎙 DICTAR", color = TitanioAzul, fontWeight = FontWeight.Black) }
                        TextButton(enabled = descripcion.isNotBlank(), onClick = {
                            guardar(
                                itemsCompra + ItemCompra(
                                    id = (itemsCompra.maxOfOrNull { it.id } ?: 0) + 1,
                                    cantidad = cantidad.trim().ifBlank { "1" },
                                    descripcion = descripcion.trim()
                                )
                            )
                            cantidad = "1"
                            descripcion = ""
                        }) { Text("+ AGREGAR", color = Color(0xFF42E8B1), fontWeight = FontWeight.Black) }
                    }
                }
                if (itemsCompra.isEmpty()) item { EstadoVacioTitanio("La lista está vacía") }
                items(itemsCompra.size, key = { itemsCompra[it].id }) { indice ->
                    val item = itemsCompra[indice]
                    Surface(color = Color(0xFF0D1C2A), shape = RoundedCornerShape(13.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = item.comprado, onCheckedChange = { marcado ->
                                guardar(itemsCompra.map { if (it.id == item.id) it.copy(comprado = marcado) else it })
                            })
                            Text("${item.cantidad} × ${item.descripcion}", color = if (item.comprado) TitanioTextoSecundario else TitanioTexto, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            TextButton(onClick = { guardar(itemsCompra.filterNot { it.id == item.id }) }) {
                                Text("QUITAR", color = Color(0xFFFF7181), fontSize = 8.sp)
                            }
                        }
                    }
                }
                if (itemsCompra.isNotEmpty()) item {
                    TextButton(onClick = { confirmarFin = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("✓ COMPRA TERMINADA", color = Color(0xFF42E8B1), fontWeight = FontWeight.Black)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onCerrar) { Text("CERRAR", color = TitanioAzul, fontWeight = FontWeight.Black) } }
    )
    if (confirmarFin) {
        AlertDialog(
            onDismissRequest = { confirmarFin = false },
            containerColor = Color(0xFF0A1825),
            title = { Text("¿BORRAR LA LISTA?", color = TitanioTexto, fontWeight = FontWeight.Black) },
            text = { Text("La compra se dará por terminada y no quedará historial.", color = TitanioTextoSecundario) },
            dismissButton = { TextButton(onClick = { confirmarFin = false }) { Text("CANCELAR") } },
            confirmButton = {
                TextButton(onClick = {
                    ListaComprasLocal.borrar(context)
                    itemsCompra = emptyList()
                    confirmarFin = false
                    onCerrar()
                }) { Text("BORRAR Y TERMINAR", color = Color(0xFFFF7181), fontWeight = FontWeight.Black) }
            }
        )
    }
}

@Composable
private fun FondoTecnicoTitanio() {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(
            Brush.verticalGradient(
                listOf(Color(0xFF061423), TitanioFondo, Color(0xFF07101A))
            )
        )
        val paso = size.width / 12f
        for (i in 0..12) {
            val x = paso * i
            drawLine(Color(0x171EB8EE), Offset(x, 0f), Offset(x, size.height), 1f)
        }
        var y = 0f
        while (y < size.height) {
            drawLine(Color(0x101EB8EE), Offset(0f, y), Offset(size.width, y), 1f)
            y += paso
        }
        val halo = Offset(size.width * .5f, size.height * .46f)
        drawCircle(
            Brush.radialGradient(
                listOf(Color(0x3320C8FF), Color.Transparent),
                center = halo,
                radius = size.width * .7f
            ),
            radius = size.width * .7f,
            center = halo
        )
        drawLine(
            Brush.horizontalGradient(listOf(Color.Transparent, TitanioAzul.copy(.38f), Color.Transparent)),
            Offset(0f, size.height * .46f),
            Offset(size.width, size.height * .46f),
            2f
        )
        drawLine(
            Brush.verticalGradient(listOf(Color.Transparent, TitanioAzul.copy(.25f), Color.Transparent)),
            Offset(size.width * .5f, 0f),
            Offset(size.width * .5f, size.height),
            2f
        )
    }
}

@Composable
private fun CabeceraTitanio(
    hora: String,
    fecha: String,
    pendientes: Int,
    onPendientes: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = TitanioPanel,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .size(46.dp)
                .border(1.dp, TitanioAzul.copy(.55f), RoundedCornerShape(14.dp))
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text("TP", color = TitanioAzul, fontWeight = FontWeight.Black, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(hora, color = TitanioTexto, fontSize = 24.sp, fontWeight = FontWeight.Black)
            Text(fecha, color = TitanioTextoSecundario, fontSize = 11.sp)
        }
        Spacer(Modifier.weight(1f))
        Surface(
            onClick = onPendientes,
            color = if (pendientes > 0) Color(0xFF24121B) else Color(0xFF08241F),
            shape = RoundedCornerShape(15.dp),
            modifier = Modifier.border(
                1.dp,
                if (pendientes > 0) TitanioRojo.copy(.75f) else Color(0xFF24D39B).copy(.65f),
                RoundedCornerShape(15.dp)
            )
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    pendientes.toString().padStart(2, '0'),
                    color = if (pendientes > 0) Color(0xFFFF596D) else Color(0xFF42E8B1),
                    fontWeight = FontWeight.Black,
                    fontSize = 16.sp
                )
                Text("PENDIENTES", color = TitanioTextoSecundario, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListaPendientesTitanio(
    tareas: List<TareaPendienteVista>,
    editarInicialmenteId: Int?,
    onCerrar: () -> Unit,
    onCrear: (String, String, String) -> Unit,
    onCompletar: (Int) -> Unit,
    onAlternarHerramienta: (Int, String) -> Unit
) {
    var creandoTarea by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onCerrar,
        containerColor = Color(0xFF07131F),
        contentColor = TitanioTexto,
        scrimColor = Color.Black.copy(alpha = .72f),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp)
                    .size(width = 48.dp, height = 4.dp)
                    .background(TitanioAzul.copy(.72f), RoundedCornerShape(50))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "TAREAS PENDIENTES",
                        color = TitanioAzul,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp
                    )
                    Text(
                        if (tareas.size == 1) "1 trabajo por realizar" else "${tareas.size} trabajos por realizar",
                        color = TitanioTexto,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = { creandoTarea = true }) {
                        Text("+ NUEVA", color = TitanioAzul, fontWeight = FontWeight.Black)
                    }
                    TextButton(onClick = onCerrar) {
                        Text("CERRAR", color = TitanioTextoSecundario, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            if (tareas.isEmpty()) {
                Surface(
                    color = Color(0xFF0B241F),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Color(0xFF2DD4A0).copy(.55f), RoundedCornerShape(18.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("TODO AL DÍA", color = Color(0xFF4BE5B3), fontWeight = FontWeight.Black)
                        Text("No hay tareas pendientes", color = TitanioTextoSecundario, fontSize = 12.sp)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(330.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    items(tareas.size, key = { tareas[it].id }) { indice ->
                        val tarea = tareas[indice]
                        Surface(
                            color = if (tarea.id == editarInicialmenteId) Color(0xFF123047) else Color(0xFF0D1C2A),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, if (tarea.id == editarInicialmenteId) TitanioAzul else Color(0xFF36546A), RoundedCornerShape(16.dp))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = false,
                                    onCheckedChange = { onCompletar(tarea.id) }
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(
                                    Modifier
                                        .weight(1f)
                                        .padding(vertical = 5.dp)
                                ) {
                                    Text(
                                        tarea.descripcion,
                                        color = TitanioTexto,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        listOf(tarea.fecha, tarea.hora).filter { it.isNotBlank() && it != "Sin hora" }.joinToString(" · ").ifBlank { "Sin fecha ni hora" },
                                        color = TitanioAzul,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(if (tarea.id == editarInicialmenteId) "PRÓXIMA" else "LISTO", color = if (tarea.id == editarInicialmenteId) TitanioAzul else TitanioTextoSecundario, fontSize = 8.sp, fontWeight = FontWeight.Black)
                            }
                            if (tarea.id == editarInicialmenteId && tarea.herramientas.isNotEmpty()) {
                                HorizontalDivider(color = Color(0xFF28475D))
                                Column(Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                                    Text("CHECKLIST DE HERRAMIENTAS", color = TitanioAzul, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                    tarea.herramientas.forEach { herramienta ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Checkbox(
                                                checked = herramienta in tarea.herramientasMarcadas,
                                                onCheckedChange = { onAlternarHerramienta(tarea.id, herramienta) }
                                            )
                                            Text(herramienta, color = TitanioTexto, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = Color(0xFF28475D), modifier = Modifier.padding(top = 10.dp))
            Text(
                "Usá la casilla para marcar la tarea como completada",
                color = TitanioTextoSecundario,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 10.dp)
            )
        }
    }
    if (creandoTarea) {
        var descripcionNueva by remember { mutableStateOf("") }
        var fechaNueva by remember { mutableStateOf("") }
        var horaNueva by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { creandoTarea = false },
            containerColor = Color(0xFF0A1825),
            titleContentColor = TitanioTexto,
            textContentColor = TitanioTexto,
            title = { Text("NUEVA TAREA", fontWeight = FontWeight.Black) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = descripcionNueva,
                        onValueChange = { descripcionNueva = it },
                        label = { Text("Descripción *") },
                        textStyle = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium),
                        colors = coloresCampoTitanio(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = fechaNueva,
                        onValueChange = { fechaNueva = it.take(10) },
                        label = { Text("Fecha") },
                        placeholder = { Text("dd/mm/aaaa") },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium),
                        colors = coloresCampoTitanio(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = horaNueva,
                        onValueChange = { horaNueva = it },
                        label = { Text("Hora") },
                        placeholder = { Text("Ejemplo: 14:30") },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium),
                        colors = coloresCampoTitanio(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { creandoTarea = false }) { Text("CANCELAR") }
            },
            confirmButton = {
                TextButton(
                    enabled = descripcionNueva.isNotBlank(),
                    onClick = {
                        onCrear(
                            descripcionNueva.trim(),
                            fechaNueva.trim(),
                            horaNueva.trim().ifBlank { "Sin hora" }
                        )
                        creandoTarea = false
                    }
                ) { Text("GUARDAR", color = TitanioAzul, fontWeight = FontWeight.Black) }
            }
        )
    }
}

@Composable
private fun EditorNombresModulosTitanio(
    actuales: NombresModulos,
    onCerrar: () -> Unit,
    onGuardar: (NombresModulos) -> Unit,
    onVerDiagnostico: () -> Unit
) {
    var clientes by remember(actuales) { mutableStateOf(actuales.clientes) }
    var equipos by remember(actuales) { mutableStateOf(actuales.equipos) }
    var facturacion by remember(actuales) { mutableStateOf(actuales.facturacion) }
    var historial by remember(actuales) { mutableStateOf(actuales.historial) }
    val completos = listOf(clientes, equipos, facturacion, historial).all { it.isNotBlank() }
    AlertDialog(
        onDismissRequest = onCerrar,
        containerColor = Color(0xFF0A1825),
        title = { Text("NOMBRES DE LOS BOTONES", color = TitanioTexto, fontWeight = FontWeight.Black) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Configuración temporal durante el desarrollo",
                    color = TitanioTextoSecundario,
                    fontSize = 11.sp
                )
                OutlinedTextField(clientes, { clientes = it.take(18) }, label = { Text("Botón Clientes") }, singleLine = true, textStyle = TextStyle(fontSize = 15.sp), colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(equipos, { equipos = it.take(18) }, label = { Text("Botón Equipos") }, singleLine = true, textStyle = TextStyle(fontSize = 15.sp), colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(facturacion, { facturacion = it.take(18) }, label = { Text("Botón Facturación") }, singleLine = true, textStyle = TextStyle(fontSize = 15.sp), colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(historial, { historial = it.take(18) }, label = { Text("Botón Historial") }, singleLine = true, textStyle = TextStyle(fontSize = 15.sp), colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                TextButton(
                    onClick = {
                        val originales = NombresModulos()
                        clientes = originales.clientes
                        equipos = originales.equipos
                        facturacion = originales.facturacion
                        historial = originales.historial
                    }
                ) {
                    Text("RESTABLECER NOMBRES", color = TitanioTextoSecundario, fontSize = 10.sp)
                }
                
                HorizontalDivider(color = TitanioTextoSecundario.copy(alpha = 0.2f))
                
                TextButton(
                    onClick = onVerDiagnostico,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("DIAGNÓSTICO BETA (PROTEGIDO)", color = TitanioAzul, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = { TextButton(onClick = onCerrar) { Text("CANCELAR", color = TitanioTextoSecundario) } },
        confirmButton = {
            TextButton(
                enabled = completos,
                onClick = {
                    onGuardar(
                        NombresModulos(
                            clientes = clientes.trim().uppercase(),
                            equipos = equipos.trim().uppercase(),
                            facturacion = facturacion.trim().uppercase(),
                            historial = historial.trim().uppercase()
                        )
                    )
                }
            ) { Text("GUARDAR", color = TitanioAzul, fontWeight = FontWeight.Black) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PanelFinancieroTitanio(
    tipoInicial: TipoMovimientoFinanciero,
    movimientos: List<MovimientoFinanciero>,
    pagos: List<PagoProgramado>,
    onCerrar: () -> Unit,
    onAgregarMovimiento: (TipoMovimientoFinanciero, String, Double, String) -> Unit,
    onEliminarMovimiento: (Int) -> Unit,
    onGuardarPago: (PagoProgramado) -> Unit,
    onEliminarPago: (Int) -> Unit,
    onCambiarPago: (Int, String, Boolean) -> Unit
) {
    var creandoMovimiento by remember(tipoInicial) { mutableStateOf<TipoMovimientoFinanciero?>(tipoInicial) }
    var editandoPago by remember { mutableStateOf<PagoProgramado?>(null) }
    val ingresos = movimientos.filter { it.tipo == TipoMovimientoFinanciero.INGRESO }.sumOf { it.importe }
    val salidas = movimientos.filter { it.tipo == TipoMovimientoFinanciero.SALIDA }.sumOf { it.importe }
    val balance = ingresos - salidas
    val calendario = Calendar.getInstance()
    val periodo = SimpleDateFormat("yyyy-MM", Locale.ROOT).format(calendario.time)
    val mesActual = SimpleDateFormat("MMMM yyyy", Locale.forLanguageTag("es-AR"))
        .format(calendario.time)
        .replaceFirstChar { it.uppercase() }
    val diaActual = calendario.get(Calendar.DAY_OF_MONTH)

    ModalBottomSheet(
        onDismissRequest = onCerrar,
        containerColor = Color(0xFF07131F),
        contentColor = TitanioTexto,
        scrimColor = Color.Black.copy(.72f)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("CONTROL FINANCIERO", color = TitanioAzul, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.8.sp)
                        Text("Balance y calendario de pagos", color = TitanioTexto, fontSize = 20.sp, fontWeight = FontWeight.Black)
                    }
                    TextButton(onClick = onCerrar) { Text("CERRAR", color = TitanioTextoSecundario) }
                }
            }
            item {
                Surface(
                    color = Color(0xFF0D1C2A),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, if (balance >= 0) Color(0xFF42E8B1) else Color(0xFFFF6276), RoundedCornerShape(18.dp))
                ) {
                    Column(Modifier.padding(15.dp)) {
                        Text("BALANCE", color = TitanioTextoSecundario, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        Text(importeArgentino(balance), color = if (balance >= 0) Color(0xFF42E8B1) else Color(0xFFFF6276), fontSize = 25.sp, fontWeight = FontWeight.Black)
                        Text("Ingresos ${importeArgentino(ingresos)}  ·  Salidas ${importeArgentino(salidas)}", color = TitanioTextoSecundario, fontSize = 10.sp)
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AccionFinancieraTitanio("− DEBE / SALIDA", Color(0xFFE83D54), Modifier.weight(1f)) {
                        creandoMovimiento = TipoMovimientoFinanciero.SALIDA
                    }
                    AccionFinancieraTitanio("+ INGRESO", Color(0xFF168DE2), Modifier.weight(1f)) {
                        creandoMovimiento = TipoMovimientoFinanciero.INGRESO
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("CALENDARIO DE PAGOS", color = TitanioTexto, fontSize = 14.sp, fontWeight = FontWeight.Black)
                        Text(mesActual, color = TitanioAzul, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = { editandoPago = PagoProgramado(0, "") }) {
                        Text("+ SERVICIO", color = TitanioAzul, fontWeight = FontWeight.Black)
                    }
                }
            }
            items(
                pagos.sortedBy { it.diaVencimiento }.size,
                key = { "pago-${pagos.sortedBy { pago -> pago.diaVencimiento }[it].id}" }
            ) { indice ->
                val pago = pagos.sortedBy { it.diaVencimiento }[indice]
                val pagado = pago.periodoPagado == periodo
                val vencido = !pagado && pago.diaVencimiento < diaActual
                Surface(
                    onClick = { editandoPago = pago },
                    color = Color(0xFF0D1C2A),
                    shape = RoundedCornerShape(15.dp),
                    modifier = Modifier.fillMaxWidth().border(
                        1.dp,
                        when {
                            pagado -> Color(0xFF42E8B1)
                            vencido -> Color(0xFFFF6276)
                            else -> Color(0xFF48657A)
                        },
                        RoundedCornerShape(15.dp)
                    )
                ) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = pagado,
                            onCheckedChange = { onCambiarPago(pago.id, periodo, it) }
                        )
                        Column(Modifier.weight(1f)) {
                            Text(pago.nombre, color = TitanioTexto, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text("Vence el día ${pago.diaVencimiento}", color = if (vencido) Color(0xFFFF7181) else TitanioTextoSecundario, fontSize = 10.sp)
                        }
                        Text(
                            if (pago.importe > 0) importeArgentino(pago.importe) else "SIN IMPORTE",
                            color = if (pagado) Color(0xFF42E8B1) else TitanioAzul,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
            item {
                Text("ÚLTIMOS MOVIMIENTOS", color = TitanioTexto, fontSize = 14.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 8.dp))
            }
            if (movimientos.isEmpty()) {
                item { EstadoVacioTitanio("Todavía no registraste ingresos ni salidas") }
            }
            items(
                movimientos.asReversed().take(12).size,
                key = { "movimiento-${movimientos.asReversed().take(12)[it].id}" }
            ) { indice ->
                val movimiento = movimientos.asReversed().take(12)[indice]
                val color = if (movimiento.tipo == TipoMovimientoFinanciero.INGRESO) Color(0xFF4AAEFF) else Color(0xFFFF6276)
                Surface(color = Color(0xFF0A1825), shape = RoundedCornerShape(14.dp)) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (movimiento.tipo == TipoMovimientoFinanciero.INGRESO) "+" else "−", color = color, fontSize = 22.sp, fontWeight = FontWeight.Black)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(movimiento.concepto, color = TitanioTexto, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(movimiento.fecha, color = TitanioTextoSecundario, fontSize = 9.sp)
                        }
                        Text(importeArgentino(movimiento.importe), color = color, fontSize = 11.sp, fontWeight = FontWeight.Black)
                        TextButton(onClick = { onEliminarMovimiento(movimiento.id) }) {
                            Text("×", color = Color(0xFFFF7181), fontSize = 17.sp)
                        }
                    }
                }
            }
        }
    }

    creandoMovimiento?.let { tipo ->
        EditorMovimientoFinancieroTitanio(
            tipo = tipo,
            onCerrar = { creandoMovimiento = null },
            onGuardar = { concepto, importe, fecha ->
                onAgregarMovimiento(tipo, concepto, importe, fecha)
                creandoMovimiento = null
            }
        )
    }
    editandoPago?.let { pago ->
        EditorPagoProgramadoTitanio(
            original = pago,
            onCerrar = { editandoPago = null },
            onGuardar = {
                onGuardarPago(it)
                editandoPago = null
            },
            onEliminar = if (pago.id == 0) null else {
                {
                    onEliminarPago(pago.id)
                    editandoPago = null
                }
            }
        )
    }
}

@Composable
private fun AccionFinancieraTitanio(
    texto: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = color.copy(.16f),
        shape = RoundedCornerShape(15.dp),
        modifier = modifier.border(1.dp, color, RoundedCornerShape(15.dp))
    ) {
        Text(texto, color = color, fontSize = 11.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, modifier = Modifier.padding(13.dp))
    }
}

@Composable
private fun EditorMovimientoFinancieroTitanio(
    tipo: TipoMovimientoFinanciero,
    onCerrar: () -> Unit,
    onGuardar: (String, Double, String) -> Unit
) {
    var concepto by remember { mutableStateOf("") }
    var importe by remember { mutableStateOf("") }
    var fecha by remember {
        mutableStateOf(SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("es-AR")).format(Date()))
    }
    val importeValido = importe.replace(',', '.').toDoubleOrNull()
    val color = if (tipo == TipoMovimientoFinanciero.INGRESO) Color(0xFF168DE2) else Color(0xFFE83D54)
    AlertDialog(
        onDismissRequest = onCerrar,
        containerColor = Color(0xFF0A1825),
        title = { Text(if (tipo == TipoMovimientoFinanciero.INGRESO) "NUEVO INGRESO" else "NUEVA SALIDA", color = color, fontWeight = FontWeight.Black) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(concepto, { concepto = it }, label = { Text("Concepto *") }, textStyle = TextStyle(fontSize = 16.sp), colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(importe, { importe = it }, label = { Text("Importe *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), textStyle = TextStyle(fontSize = 16.sp), colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(fecha, { fecha = it }, label = { Text("Fecha") }, placeholder = { Text("dd/mm/aaaa") }, singleLine = true, textStyle = TextStyle(fontSize = 15.sp), colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
            }
        },
        dismissButton = { TextButton(onClick = onCerrar) { Text("CANCELAR", color = TitanioTextoSecundario) } },
        confirmButton = {
            TextButton(
                enabled = concepto.isNotBlank() && importeValido != null && importeValido > 0,
                onClick = { onGuardar(concepto.trim(), importeValido ?: 0.0, fecha.trim()) }
            ) { Text("GUARDAR", color = color, fontWeight = FontWeight.Black) }
        }
    )
}

@Composable
private fun EditorPagoProgramadoTitanio(
    original: PagoProgramado,
    onCerrar: () -> Unit,
    onGuardar: (PagoProgramado) -> Unit,
    onEliminar: (() -> Unit)?
) {
    var nombre by remember(original) { mutableStateOf(original.nombre) }
    var importe by remember(original) { mutableStateOf(if (original.importe > 0) original.importe.toString() else "") }
    var dia by remember(original) { mutableStateOf(original.diaVencimiento.toString()) }
    val importeValido = importe.replace(',', '.').toDoubleOrNull() ?: 0.0
    val diaValido = dia.toIntOrNull()
    AlertDialog(
        onDismissRequest = onCerrar,
        containerColor = Color(0xFF0A1825),
        title = { Text(if (original.id == 0) "NUEVO PAGO PROGRAMADO" else "EDITAR PAGO", color = TitanioTexto, fontWeight = FontWeight.Black) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(nombre, { nombre = it }, label = { Text("Servicio *") }, placeholder = { Text("Celular, Internet, EPEC…") }, textStyle = TextStyle(fontSize = 16.sp), colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(importe, { importe = it }, label = { Text("Importe estimado") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), textStyle = TextStyle(fontSize = 16.sp), colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(dia, { dia = it.filter(Char::isDigit).take(2) }, label = { Text("Día de vencimiento") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, textStyle = TextStyle(fontSize = 16.sp), colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                if (onEliminar != null) {
                    TextButton(onClick = onEliminar) { Text("ELIMINAR ESTE SERVICIO", color = Color(0xFFFF6276)) }
                }
            }
        },
        dismissButton = { TextButton(onClick = onCerrar) { Text("CANCELAR", color = TitanioTextoSecundario) } },
        confirmButton = {
            TextButton(
                enabled = nombre.isNotBlank() && diaValido != null && diaValido in 1..31 && importeValido >= 0,
                onClick = {
                    onGuardar(original.copy(nombre = nombre.trim(), importe = importeValido, diaVencimiento = diaValido ?: 1))
                }
            ) { Text("GUARDAR", color = TitanioAzul, fontWeight = FontWeight.Black) }
        }
    )
}

@Composable
private fun NucleoModulosTitanio(
    nombresModulos: NombresModulos,
    proximaTarea: TareaPendienteVista?,
    jarvisActivo: Boolean,
    escuchando: Boolean,
    procesando: Boolean,
    pausadoPorAudio: Boolean,
    onModulo: (ModuloTitanio) -> Unit,
    onProximaTarea: (TareaPendienteVista?) -> Unit,
    onFinanzas: (TipoMovimientoFinanciero) -> Unit,
    onVoz: () -> Unit
) {
    val botonEquiposEsProximaTarea = nombresModulos.equipos.equals("PRÓXIMA TAREA", ignoreCase = true) ||
        nombresModulos.equipos.equals("PROXIMA TAREA", ignoreCase = true)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(510.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TarjetaTitanio(nombresModulos.clientes, "Gestionar", ModuloTitanio.CLIENTES, onModulo, Modifier.weight(1f))
            TarjetaTitanio(
                nombresModulos.equipos,
                if (botonEquiposEsProximaTarea) {
                    proximaTarea?.let {
                        listOf(it.fecha, it.hora).filter { dato -> dato.isNotBlank() && dato != "Sin hora" }.joinToString(" · ")
                    }?.ifBlank { "Sin fecha" } ?: "Sin pendientes"
                } else "Administrar",
                ModuloTitanio.EQUIPOS,
                { modulo ->
                    if (botonEquiposEsProximaTarea) onProximaTarea(proximaTarea) else onModulo(modulo)
                },
                Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TarjetaTitanio(nombresModulos.facturacion, "Cobros", ModuloTitanio.FACTURACION, onModulo, Modifier.weight(1f))
            TarjetaTitanio(nombresModulos.historial, "Trabajos", ModuloTitanio.HISTORIAL, onModulo, Modifier.weight(1f))
        }
        BotonFlujoTitanio(
            etiqueta = "DEBE",
            color = Color(0xFFE83D54),
            onClick = { onFinanzas(TipoMovimientoFinanciero.SALIDA) },
            modifier = Modifier.align(Alignment.CenterStart)
        )
        BotonFlujoTitanio(
            etiqueta = "INGRESOS",
            color = Color(0xFF168DE2),
            onClick = { onFinanzas(TipoMovimientoFinanciero.INGRESO) },
            modifier = Modifier.align(Alignment.CenterEnd)
        )
        NucleoLogoTitanio(
            jarvisActivo = jarvisActivo,
            escuchando = escuchando,
            procesando = procesando,
            pausadoPorAudio = pausadoPorAudio,
            onVoz = onVoz,
            modifier = Modifier.align(Alignment.Center)
        )
    }
}

@Composable
private fun BotonFlujoTitanio(
    etiqueta: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = Color(0xF20A1725),
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 15.dp,
        modifier = modifier
            .width(64.dp)
            .height(96.dp)
            .border(2.dp, color, RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(if (etiqueta == "DEBE") "−" else "+", color = color, fontSize = 25.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
private fun ResumenBalanceTitanio(movimientos: List<MovimientoFinanciero>) {
    val ingresos = movimientos.filter { it.tipo == TipoMovimientoFinanciero.INGRESO }.sumOf { it.importe }
    val salidas = movimientos.filter { it.tipo == TipoMovimientoFinanciero.SALIDA }.sumOf { it.importe }
    val balance = ingresos - salidas
    val colorBalance = if (balance >= 0) Color(0xFF42E8B1) else Color(0xFFFF6276)
    Surface(
        color = Color(0xFF0B1926),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colorBalance.copy(.65f), RoundedCornerShape(18.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("BALANCE ACTUAL", color = TitanioTextoSecundario, fontSize = 9.sp, fontWeight = FontWeight.Black)
                Text(importeArgentino(balance), color = colorBalance, fontSize = 20.sp, fontWeight = FontWeight.Black)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("ENTRADAS ${importeArgentino(ingresos)}", color = Color(0xFF4AAEFF), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text("SALIDAS ${importeArgentino(salidas)}", color = Color(0xFFFF6276), fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun TarjetaTitanio(
    titulo: String,
    subtitulo: String,
    tipo: ModuloTitanio,
    onModulo: (ModuloTitanio) -> Unit,
    modifier: Modifier = Modifier
) {
    val forma = RoundedCornerShape(25.dp)
    val metal = Brush.linearGradient(
        listOf(
            Color(0xFFAEC4D4),
            Color(0xFF314558),
            Color(0xFFE3F1F8),
            Color(0xFF233647),
            Color(0xFF7C96A8)
        )
    )
    Surface(
        onClick = { onModulo(tipo) },
        color = Color.Transparent,
        shape = forma,
        shadowElevation = 14.dp,
        modifier = modifier.height(174.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(listOf(Color(0xFF162737), Color(0xFF07121E), Color(0xFF040B12))),
                    forma
                )
                .border(3.dp, metal, forma)
                .padding(7.dp)
                .border(1.dp, TitanioAzul.copy(.58f), RoundedCornerShape(19.dp))
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawLine(
                    Brush.horizontalGradient(listOf(Color.Transparent, TitanioRojo, Color.Transparent)),
                    Offset(size.width * .32f, 4f),
                    Offset(size.width * .68f, 4f),
                    4f,
                    StrokeCap.Round
                )
                drawLine(
                    Brush.horizontalGradient(listOf(Color.Transparent, TitanioAzul, Color.Transparent)),
                    Offset(size.width * .22f, size.height - 5f),
                    Offset(size.width * .78f, size.height - 5f),
                    3f,
                    StrokeCap.Round
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 15.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                IconoModuloTitanio(tipo, Modifier.size(49.dp))
                Spacer(Modifier.height(12.dp))
                Text(
                    titulo,
                    color = TitanioTexto,
                    fontSize = if (titulo.length > 10) 12.sp else 14.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
                Text(
                    subtitulo.uppercase(),
                    color = TitanioTextoSecundario,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
            }
        }
    }
}

@Composable
private fun IconoModuloTitanio(tipo: ModuloTitanio, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val c = TitanioAzul
        val s = Stroke(width = size.minDimension * .065f, cap = StrokeCap.Round)
        when (tipo) {
            ModuloTitanio.CLIENTES -> {
                drawCircle(c, size.minDimension * .13f, Offset(size.width * .5f, size.height * .28f), style = s)
                drawArc(c, 200f, 140f, false, Offset(size.width * .23f, size.height * .34f), Size(size.width * .54f, size.height * .53f), style = s)
                drawCircle(c.copy(.78f), size.minDimension * .09f, Offset(size.width * .20f, size.height * .39f), style = s)
                drawCircle(c.copy(.78f), size.minDimension * .09f, Offset(size.width * .80f, size.height * .39f), style = s)
            }
            ModuloTitanio.EQUIPOS -> {
                drawCircle(c, size.minDimension * .27f, center, style = s)
                drawCircle(c, size.minDimension * .10f, center, style = s)
                repeat(8) { i ->
                    val a = Math.toRadians((i * 45).toDouble())
                    val p1 = Offset(
                        center.x + kotlin.math.cos(a).toFloat() * size.minDimension * .30f,
                        center.y + kotlin.math.sin(a).toFloat() * size.minDimension * .30f
                    )
                    val p2 = Offset(
                        center.x + kotlin.math.cos(a).toFloat() * size.minDimension * .42f,
                        center.y + kotlin.math.sin(a).toFloat() * size.minDimension * .42f
                    )
                    drawLine(c, p1, p2, s.width, StrokeCap.Round)
                }
            }
            ModuloTitanio.FACTURACION -> {
                val p = Path().apply {
                    moveTo(size.width * .25f, size.height * .12f)
                    lineTo(size.width * .63f, size.height * .12f)
                    lineTo(size.width * .78f, size.height * .28f)
                    lineTo(size.width * .78f, size.height * .88f)
                    lineTo(size.width * .25f, size.height * .88f)
                    close()
                }
                drawPath(p, c, style = s)
                drawLine(c, Offset(size.width * .36f, size.height * .36f), Offset(size.width * .66f, size.height * .36f), s.width, StrokeCap.Round)
                drawLine(c, Offset(size.width * .36f, size.height * .50f), Offset(size.width * .57f, size.height * .50f), s.width, StrokeCap.Round)
                drawCircle(c, size.minDimension * .17f, Offset(size.width * .69f, size.height * .70f), style = s)
                drawLine(c, Offset(size.width * .69f, size.height * .61f), Offset(size.width * .69f, size.height * .79f), s.width * .75f, StrokeCap.Round)
            }
            ModuloTitanio.HISTORIAL -> {
                drawArc(c, 35f, 300f, false, Offset(size.width * .12f, size.height * .12f), Size(size.width * .76f, size.height * .76f), style = s)
                drawLine(c, center, Offset(center.x, size.height * .30f), s.width, StrokeCap.Round)
                drawLine(c, center, Offset(size.width * .67f, size.height * .60f), s.width, StrokeCap.Round)
                drawLine(c, Offset(size.width * .12f, size.height * .36f), Offset(size.width * .18f, size.height * .17f), s.width, StrokeCap.Round)
                drawLine(c, Offset(size.width * .12f, size.height * .36f), Offset(size.width * .31f, size.height * .31f), s.width, StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun NucleoLogoTitanio(
    jarvisActivo: Boolean,
    escuchando: Boolean,
    procesando: Boolean,
    pausadoPorAudio: Boolean,
    onVoz: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pulso by animateFloatAsState(
        targetValue = when {
            escuchando -> 1.045f
            procesando -> 1.02f
            else -> 1f
        },
        animationSpec = tween(320),
        label = "pulsoLogo"
    )
    val metal = Brush.sweepGradient(
        listOf(Color(0xFFE8F5FC), Color(0xFF334A5D), Color.White, Color(0xFF536A7B), Color(0xFFE8F5FC))
    )
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onVoz,
            color = Color(0xFF07111B),
            shape = CircleShape,
            shadowElevation = 30.dp,
            modifier = Modifier
                .size(196.dp)
                .semantics {
                    contentDescription = when {
                        escuchando -> "Micrófono activo. Dictá tu tarea"
                        procesando -> "Guardando la tarea dictada"
                        pausadoPorAudio -> "Micrófono ocupado por otra aplicación"
                        else -> "Agendar una tarea por voz"
                    }
                    role = Role.Button
                }
                .graphicsLayer {
                    scaleX = pulso
                    scaleY = pulso
                }
                .border(5.dp, metal, CircleShape)
                .padding(6.dp)
                .border(
                    3.dp,
                    when {
                        escuchando -> Color(0xFF58FFB1)
                        procesando -> Color(0xFFFFD35A)
                        pausadoPorAudio -> Color(0xFFFFB74D)
                        jarvisActivo -> Color(0xFF50F5FF)
                        else -> TitanioAzul
                    },
                    CircleShape
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(listOf(Color(0xFF184466), Color(0xFF06101A))),
                        CircleShape
                    )
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.tungsteno_logo_reference),
                    contentDescription = "Logo de Tungsteno Power",
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape),
                    contentScale = ContentScale.Fit
                )
                Canvas(Modifier.fillMaxSize()) {
                    drawArc(
                        Brush.sweepGradient(listOf(Color.Transparent, Color.White.copy(.72f), Color.Transparent)),
                        startAngle = -35f,
                        sweepAngle = 72f,
                        useCenter = false,
                        style = Stroke(5f, cap = StrokeCap.Round)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Surface(
            color = if (jarvisActivo) Color(0xFF083543) else Color(0xE60A1725),
            shape = RoundedCornerShape(50),
            modifier = Modifier.border(1.dp, TitanioAzul.copy(.6f), RoundedCornerShape(50))
        ) {
            Text(
                when {
                    escuchando -> "MICRÓFONO ACTIVO · DICTÁ TU TAREA"
                    procesando -> "GUARDANDO TAREA..."
                    pausadoPorAudio -> "MICRÓFONO OCUPADO · INTENTÁ DE NUEVO"
                    jarvisActivo -> "PREPARANDO MICRÓFONO..."
                    else -> "AGENDAR POR VOZ · TOCÁ EL LOGO"
                },
                color = if (jarvisActivo) Color(0xFF70F5FF) else TitanioTexto,
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = .8.sp,
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
            )
        }
    }
}

@Composable
private fun EstadoTitanio(
    pendientes: Int,
    jarvisActivo: Boolean,
    escuchando: Boolean,
    procesando: Boolean,
    pausadoPorAudio: Boolean,
    onVoz: () -> Unit
) {
    val forma = RoundedCornerShape(20.dp)
    Surface(
        color = Color.Transparent,
        shape = forma,
        shadowElevation = 12.dp,
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 48.dp)
            .border(1.dp, Color(0xFF506879), forma)
            .semantics {
                contentDescription = "Estado de Jarvis. $pendientes trabajos pendientes. Tocar para usar el micrófono"
                role = Role.Button
            }
            .clickable(role = Role.Button, onClick = onVoz)
    ) {
        Row(
            modifier = Modifier
                .background(Brush.horizontalGradient(listOf(Color(0xFF101F2D), Color(0xFF07121D))), forma)
                .padding(horizontal = 15.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(if (escuchando) TitanioAzul.copy(.2f) else Color(0xFF172A39), CircleShape)
                    .border(1.dp, if (escuchando) TitanioAzul else Color(0xFF496276), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    when {
                        escuchando -> "REC"
                        pausadoPorAudio -> "PAUSA"
                        else -> "MIC"
                    },
                    color = when {
                        escuchando -> Color(0xFF67F3FF)
                        pausadoPorAudio -> Color(0xFFFFB74D)
                        else -> TitanioTextoSecundario
                    },
                    fontSize = if (pausadoPorAudio) 6.sp else 8.sp,
                    fontWeight = FontWeight.Black
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        escuchando -> "Jarvis está escuchando tu orden"
                        procesando -> "Jarvis está procesando"
                        pausadoPorAudio -> "Jarvis liberó el audio para otra aplicación"
                        jarvisActivo -> "Jarvis está atento"
                        else -> "Jarvis desactivado"
                    },
                    color = TitanioTexto,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Text(
                    if (pendientes == 1) "1 trabajo pendiente" else "$pendientes trabajos pendientes",
                    color = TitanioTextoSecundario,
                    fontSize = 10.sp
                )
            }
            Surface(
                color = if (jarvisActivo) Color(0xFF09271F) else Color(0xFF1B2732),
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    when {
                        pausadoPorAudio -> "EN PAUSA"
                        jarvisActivo -> "ACTIVO"
                        else -> "APAGADO"
                    },
                    color = when {
                        pausadoPorAudio -> Color(0xFFFFB74D)
                        jarvisActivo -> Color(0xFF39E6A5)
                        else -> TitanioTextoSecundario
                    },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
private fun GuiaJarvisTitanio() {
    val forma = RoundedCornerShape(18.dp)
    Surface(
        color = Color.Transparent,
        shape = forma,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, TitanioAzul.copy(.45f), forma)
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(listOf(Color(0xE80B2030), Color(0xE807131E))),
                    forma
                )
                .padding(horizontal = 16.dp, vertical = 13.dp)
        ) {
            Text(
                "DICTÁ LA TAREA DESPUÉS DE LA SEÑAL",
                color = Color(0xFF70F5FF),
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.1.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Ejemplo: “Llamar a Pedro a las 15:30”",
                color = TitanioTexto,
                fontSize = 10.sp
            )
            Text(
                "Se guardará automáticamente, sin confirmaciones de voz",
                color = TitanioTextoSecundario,
                fontSize = 9.sp
            )
        }
    }
}

@Composable
private fun CabeceraModuloTitanio(
    titulo: String,
    subtitulo: String,
    cantidad: Int,
    onVolver: () -> Unit,
    onNuevo: (() -> Unit)? = null
) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onVolver) {
                Text("‹ INICIO", color = TitanioAzul, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.weight(1f))
            Surface(color = Color(0xFF10283A), shape = RoundedCornerShape(50)) {
                Text(
                    cantidad.toString().padStart(2, '0'),
                    color = TitanioAzul,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
        Text(titulo, color = TitanioTexto, fontSize = 28.sp, fontWeight = FontWeight.Black)
        Text(subtitulo, color = TitanioTextoSecundario, fontSize = 12.sp)
        if (onNuevo != null) {
            Spacer(Modifier.height(12.dp))
            Surface(
                onClick = onNuevo,
                color = Color(0xFF0A3850),
                shape = RoundedCornerShape(15.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = 48.dp)
                    .semantics {
                        contentDescription = "Crear un nuevo registro en $titulo"
                        role = Role.Button
                    }
                    .border(1.dp, TitanioAzul, RoundedCornerShape(15.dp))
            ) {
                Text(
                    "+ NUEVO REGISTRO",
                    color = Color(0xFF70E7FF),
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(13.dp)
                )
            }
        }
    }
}

@Composable
private fun BuscadorModuloTitanio(valor: String, onCambio: (String) -> Unit) {
    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        label = { Text("Buscar") },
        placeholder = { Text("Escribí un nombre, dato o estado") },
        singleLine = true,
        textStyle = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium),
        colors = coloresCampoTitanio(),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun EstadoVacioTitanio(texto: String) {
    Surface(
        color = Color(0xFF0C1B28),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFF38566B), RoundedCornerShape(18.dp))
    ) {
        Text(
            texto,
            color = TitanioTextoSecundario,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(25.dp)
        )
    }
}

@Composable
private fun ConfirmarEliminacionTitanio(
    nombre: String?,
    onCancelar: () -> Unit,
    onConfirmar: () -> Unit
) {
    if (nombre == null) return
    AlertDialog(
        onDismissRequest = onCancelar,
        containerColor = Color(0xFF0A1825),
        title = { Text("ELIMINAR REGISTRO", color = TitanioTexto, fontWeight = FontWeight.Black) },
        text = { Text("¿Querés eliminar $nombre? Esta acción no se puede deshacer.", color = TitanioTextoSecundario) },
        dismissButton = { TextButton(onClick = onCancelar) { Text("CANCELAR") } },
        confirmButton = {
            TextButton(onClick = onConfirmar) { Text("ELIMINAR", color = Color(0xFFFF596D)) }
        }
    )
}

private data class ContactoAgenda(val nombre: String, val telefono: String)

private fun leerContactosDelTelefono(context: Context): List<ContactoAgenda> {
    if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
        return emptyList()
    }
    val proyeccion = arrayOf(
        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
        ContactsContract.CommonDataKinds.Phone.NUMBER
    )
    return runCatching {
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            proyeccion,
            null,
            null,
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} COLLATE NOCASE ASC"
        )?.use { cursor ->
            val indiceNombre = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val indiceTelefono = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
            buildList {
                val vistos = mutableSetOf<String>()
                while (cursor.moveToNext()) {
                    val nombre = cursor.getString(indiceNombre).orEmpty().trim()
                    val telefono = cursor.getString(indiceTelefono).orEmpty().trim()
                    val clave = "${nombre.lowercase()}|${telefono.filter(Char::isDigit)}"
                    if (nombre.isNotBlank() && telefono.isNotBlank() && vistos.add(clave)) {
                        add(ContactoAgenda(nombre, telefono))
                    }
                }
            }
        }.orEmpty()
    }.getOrDefault(emptyList())
}

private fun abrirWhatsApp(context: Context, telefono: String) {
    val numero = telefono.filter(Char::isDigit)
    if (numero.isBlank()) return
    val intent = Intent(
        Intent.ACTION_VIEW,
        android.net.Uri.parse("https://api.whatsapp.com/send?phone=$numero")
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

@Composable
private fun PantallaClientesTitanio(
    clientes: List<Cliente>,
    clientesUnificados: List<ClienteUnificado>,
    filtro: String,
    onFiltroChange: (String) -> Unit,
    equipos: List<Equipo>,
    trabajos: List<TrabajoVista>,
    facturas: List<Factura>,
    movimientos: List<MovimientoFinanciero>,
    clienteDetalleId: Int?,
    equipoDetalleId: Int?,
    onSeleccionarCliente: (Int) -> Unit,
    onSeleccionarEquipo: (Int) -> Unit,
    onVolverDetalle: () -> Unit,
    onVolver: () -> Unit,
    onGuardar: (Cliente) -> Unit,
    onEliminar: (Int) -> Unit,
    onGuardarEquipo: (Equipo) -> Unit,
    onGuardarFactura: (Factura) -> Unit,
    onCrearTrabajoEquipo: (TrabajoTecnicoNuevo) -> Unit
) {
    val clienteDetalle = clientesUnificados.firstOrNull { it.id == clienteDetalleId }
    val equipoDetalle = equipos.firstOrNull { it.id == equipoDetalleId }
    if (clienteDetalle != null && equipoDetalle != null) {
        DetalleEquipoClienteTitanio(
            cliente = Cliente(clienteDetalle.id, clienteDetalle.nombre, clienteDetalle.telefono),
            equipo = equipoDetalle,
            trabajos = trabajos.filter {
                it.cliente.equals(clienteDetalle.nombre, true) && it.equipo.equals(equipoDetalle.nombre, true)
            },
            onVolver = onVolverDetalle,
            onCrearTrabajo = onCrearTrabajoEquipo
        )
        return
    }
    if (clienteDetalle != null) {
        DetalleClienteTitanio(
            cliente = Cliente(
                id = clienteDetalle.id,
                nombre = clienteDetalle.nombre,
                telefono = clienteDetalle.telefono,
                direccion = clienteDetalle.direccion,
                notas = clienteDetalle.notas,
                empresa = clienteDetalle.empresa,
                cuitDni = clienteDetalle.cuitDni,
                condicionFiscal = clienteDetalle.condicionFiscal
            ),
            equipos = equipos.filter { it.cliente.equals(clienteDetalle.nombre, true) },
            trabajosGenerales = trabajos.filter {
                it.cliente.equals(clienteDetalle.nombre, true) && it.equipo.isBlank()
            },
            facturas = facturas.filter { it.cliente.equals(clienteDetalle.nombre, true) },
            movimientos = movimientos.filter { it.concepto.contains(clienteDetalle.nombre, ignoreCase = true) },
            onVolver = onVolverDetalle,
            onSeleccionarEquipo = onSeleccionarEquipo,
            onGuardarEquipo = onGuardarEquipo,
            onGuardarFactura = onGuardarFactura
        )
        return
    }
    val context = LocalContext.current
    var permisoContactos by remember {
        mutableStateOf(context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED)
    }
    var contactosAgenda by remember { mutableStateOf<List<ContactoAgenda>>(emptyList()) }
    val solicitarContactos = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
        permisoContactos = concedido
    }
    LaunchedEffect(permisoContactos) {
        contactosAgenda = if (permisoContactos) {
            withContext(Dispatchers.IO) { leerContactosDelTelefono(context) }
        } else emptyList()
    }
    var filtro by remember { mutableStateOf("") }
    var editor by remember { mutableStateOf<Cliente?>(null) }
    var eliminar by remember { mutableStateOf<Cliente?>(null) }
    val visibles = clientes.filter {
        filtro.isBlank() || listOf(
            it.nombre, it.telefono, it.direccion, it.notas,
            it.empresa, it.cuitDni, it.condicionFiscal
        )
            .any { campo -> campo.contains(filtro, ignoreCase = true) }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            CabeceraModuloTitanio(
                titulo = "Clientes",
                subtitulo = "Lista unificada de taller y agenda",
                cantidad = clientesUnificados.size,
                onVolver = onVolver,
                onNuevo = {
                    editor = Cliente(0, "")
                    if (!permisoContactos) solicitarContactos.launch(Manifest.permission.READ_CONTACTS)
                }
            )
        }
        item { BuscadorModuloTitanio(filtro, onCambio = onFiltroChange) }
        if (clientesUnificados.isEmpty()) item { EstadoVacioTitanio("No hay clientes para mostrar") }
        items(clientesUnificados.size, key = { "cu-${clientesUnificados[it].id}-${clientesUnificados[it].nombre}" }) { indice ->
            val cliente = clientesUnificados[indice]
            Surface(
                onClick = { onSeleccionarCliente(cliente.id) },
                color = if (cliente.esDeAgenda) Color(0xFF07111A) else Color(0xFF0C1B28),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, if (cliente.esDeAgenda) Color(0xFF233647) else Color(0xFF36546A), RoundedCornerShape(18.dp))
            ) {
                Column(Modifier.padding(15.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(cliente.nombre, color = TitanioTexto, fontWeight = FontWeight.Black, fontSize = 16.sp)
                                if (cliente.esDeAgenda) {
                                    Spacer(Modifier.width(8.dp))
                                    Surface(color = TitanioAzul.copy(.15f), shape = RoundedCornerShape(4.dp)) {
                                        Text("AGENDA", color = TitanioAzul, fontSize = 7.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                                    }
                                }
                            }
                            if (cliente.empresa.isNotBlank()) Text(cliente.empresa, color = TitanioTexto, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            if (cliente.telefono.isNotBlank()) Text(cliente.telefono, color = TitanioAzul, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            if (cliente.ultimoServicio.isNotBlank()) {
                                Text("Último: ${cliente.ultimoServicio} (${cliente.fechaUltimoServicio})", color = Color(0xFF42E8B1), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            } else {
                                Text("Sin servicios registrados", color = TitanioTextoSecundario, fontSize = 9.sp)
                            }
                        }
                        
                        Row {
                            if (cliente.telefono.isNotBlank()) {
                                Surface(
                                    onClick = { abrirWhatsApp(context, cliente.telefono) },
                                    color = Color(0xFF123B31),
                                    shape = CircleShape,
                                    modifier = Modifier.size(36.dp).border(1.dp, Color(0xFF42E8B1), CircleShape)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("WA", color = Color(0xFF42E8B1), fontSize = 10.sp, fontWeight = FontWeight.Black)
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    onClick = { 
                                        runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:${cliente.telefono}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                    },
                                    color = TitanioAzul.copy(.15f),
                                    shape = CircleShape,
                                    modifier = Modifier.size(36.dp).border(1.dp, TitanioAzul, CircleShape)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("TEL", color = TitanioAzul, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                    }
                                }
                            }
                        }
                    }
                    if (!cliente.esDeAgenda) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { editor = Cliente(cliente.id, cliente.nombre, cliente.telefono, cliente.direccion, cliente.notas, cliente.empresa, cliente.cuitDni, cliente.condicionFiscal) }) { Text("EDITAR", color = TitanioAzul, fontSize = 9.sp) }
                            TextButton(onClick = { eliminar = Cliente(cliente.id, cliente.nombre) }) { Text("BORRAR", color = Color(0xFFFF7181), fontSize = 9.sp) }
                        }
                    } else {
                        TextButton(onClick = { onSeleccionarCliente(cliente.id) }, modifier = Modifier.align(Alignment.End)) {
                            Text("VINCULAR AL TALLER ›", color = TitanioAzul, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }
    }
    editor?.let { original ->
        var nombre by remember(original) { mutableStateOf(original.nombre) }
        var telefono by remember(original) { mutableStateOf(original.telefono) }
        var direccion by remember(original) { mutableStateOf(original.direccion) }
        var notas by remember(original) { mutableStateOf(original.notas) }
        var empresa by remember(original) { mutableStateOf(original.empresa) }
        var cuitDni by remember(original) { mutableStateOf(original.cuitDni) }
        var condicionFiscal by remember(original) { mutableStateOf(original.condicionFiscal) }
        val consultaAgenda = (if (telefono.isNotBlank()) telefono else nombre).trim()
        val sugerencias = remember(consultaAgenda, contactosAgenda) {
            if (consultaAgenda.length < 2) emptyList()
            else {
                val numerosBuscados = consultaAgenda.filter(Char::isDigit)
                contactosAgenda.filter {
                    it.nombre.contains(consultaAgenda, ignoreCase = true) ||
                        (numerosBuscados.isNotEmpty() && it.telefono.filter(Char::isDigit).contains(numerosBuscados))
                }.take(3)
            }
        }
        val elegirContacto = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { resultado ->
            val uri = resultado.data?.data ?: return@rememberLauncherForActivityResult
            context.contentResolver.query(
                uri,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    nombre = cursor.getString(0).orEmpty()
                    telefono = cursor.getString(1).orEmpty()
                }
            }
        }
        AlertDialog(
            onDismissRequest = { editor = null },
            containerColor = Color(0xFF0A1825),
            title = { Text(if (original.id == 0) "NUEVO CLIENTE" else "EDITAR CLIENTE", color = TitanioTexto, fontWeight = FontWeight.Black) },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(
                        onClick = {
                            elegirContacto.launch(
                                Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
                            )
                        }
                    ) {
                        Text("ELEGIR DE GOOGLE / CONTACTOS", color = TitanioAzul, fontWeight = FontWeight.Black)
                    }
                    OutlinedTextField(nombre, { nombre = it }, label = { Text("Nombre *") }, textStyle = TextStyle(fontSize = 15.sp), colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(telefono, { telefono = it }, label = { Text("Teléfono") }, textStyle = TextStyle(fontSize = 15.sp), colors = coloresCampoTitanio(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
                    sugerencias.forEach { contacto ->
                        Surface(
                            onClick = {
                                nombre = contacto.nombre
                                telefono = contacto.telefono
                            },
                            color = Color(0xFF102536),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().border(1.dp, TitanioAzul.copy(.45f), RoundedCornerShape(12.dp))
                        ) {
                            Column(Modifier.padding(horizontal = 11.dp, vertical = 7.dp)) {
                                Text(contacto.nombre, color = TitanioTexto, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text(contacto.telefono, color = TitanioAzul, fontSize = 11.sp)
                            }
                        }
                    }
                    if (!permisoContactos) {
                        TextButton(onClick = { solicitarContactos.launch(Manifest.permission.READ_CONTACTS) }) {
                            Text("ACTIVAR SUGERENCIAS DE LA AGENDA", color = TitanioTextoSecundario, fontSize = 10.sp)
                        }
                    }
                    OutlinedTextField(direccion, { direccion = it }, label = { Text("Dirección") }, textStyle = TextStyle(fontSize = 15.sp), colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(empresa, { empresa = it }, label = { Text("Empresa") }, textStyle = TextStyle(fontSize = 15.sp), colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(cuitDni, { cuitDni = it }, label = { Text("CUIT / DNI") }, textStyle = TextStyle(fontSize = 15.sp), colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(condicionFiscal, { condicionFiscal = it }, label = { Text("Condición fiscal") }, placeholder = { Text("Consumidor final, monotributo…") }, textStyle = TextStyle(fontSize = 15.sp), colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(notas, { notas = it }, label = { Text("Notas") }, textStyle = TextStyle(fontSize = 15.sp), colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                }
            },
            dismissButton = { TextButton(onClick = { editor = null }) { Text("CANCELAR") } },
            confirmButton = {
                TextButton(
                    enabled = nombre.isNotBlank(),
                    onClick = {
                        onGuardar(
                            original.copy(
                                nombre = nombre.trim(),
                                telefono = telefono.trim(),
                                direccion = direccion.trim(),
                                notas = notas.trim(),
                                empresa = empresa.trim(),
                                cuitDni = cuitDni.trim(),
                                condicionFiscal = condicionFiscal.trim()
                            )
                        )
                        editor = null
                    }
                ) { Text("GUARDAR", color = TitanioAzul, fontWeight = FontWeight.Black) }
            }
        )
    }
    ConfirmarEliminacionTitanio(
        nombre = eliminar?.nombre,
        onCancelar = { eliminar = null },
        onConfirmar = {
            eliminar?.let { onEliminar(it.id) }
            eliminar = null
        }
    )
}

@Composable
private fun DetalleClienteTitanio(
    cliente: Cliente,
    equipos: List<Equipo>,
    trabajosGenerales: List<TrabajoVista>,
    facturas: List<Factura>,
    movimientos: List<MovimientoFinanciero>,
    onVolver: () -> Unit,
    onSeleccionarEquipo: (Int) -> Unit,
    onGuardarEquipo: (Equipo) -> Unit,
    onGuardarFactura: (Factura) -> Unit
) {
    val context = LocalContext.current
    var nuevoEquipo by remember(cliente.id) { mutableStateOf(false) }
    var facturaPago by remember(cliente.id) { mutableStateOf<Factura?>(null) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            CabeceraModuloTitanio(
                titulo = cliente.nombre,
                subtitulo = listOf(cliente.empresa, cliente.telefono, cliente.direccion).filter(String::isNotBlank).joinToString(" · ").ifBlank { "Ficha del cliente" },
                cantidad = equipos.size,
                onVolver = onVolver,
                onNuevo = { nuevoEquipo = true }
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    onClick = { 
                        runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:${cliente.telefono}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    },
                    color = TitanioAzul.copy(.15f),
                    shape = RoundedCornerShape(15.dp),
                    modifier = Modifier.weight(1f).border(1.dp, TitanioAzul, RoundedCornerShape(15.dp))
                ) {
                    Text("LLAMAR", color = TitanioAzul, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, modifier = Modifier.padding(13.dp))
                }
                Surface(
                    onClick = { abrirWhatsApp(context, cliente.telefono) },
                    color = Color(0xFF123B31),
                    shape = RoundedCornerShape(15.dp),
                    modifier = Modifier.weight(1f).border(1.dp, Color(0xFF42E8B1), RoundedCornerShape(15.dp))
                ) {
                    Text("WHATSAPP", color = Color(0xFF42E8B1), fontWeight = FontWeight.Black, textAlign = TextAlign.Center, modifier = Modifier.padding(13.dp))
                }
            }
        }
        if (cliente.cuitDni.isNotBlank() || cliente.condicionFiscal.isNotBlank()) {
            item {
                Text(
                    listOf(cliente.cuitDni, cliente.condicionFiscal).filter(String::isNotBlank).joinToString(" · "),
                    color = TitanioTextoSecundario,
                    fontSize = 11.sp
                )
            }
        }
        item {
            Surface(
                onClick = { nuevoEquipo = true },
                color = TitanioAzul.copy(.13f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, TitanioAzul, RoundedCornerShape(16.dp))
            ) {
                Text(
                    "+  AÑADIR EQUIPO NUEVO",
                    color = TitanioAzul,
                    fontWeight = FontWeight.Black,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(15.dp)
                )
            }
        }
        item { Text("HISTORIAL UNIFICADO", color = TitanioAzul, fontWeight = FontWeight.Black, fontSize = 10.sp, letterSpacing = 1.4.sp) }
        
        if (facturas.isEmpty() && movimientos.isEmpty() && trabajosGenerales.isEmpty() && equipos.isEmpty()) {
            item { EstadoVacioTitanio("Sin historial registrado") }
        }

        items(facturas.size, key = { "pago-${facturas[it].id}" }) { indice ->
            val factura = facturas[indice]
            val entregado = if (factura.cobrada) factura.importe else factura.entregado.coerceIn(0.0, factura.importe)
            val saldo = (factura.importe - entregado).coerceAtLeast(0.0)
            Surface(
                onClick = { facturaPago = factura },
                color = Color(0xFF0C1B28),
                shape = RoundedCornerShape(17.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, if (saldo == 0.0) Color(0xFF42E8B1) else Color(0xFFFFC867), RoundedCornerShape(17.dp))
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(factura.concepto, color = TitanioTexto, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                        if (saldo == 0.0) Text("✓ PAGADO", color = Color(0xFF42E8B1), fontWeight = FontWeight.Black, fontSize = 11.sp)
                    }
                    if (saldo > 0.0) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ResumenImporteTitanio("ENTREGÓ", entregado, TitanioAzul, Modifier.weight(1f))
                            ResumenImporteTitanio("SALDO", saldo, Color(0xFFFFC867), Modifier.weight(1f))
                        }
                    }
                    Text("${factura.vencimiento} · Total: ${importeArgentino(factura.importe)}", color = TitanioTextoSecundario, fontSize = 9.sp)
                }
            }
        }

        items(movimientos.size, key = { "mov-${movimientos[it].id}" }) { indice ->
            val mov = movimientos[indice]
            val color = if (mov.tipo == TipoMovimientoFinanciero.INGRESO) Color(0xFF4AAEFF) else Color(0xFFFF6276)
            Surface(color = Color(0xFF0A1825), shape = RoundedCornerShape(14.dp)) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (mov.tipo == TipoMovimientoFinanciero.INGRESO) "+" else "−", color = color, fontSize = 18.sp, fontWeight = FontWeight.Black)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(mov.concepto, color = TitanioTexto, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(mov.fecha, color = TitanioTextoSecundario, fontSize = 9.sp)
                    }
                    Text(importeArgentino(mov.importe), color = color, fontSize = 11.sp, fontWeight = FontWeight.Black)
                }
            }
        }

        if (trabajosGenerales.isNotEmpty()) {
            items(trabajosGenerales.size, key = { "general-${trabajosGenerales[it].id}" }) { indice ->
                TrabajoEquipoFilaTitanio(trabajosGenerales[indice])
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
        item { Text("EQUIPOS REGISTRADOS", color = TitanioTextoSecundario, fontWeight = FontWeight.Black, fontSize = 10.sp, letterSpacing = 1.4.sp) }
        items(equipos.size, key = { "eq-${equipos[it].id}" }) { indice ->
            val equipo = equipos[indice]
            Surface(
                onClick = { onSeleccionarEquipo(equipo.id) },
                color = Color(0xFF0C1B28),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, TitanioAzul.copy(.65f), RoundedCornerShape(18.dp))
            ) {
                Column(Modifier.padding(15.dp)) {
                    Text(equipo.nombre, color = TitanioTexto, fontWeight = FontWeight.Black, fontSize = 16.sp)
                    Text(listOf(equipo.marcaModelo, equipo.serie).filter(String::isNotBlank).joinToString(" · ").ifBlank { "Sin datos técnicos" }, color = TitanioTextoSecundario, fontSize = 11.sp)
                    Text("VER HISTORIAL TÉCNICO  ›", color = TitanioAzul, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                }
            }
        }
    }

    if (nuevoEquipo) {
        var nombre by remember { mutableStateOf("") }
        var marcaModelo by remember { mutableStateOf("") }
        var serie by remember { mutableStateOf("") }
        var estado by remember { mutableStateOf("En servicio") }
        var refrigerante by remember { mutableStateOf("") }
        var ubicacion by remember { mutableStateOf("") }
        var fechaInstalacion by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { nuevoEquipo = false },
            containerColor = Color(0xFF0A1825),
            title = { Text("NUEVO EQUIPO", color = TitanioTexto, fontWeight = FontWeight.Black) },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 500.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text("Cliente: ${cliente.nombre}", color = TitanioAzul, fontWeight = FontWeight.Bold)
                    OutlinedTextField(nombre, { nombre = it }, label = { Text("Equipo *") }, colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(marcaModelo, { marcaModelo = it }, label = { Text("Marca y modelo") }, colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(serie, { serie = it }, label = { Text("Serie") }, colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(estado, { estado = it }, label = { Text("Estado") }, colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(refrigerante, { refrigerante = it }, label = { Text("Refrigerante") }, placeholder = { Text("R410A, R32…") }, colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(ubicacion, { ubicacion = it }, label = { Text("Ubicación del equipo") }, colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(fechaInstalacion, { fechaInstalacion = it }, label = { Text("Fecha de instalación") }, placeholder = { Text("dd/mm/aaaa") }, colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                }
            },
            dismissButton = { TextButton(onClick = { nuevoEquipo = false }) { Text("CANCELAR") } },
            confirmButton = {
                TextButton(enabled = nombre.isNotBlank(), onClick = {
                    onGuardarEquipo(
                        Equipo(
                            id = 0,
                            nombre = nombre.trim(),
                            cliente = cliente.nombre,
                            marcaModelo = marcaModelo.trim(),
                            serie = serie.trim(),
                            estado = estado.trim().ifBlank { "En servicio" },
                            refrigerante = refrigerante.trim().uppercase(),
                            ubicacion = ubicacion.trim(),
                            fechaInstalacion = fechaInstalacion.trim()
                        )
                    )
                    nuevoEquipo = false
                }) { Text("GUARDAR", color = TitanioAzul, fontWeight = FontWeight.Black) }
            }
        )
    }
    facturaPago?.let { factura ->
        var entregaTexto by remember(factura.id, factura.entregado) {
            mutableStateOf(if (factura.entregado > 0.0) factura.entregado.toString() else "")
        }
        val entrega = entregaTexto.replace(',', '.').toDoubleOrNull()
        AlertDialog(
            onDismissRequest = { facturaPago = null },
            containerColor = Color(0xFF0A1825),
            title = { Text("REGISTRAR PAGO", color = TitanioTexto, fontWeight = FontWeight.Black) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(factura.concepto, color = TitanioAzul, fontWeight = FontWeight.Bold)
                    Text("Total: ${importeArgentino(factura.importe)}", color = TitanioTexto)
                    OutlinedTextField(
                        value = entregaTexto,
                        onValueChange = { entregaTexto = it },
                        label = { Text("Entregó") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = coloresCampoTitanio(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    entrega?.let {
                        Text("Saldo: ${importeArgentino((factura.importe - it).coerceAtLeast(0.0))}", color = Color(0xFFFFC867), fontWeight = FontWeight.Black)
                    }
                }
            },
            dismissButton = { TextButton(onClick = { facturaPago = null }) { Text("CANCELAR") } },
            confirmButton = {
                TextButton(enabled = entrega != null && entrega >= 0.0, onClick = {
                    val entregadoFinal = (entrega ?: 0.0).coerceIn(0.0, factura.importe)
                    onGuardarFactura(factura.copy(entregado = entregadoFinal, cobrada = entregadoFinal >= factura.importe))
                    facturaPago = null
                }) { Text("GUARDAR", color = TitanioAzul, fontWeight = FontWeight.Black) }
            }
        )
    }
}

@Composable
private fun DetalleEquipoClienteTitanio(
    cliente: Cliente,
    equipo: Equipo,
    trabajos: List<TrabajoVista>,
    onVolver: () -> Unit,
    onCrearTrabajo: (TrabajoTecnicoNuevo) -> Unit
) {
    var agendar by remember(equipo.id) { mutableStateOf(false) }
    var descripcion by remember(equipo.id) { mutableStateOf("") }
    var fecha by remember(equipo.id) { mutableStateOf("") }
    var hora by remember(equipo.id) { mutableStateOf("") }
    var presionAlta by remember(equipo.id) { mutableStateOf("") }
    var presionBaja by remember(equipo.id) { mutableStateOf("") }
    var refrigerante by remember(equipo.id) { mutableStateOf(equipo.refrigerante) }
    var cargaKg by remember(equipo.id) { mutableStateOf("") }
    var repuestos by remember(equipo.id) { mutableStateOf("") }
    var manoObra by remember(equipo.id) { mutableStateOf("") }
    var total by remember(equipo.id) { mutableStateOf("") }
    val dictarInforme = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { resultado ->
        val texto = resultado.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
            ?.trim()
            .orEmpty()
        if (texto.isNotBlank()) {
            descripcion = texto
            val datos = AnalizadorTecnico.analizar(texto)
            if (datos.presionAlta.isNotBlank()) presionAlta = datos.presionAlta
            if (datos.presionBaja.isNotBlank()) presionBaja = datos.presionBaja
            if (datos.refrigerante.isNotBlank()) refrigerante = datos.refrigerante
            if (datos.cargaRefrigeranteKg > 0.0) cargaKg = datos.cargaRefrigeranteKg.toString()
            if (datos.repuestos.isNotBlank()) repuestos = datos.repuestos
            if (datos.manoDeObra > 0.0) manoObra = datos.manoDeObra.toString()
            if (datos.total > 0.0) total = datos.total.toString()
        }
    }
    val abrirEditorTrabajo = {
        descripcion = ""
        fecha = ""
        hora = ""
        presionAlta = ""
        presionBaja = ""
        refrigerante = equipo.refrigerante
        cargaKg = ""
        repuestos = ""
        manoObra = ""
        total = ""
        agendar = true
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            CabeceraModuloTitanio(
                titulo = equipo.nombre,
                subtitulo = "${cliente.nombre} · ${equipo.estado}",
                cantidad = trabajos.size,
                onVolver = onVolver,
                onNuevo = abrirEditorTrabajo
            )
        }
        item {
            Surface(color = Color(0xFF0C1B28), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().border(1.dp, TitanioAzul.copy(.55f), RoundedCornerShape(18.dp))) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("DATOS DEL EQUIPO", color = TitanioAzul, fontWeight = FontWeight.Black, fontSize = 10.sp)
                    if (equipo.marcaModelo.isNotBlank()) Text(equipo.marcaModelo, color = TitanioTexto, fontWeight = FontWeight.Bold)
                    if (equipo.serie.isNotBlank()) Text("Serie: ${equipo.serie}", color = TitanioTextoSecundario, fontSize = 11.sp)
                    if (equipo.refrigerante.isNotBlank()) Text("Refrigerante: ${equipo.refrigerante}", color = TitanioTextoSecundario, fontSize = 11.sp)
                    if (equipo.ubicacion.isNotBlank()) Text("Ubicación: ${equipo.ubicacion}", color = TitanioTextoSecundario, fontSize = 11.sp)
                    if (equipo.fechaInstalacion.isNotBlank()) Text("Instalado: ${equipo.fechaInstalacion}", color = TitanioTextoSecundario, fontSize = 11.sp)
                }
            }
        }
        item {
            Surface(onClick = abrirEditorTrabajo, color = TitanioAzul.copy(.13f), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().border(1.dp, TitanioAzul, RoundedCornerShape(16.dp))) {
                Text("+  AGENDAR TRABAJO EN ESTE EQUIPO", color = TitanioAzul, fontWeight = FontWeight.Black, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(15.dp))
            }
        }
        item { Text("HISTORIAL DEL EQUIPO", color = TitanioTextoSecundario, fontWeight = FontWeight.Black, fontSize = 10.sp, letterSpacing = 1.4.sp) }
        if (trabajos.isEmpty()) item { EstadoVacioTitanio("Todavía no hay trabajos agendados en este equipo") }
        items(trabajos.size, key = { trabajos[it].id }) { indice -> TrabajoEquipoFilaTitanio(trabajos[indice]) }
    }
    if (agendar) {
        AlertDialog(
            onDismissRequest = { agendar = false },
            containerColor = Color(0xFF0A1825),
            title = { Text("NUEVO TRABAJO", color = TitanioTexto, fontWeight = FontWeight.Black) },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 540.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text("${cliente.nombre} · ${equipo.nombre}", color = TitanioAzul, fontWeight = FontWeight.Bold)
                    TextButton(
                        onClick = {
                            dictarInforme.launch(
                                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-AR")
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Dictá trabajo, presiones, refrigerante, repuestos e importes")
                                }
                            )
                        }
                    ) {
                        Text("MIC  DICTAR INFORME TÉCNICO", color = TitanioAzul, fontWeight = FontWeight.Black)
                    }
                    OutlinedTextField(descripcion, { descripcion = it }, label = { Text("Trabajo *") }, colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(fecha, { fecha = it }, label = { Text("Fecha") }, placeholder = { Text("dd/mm/aaaa") }, colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(hora, { hora = it }, label = { Text("Hora") }, placeholder = { Text("HH:mm") }, colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                    Text("FICHA TÉCNICA", color = TitanioAzul, fontWeight = FontWeight.Black, fontSize = 10.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        OutlinedTextField(presionAlta, { presionAlta = it }, label = { Text("Alta") }, placeholder = { Text("250 psi") }, colors = coloresCampoTitanio(), modifier = Modifier.weight(1f))
                        OutlinedTextField(presionBaja, { presionBaja = it }, label = { Text("Baja") }, placeholder = { Text("65 psi") }, colors = coloresCampoTitanio(), modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        OutlinedTextField(refrigerante, { refrigerante = it }, label = { Text("Refrigerante") }, placeholder = { Text("R410A") }, colors = coloresCampoTitanio(), modifier = Modifier.weight(1f))
                        OutlinedTextField(cargaKg, { cargaKg = it }, label = { Text("Carga kg") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = coloresCampoTitanio(), modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(repuestos, { repuestos = it }, label = { Text("Repuestos utilizados") }, colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        OutlinedTextField(manoObra, { manoObra = it }, label = { Text("Mano de obra") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = coloresCampoTitanio(), modifier = Modifier.weight(1f))
                        OutlinedTextField(total, { total = it }, label = { Text("Total") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = coloresCampoTitanio(), modifier = Modifier.weight(1f))
                    }
                }
            },
            dismissButton = { TextButton(onClick = { agendar = false }) { Text("CANCELAR") } },
            confirmButton = {
                TextButton(enabled = descripcion.isNotBlank(), onClick = {
                    onCrearTrabajo(
                        TrabajoTecnicoNuevo(
                            cliente = cliente.nombre,
                            equipo = equipo.nombre,
                            descripcion = descripcion.trim(),
                            fecha = fecha.trim(),
                            hora = hora.trim().ifBlank { "Sin hora" },
                            datosTecnicos = DatosTecnicosTrabajo(
                                presionAlta = presionAlta.trim(),
                                presionBaja = presionBaja.trim(),
                                refrigerante = refrigerante.trim().uppercase(),
                                cargaRefrigeranteKg = cargaKg.replace(',', '.').toDoubleOrNull() ?: 0.0,
                                repuestos = repuestos.trim(),
                                manoDeObra = manoObra.replace(',', '.').toDoubleOrNull() ?: 0.0,
                                total = total.replace(',', '.').toDoubleOrNull() ?: 0.0
                            )
                        )
                    )
                    agendar = false
                }) { Text("AGENDAR", color = TitanioAzul, fontWeight = FontWeight.Black) }
            }
        )
    }
}

@Composable
private fun TrabajoEquipoFilaTitanio(trabajo: TrabajoVista) {
    Surface(color = Color(0xFF0C1B28), shape = RoundedCornerShape(15.dp), modifier = Modifier.fillMaxWidth().border(1.dp, if (trabajo.completada) Color(0xFF2E8067) else Color(0xFF36546A), RoundedCornerShape(15.dp))) {
        Column(Modifier.padding(13.dp)) {
            Text(trabajo.descripcion, color = TitanioTexto, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(listOf(trabajo.fecha, trabajo.hora).filter { it.isNotBlank() && it != "Sin hora" }.joinToString(" · ").ifBlank { "Sin fecha ni hora" }, color = TitanioTextoSecundario, fontSize = 10.sp)
            val datos = trabajo.datosTecnicos
            val lineaTecnica = listOf(
                datos.presionAlta.takeIf(String::isNotBlank)?.let { "Alta $it" },
                datos.presionBaja.takeIf(String::isNotBlank)?.let { "Baja $it" },
                datos.refrigerante.takeIf(String::isNotBlank),
                datos.cargaRefrigeranteKg.takeIf { it > 0.0 }?.let { "$it kg" }
            ).filterNotNull().joinToString(" · ")
            if (lineaTecnica.isNotBlank()) Text(lineaTecnica, color = TitanioAzul, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            if (datos.repuestos.isNotBlank()) Text("Repuestos: ${datos.repuestos}", color = TitanioTextoSecundario, fontSize = 10.sp)
            if (datos.manoDeObra > 0.0 || datos.total > 0.0) {
                Text(
                    listOf(
                        datos.manoDeObra.takeIf { it > 0.0 }?.let { "Mano de obra ${importeArgentino(it)}" },
                        datos.total.takeIf { it > 0.0 }?.let { "Total ${importeArgentino(it)}" }
                    ).filterNotNull().joinToString(" · "),
                    color = Color(0xFF42E8B1),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(if (trabajo.completada) "REALIZADO" else "PENDIENTE", color = if (trabajo.completada) Color(0xFF42E8B1) else Color(0xFFFFC867), fontWeight = FontWeight.Black, fontSize = 9.sp)
        }
    }
}

@Composable
private fun PantallaEquiposTitanio(
    equipos: List<Equipo>,
    clientes: List<Cliente>,
    onVolver: () -> Unit,
    onGuardar: (Equipo) -> Unit,
    onEliminar: (Int) -> Unit
) {
    var filtro by remember { mutableStateOf("") }
    var editor by remember { mutableStateOf<Equipo?>(null) }
    var eliminar by remember { mutableStateOf<Equipo?>(null) }
    val visibles = equipos.filter {
        filtro.isBlank() || listOf(
            it.nombre, it.cliente, it.marcaModelo, it.serie, it.estado,
            it.refrigerante, it.ubicacion, it.fechaInstalacion
        )
            .any { campo -> campo.contains(filtro, ignoreCase = true) }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            CabeceraModuloTitanio(
                titulo = "Equipos",
                subtitulo = "Inventario y estado técnico",
                cantidad = equipos.size,
                onVolver = onVolver,
                onNuevo = { editor = Equipo(0, "") }
            )
        }
        item { BuscadorModuloTitanio(filtro, onCambio = { filtro = it }) }
        if (visibles.isEmpty()) item { EstadoVacioTitanio("No hay equipos para mostrar") }
        items(visibles.size, key = { visibles[it].id }) { indice ->
            val equipo = visibles[indice]
            Surface(
                onClick = { editor = equipo },
                color = Color(0xFF0C1B28),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color(0xFF36546A), RoundedCornerShape(18.dp))
            ) {
                Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(equipo.nombre, color = TitanioTexto, fontWeight = FontWeight.Black, fontSize = 16.sp)
                        Text(equipo.cliente.ifBlank { "Sin cliente asignado" }, color = TitanioAzul, fontSize = 12.sp)
                        if (equipo.marcaModelo.isNotBlank()) Text(equipo.marcaModelo, color = TitanioTextoSecundario, fontSize = 11.sp)
                        Text(listOf(equipo.serie, equipo.estado).filter { it.isNotBlank() }.joinToString(" · "), color = TitanioTextoSecundario, fontSize = 10.sp)
                        if (equipo.refrigerante.isNotBlank() || equipo.ubicacion.isNotBlank()) {
                            Text(listOf(equipo.refrigerante, equipo.ubicacion).filter(String::isNotBlank).joinToString(" · "), color = TitanioAzul, fontSize = 10.sp)
                        }
                    }
                    TextButton(onClick = { eliminar = equipo }) { Text("BORRAR", color = Color(0xFFFF7181), fontSize = 9.sp) }
                }
            }
        }
    }
    editor?.let { original ->
        var nombre by remember(original) { mutableStateOf(original.nombre) }
        var cliente by remember(original) { mutableStateOf(original.cliente) }
        var marcaModelo by remember(original) { mutableStateOf(original.marcaModelo) }
        var serie by remember(original) { mutableStateOf(original.serie) }
        var estado by remember(original) { mutableStateOf(original.estado) }
        var refrigerante by remember(original) { mutableStateOf(original.refrigerante) }
        var ubicacion by remember(original) { mutableStateOf(original.ubicacion) }
        var fechaInstalacion by remember(original) { mutableStateOf(original.fechaInstalacion) }
        AlertDialog(
            onDismissRequest = { editor = null },
            containerColor = Color(0xFF0A1825),
            title = { Text(if (original.id == 0) "NUEVO EQUIPO" else "EDITAR EQUIPO", color = TitanioTexto, fontWeight = FontWeight.Black) },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 500.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    OutlinedTextField(nombre, { nombre = it }, label = { Text("Equipo *") }, textStyle = TextStyle(fontSize = 15.sp), colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(cliente, { cliente = it }, label = { Text("Cliente") }, placeholder = { Text(clientes.firstOrNull()?.nombre.orEmpty()) }, textStyle = TextStyle(fontSize = 15.sp), colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(marcaModelo, { marcaModelo = it }, label = { Text("Marca y modelo") }, textStyle = TextStyle(fontSize = 15.sp), colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(serie, { serie = it }, label = { Text("Serie") }, textStyle = TextStyle(fontSize = 15.sp), colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(estado, { estado = it }, label = { Text("Estado") }, textStyle = TextStyle(fontSize = 15.sp), colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(refrigerante, { refrigerante = it }, label = { Text("Refrigerante") }, placeholder = { Text("R410A, R32…") }, textStyle = TextStyle(fontSize = 15.sp), colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(ubicacion, { ubicacion = it }, label = { Text("Ubicación") }, textStyle = TextStyle(fontSize = 15.sp), colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(fechaInstalacion, { fechaInstalacion = it }, label = { Text("Fecha de instalación") }, placeholder = { Text("dd/mm/aaaa") }, textStyle = TextStyle(fontSize = 15.sp), colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                }
            },
            dismissButton = { TextButton(onClick = { editor = null }) { Text("CANCELAR") } },
            confirmButton = {
                TextButton(
                    enabled = nombre.isNotBlank(),
                    onClick = {
                        onGuardar(
                            original.copy(
                                nombre = nombre.trim(),
                                cliente = cliente.trim(),
                                marcaModelo = marcaModelo.trim(),
                                serie = serie.trim(),
                                estado = estado.trim().ifBlank { "En servicio" },
                                refrigerante = refrigerante.trim().uppercase(),
                                ubicacion = ubicacion.trim(),
                                fechaInstalacion = fechaInstalacion.trim()
                            )
                        )
                        editor = null
                    }
                ) { Text("GUARDAR", color = TitanioAzul, fontWeight = FontWeight.Black) }
            }
        )
    }
    ConfirmarEliminacionTitanio(
        nombre = eliminar?.nombre,
        onCancelar = { eliminar = null },
        onConfirmar = {
            eliminar?.let { onEliminar(it.id) }
            eliminar = null
        }
    )
}

private fun importeArgentino(importe: Double): String =
    NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-AR")).format(importe)

@Composable
private fun PantallaPresupuestosTitanio(
    presupuestos: List<Presupuesto>,
    clientes: List<Cliente>,
    iniciarEnHistorial: Boolean,
    onVolver: () -> Unit,
    onGuardar: (Presupuesto) -> Unit,
    onEliminar: (Int) -> Unit
) {
    var editor by remember { mutableStateOf<Presupuesto?>(null) }
    var eliminar by remember { mutableStateOf<Presupuesto?>(null) }
    var vistaPrevia by remember { mutableStateOf<Presupuesto?>(null) }
    var mostrarHistorial by remember(iniciarEnHistorial) { mutableStateOf(iniciarEnHistorial) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            CabeceraModuloTitanio(
                titulo = "Presupuestos",
                subtitulo = if (mostrarHistorial) "Historial de borradores" else "Crear un presupuesto nuevo",
                cantidad = if (mostrarHistorial) presupuestos.size else 0,
                onVolver = onVolver,
                onNuevo = {
                    editor = Presupuesto(
                        id = 0,
                        fecha = SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("es-AR")).format(Date())
                    )
                }
            )
        }
        if (!mostrarHistorial) {
            item {
                Surface(
                    onClick = {
                        editor = Presupuesto(
                            id = 0,
                            fecha = SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("es-AR")).format(Date())
                        )
                    },
                    color = TitanioAzul.copy(.14f),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, TitanioAzul, RoundedCornerShape(20.dp))
                ) {
                    Column(Modifier.padding(vertical = 28.dp, horizontal = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("+", color = TitanioAzul, fontSize = 34.sp, fontWeight = FontWeight.Black)
                        Text("NUEVO PRESUPUESTO", color = TitanioTexto, fontSize = 16.sp, fontWeight = FontWeight.Black)
                        Text("Dictar conceptos, calcular y preparar PDF", color = TitanioTextoSecundario, fontSize = 10.sp)
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { mostrarHistorial = true }) {
                        Text("HISTORIAL  (${presupuestos.size})", color = TitanioTextoSecundario, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        if (mostrarHistorial && presupuestos.isEmpty()) item { EstadoVacioTitanio("Todavía no hay presupuestos") }
        if (mostrarHistorial) item {
            TextButton(onClick = { mostrarHistorial = false }) {
                Text("‹ VOLVER A NUEVO PRESUPUESTO", color = TitanioAzul, fontSize = 10.sp, fontWeight = FontWeight.Black)
            }
        }
        if (mostrarHistorial) items(presupuestos.size, key = { presupuestos[it].id }) { indice ->
            val presupuesto = presupuestos[indice]
            Surface(
                onClick = { editor = presupuesto },
                color = Color(0xFF0C1B28),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, Color(0xFF36546A), RoundedCornerShape(18.dp))
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(presupuesto.cliente.ifBlank { "Sin cliente" }, color = TitanioTexto, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                        Text(presupuesto.fecha, color = TitanioAzul, fontSize = 10.sp)
                    }
                    if (presupuesto.equipo.isNotBlank()) Text(presupuesto.equipo, color = TitanioTextoSecundario, fontSize = 11.sp)
                    Text("${presupuesto.items.size} conceptos · ${importeArgentino(presupuesto.total)}", color = Color(0xFF42E8B1), fontWeight = FontWeight.Black, fontSize = 12.sp)
                    Row {
                        TextButton(onClick = { vistaPrevia = presupuesto }) { Text("VISTA PREVIA", color = TitanioAzul, fontSize = 9.sp) }
                        TextButton(onClick = { eliminar = presupuesto }) { Text("BORRAR", color = Color(0xFFFF7181), fontSize = 9.sp) }
                    }
                }
            }
        }
    }
    editor?.let { original ->
        EditorPresupuestoTitanio(
            original = original,
            clientes = clientes,
            onCerrar = { editor = null },
            onGuardar = {
                onGuardar(it)
                editor = null
            },
            onVistaPrevia = { vistaPrevia = it }
        )
    }
    vistaPrevia?.let { presupuesto ->
        VistaPreviaPresupuestoTitanio(presupuesto) { vistaPrevia = null }
    }
    ConfirmarEliminacionTitanio(
        nombre = eliminar?.let { "presupuesto de ${it.cliente.ifBlank { "cliente sin nombre" }}" },
        onCancelar = { eliminar = null },
        onConfirmar = {
            eliminar?.let { onEliminar(it.id) }
            eliminar = null
        }
    )
}

@Composable
private fun EditorPresupuestoTitanio(
    original: Presupuesto,
    clientes: List<Cliente>,
    onCerrar: () -> Unit,
    onGuardar: (Presupuesto) -> Unit,
    onVistaPrevia: (Presupuesto) -> Unit
) {
    var fecha by remember(original.id) { mutableStateOf(original.fecha) }
    var cliente by remember(original.id) { mutableStateOf(original.cliente) }
    var equipo by remember(original.id) { mutableStateOf(original.equipo) }
    var observaciones by remember(original.id) { mutableStateOf(original.observaciones) }
    var validez by remember(original.id) { mutableStateOf(original.validezDias.toString()) }
    var itemsPresupuesto by remember(original.id) { mutableStateOf(original.items) }
    var descripcion by remember { mutableStateOf("") }
    var cantidad by remember { mutableStateOf("1") }
    var precio by remember { mutableStateOf("") }
    val context = LocalContext.current
    val dictado = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { resultado ->
        val texto = resultado.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
            .orEmpty()
        if (texto.isNotBlank()) descripcion = texto
    }
    fun actual(): Presupuesto = original.copy(
        fecha = fecha.trim(),
        cliente = cliente.trim(),
        equipo = equipo.trim(),
        items = itemsPresupuesto,
        observaciones = observaciones.trim(),
        validezDias = validez.toIntOrNull()?.coerceAtLeast(1) ?: 15
    )
    AlertDialog(
        onDismissRequest = onCerrar,
        containerColor = Color(0xFF0A1825),
        title = { Text(if (original.id == 0) "NUEVO PRESUPUESTO" else "EDITAR PRESUPUESTO", color = TitanioTexto, fontWeight = FontWeight.Black) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                item { OutlinedTextField(fecha, { fecha = it }, label = { Text("Fecha") }, colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(cliente, { cliente = it }, label = { Text("Cliente") }, placeholder = { Text(clientes.firstOrNull()?.nombre.orEmpty()) }, colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(equipo, { equipo = it }, label = { Text("Equipo") }, colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth()) }
                item { HorizontalDivider(color = Color(0xFF36546A)) }
                item {
                    OutlinedTextField(descripcion, { descripcion = it }, label = { Text("Concepto o trabajo") }, colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        OutlinedTextField(cantidad, { cantidad = it }, label = { Text("Cantidad") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = coloresCampoTitanio(), modifier = Modifier.weight(.75f))
                        OutlinedTextField(precio, { precio = it }, label = { Text("Precio unitario") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = coloresCampoTitanio(), modifier = Modifier.weight(1.25f))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = {
                            runCatching {
                                dictado.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-AR")
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Decí el concepto del presupuesto")
                                })
                            }
                        }) { Text("🎙 DICTAR", color = TitanioAzul, fontWeight = FontWeight.Black) }
                        TextButton(
                            enabled = descripcion.isNotBlank(),
                            onClick = {
                                itemsPresupuesto = itemsPresupuesto + ItemPresupuesto(
                                    descripcion = descripcion.trim(),
                                    cantidad = cantidad.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 1.0,
                                    precioUnitario = precio.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                                )
                                descripcion = ""
                                cantidad = "1"
                                precio = ""
                            }
                        ) { Text("+ AGREGAR", color = Color(0xFF42E8B1), fontWeight = FontWeight.Black) }
                    }
                }
                items(itemsPresupuesto.size) { indice ->
                    val item = itemsPresupuesto[indice]
                    Surface(color = Color(0xFF102536), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(item.descripcion, color = TitanioTexto, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text("${item.cantidad} × ${importeArgentino(item.precioUnitario)} = ${importeArgentino(item.subtotal)}", color = TitanioTextoSecundario, fontSize = 9.sp)
                            }
                            TextButton(onClick = { itemsPresupuesto = itemsPresupuesto.filterIndexed { posicion, _ -> posicion != indice } }) { Text("QUITAR", color = Color(0xFFFF7181), fontSize = 8.sp) }
                        }
                    }
                }
                item { Text("TOTAL: ${importeArgentino(itemsPresupuesto.sumOf(ItemPresupuesto::subtotal))}", color = Color(0xFF42E8B1), fontWeight = FontWeight.Black, fontSize = 16.sp) }
                item { OutlinedTextField(validez, { validez = it.filter(Char::isDigit).take(3) }, label = { Text("Validez en días") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(observaciones, { observaciones = it }, label = { Text("Observaciones") }, colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth()) }
                item { TextButton(onClick = { onVistaPrevia(actual()) }) { Text("VER BORRADOR PARA PDF", color = TitanioAzul, fontWeight = FontWeight.Black) } }
            }
        },
        dismissButton = { TextButton(onClick = onCerrar) { Text("CANCELAR") } },
        confirmButton = { TextButton(onClick = { onGuardar(actual()) }) { Text("GUARDAR BORRADOR", color = TitanioAzul, fontWeight = FontWeight.Black) } }
    )
}

@Composable
private fun VistaPreviaPresupuestoTitanio(presupuesto: Presupuesto, onCerrar: () -> Unit) {
    val context = LocalContext.current
    var estadoPdf by remember(presupuesto) { mutableStateOf("") }
    val guardarPdf = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            estadoPdf = PresupuestoPdf.guardar(context, uri, presupuesto)
                .fold(
                    onSuccess = { "PDF guardado correctamente" },
                    onFailure = { "No se pudo guardar: ${it.message.orEmpty()}" }
                )
        }
    }
    AlertDialog(
        onDismissRequest = onCerrar,
        containerColor = Color(0xFFF7FAFC),
        title = { Text("TUNGSTENO POWER", color = Color(0xFF073A63), fontWeight = FontWeight.Black) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                item { Text("PRESUPUESTO", color = Color(0xFF0874B8), fontWeight = FontWeight.Black, fontSize = 18.sp) }
                item { Text("Fecha: ${presupuesto.fecha}\nCliente: ${presupuesto.cliente.ifBlank { "—" }}\nEquipo: ${presupuesto.equipo.ifBlank { "—" }}", color = Color(0xFF17364D), fontSize = 12.sp) }
                items(presupuesto.items.size) { indice ->
                    val item = presupuesto.items[indice]
                    Row(Modifier.fillMaxWidth()) {
                        Text("${item.cantidad} × ${item.descripcion}", color = Color(0xFF17364D), fontSize = 11.sp, modifier = Modifier.weight(1f))
                        Text(importeArgentino(item.subtotal), color = Color(0xFF17364D), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
                item { HorizontalDivider(color = Color(0xFF9BB2C2)) }
                item { Text("TOTAL: ${importeArgentino(presupuesto.total)}", color = Color(0xFF0874B8), fontWeight = FontWeight.Black, fontSize = 16.sp) }
                if (presupuesto.observaciones.isNotBlank()) item { Text("Observaciones: ${presupuesto.observaciones}", color = Color(0xFF17364D), fontSize = 10.sp) }
                item { Text("Validez: ${presupuesto.validezDias} días", color = Color(0xFF526B7C), fontSize = 9.sp) }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { guardarPdf.launch(PresupuestoPdf.nombreArchivo(presupuesto)) }) {
                            Text("GUARDAR PDF", color = Color(0xFF0874B8), fontSize = 9.sp, fontWeight = FontWeight.Black)
                        }
                        TextButton(onClick = {
                            estadoPdf = PresupuestoPdf.compartir(context, presupuesto)
                                .fold(
                                    onSuccess = { "" },
                                    onFailure = { "No se pudo compartir: ${it.message.orEmpty()}" }
                                )
                        }) {
                            Text("COMPARTIR", color = Color(0xFF0874B8), fontSize = 9.sp, fontWeight = FontWeight.Black)
                        }
                        TextButton(onClick = {
                            estadoPdf = PresupuestoPdf.imprimir(context, presupuesto)
                                .fold(
                                    onSuccess = { "" },
                                    onFailure = { "No se pudo imprimir: ${it.message.orEmpty()}" }
                                )
                        }) {
                            Text("IMPRIMIR", color = Color(0xFF0874B8), fontSize = 9.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
                if (estadoPdf.isNotBlank()) {
                    item { Text(estadoPdf, color = Color(0xFF0874B8), fontSize = 9.sp, fontWeight = FontWeight.Bold) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onCerrar) { Text("CERRAR", color = Color(0xFF0874B8), fontWeight = FontWeight.Black) } }
    )
}

@Composable
private fun PantallaFacturacionTitanio(
    facturas: List<Factura>,
    clientes: List<Cliente>,
    abrirHistorialPresupuestos: Boolean,
    abrirPresupuestosDirecto: Boolean,
    onVolver: () -> Unit,
    onGuardar: (Factura) -> Unit,
    onEliminar: (Int) -> Unit,
    onCambiarCobro: (Int, Boolean) -> Unit
) {
    val context = LocalContext.current
    var mostrarPresupuestos by remember(abrirHistorialPresupuestos, abrirPresupuestosDirecto) {
        mutableStateOf(abrirHistorialPresupuestos || abrirPresupuestosDirecto)
    }
    var presupuestos by remember { mutableStateOf(PresupuestosLocal.cargar(context)) }
    if (mostrarPresupuestos) {
        PantallaPresupuestosTitanio(
            presupuestos = presupuestos,
            clientes = clientes,
            iniciarEnHistorial = abrirHistorialPresupuestos,
            onVolver = { mostrarPresupuestos = false },
            onGuardar = { presupuesto ->
                presupuestos = if (presupuesto.id == 0) {
                    presupuestos + presupuesto.copy(id = (presupuestos.maxOfOrNull { it.id } ?: 0) + 1)
                } else presupuestos.map { if (it.id == presupuesto.id) presupuesto else it }
                PresupuestosLocal.guardar(context, presupuestos)
            },
            onEliminar = { id ->
                presupuestos = presupuestos.filterNot { it.id == id }
                PresupuestosLocal.guardar(context, presupuestos)
            }
        )
        return
    }
    var filtro by remember { mutableStateOf("") }
    var editor by remember { mutableStateOf<Factura?>(null) }
    var eliminar by remember { mutableStateOf<Factura?>(null) }
    val visibles = facturas.filter {
        filtro.isBlank() || listOf(it.cliente, it.concepto, it.vencimiento)
            .any { campo -> campo.contains(filtro, ignoreCase = true) }
    }
    val pendiente = facturas.filterNot { it.cobrada }.sumOf { it.importe }
    val cobrado = facturas.filter { it.cobrada }.sumOf { it.importe }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            CabeceraModuloTitanio(
                titulo = "Facturación",
                subtitulo = "Trabajos, pendientes y cobranzas",
                cantidad = facturas.size,
                onVolver = onVolver,
                onNuevo = { editor = Factura(0, "", "", 0.0) }
            )
        }
        item {
            Surface(
                onClick = { mostrarPresupuestos = true },
                color = TitanioAzul.copy(.13f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, TitanioAzul, RoundedCornerShape(16.dp))
            ) {
                Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("PRESUPUESTOS", color = TitanioTexto, fontWeight = FontWeight.Black, fontSize = 15.sp)
                        Text("Dictar, calcular y preparar PDF", color = TitanioTextoSecundario, fontSize = 10.sp)
                    }
                    Text("ABRIR  ›", color = TitanioAzul, fontWeight = FontWeight.Black, fontSize = 11.sp)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ResumenImporteTitanio("PENDIENTE", pendiente, Color(0xFFFFB74D), Modifier.weight(1f))
                ResumenImporteTitanio("COBRADO", cobrado, Color(0xFF42E8B1), Modifier.weight(1f))
            }
        }
        item { BuscadorModuloTitanio(filtro, onCambio = { filtro = it }) }
        if (visibles.isEmpty()) item { EstadoVacioTitanio("No hay facturas para mostrar") }
        items(visibles.size, key = { visibles[it].id }) { indice ->
            val factura = visibles[indice]
            Surface(
                onClick = { editor = factura },
                color = Color(0xFF0C1B28),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, if (factura.cobrada) Color(0xFF2E8067) else Color(0xFF6C5C36), RoundedCornerShape(18.dp))
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = factura.cobrada, onCheckedChange = { onCambiarCobro(factura.id, it) })
                    Column(Modifier.weight(1f)) {
                        Text(factura.concepto, color = TitanioTexto, fontWeight = FontWeight.Black, fontSize = 14.sp)
                        Text(factura.cliente.ifBlank { "Consumidor final" }, color = TitanioAzul, fontSize = 11.sp)
                        Text(
                            listOf(importeArgentino(factura.importe), factura.vencimiento).filter { it.isNotBlank() }.joinToString(" · "),
                            color = if (factura.cobrada) Color(0xFF42E8B1) else Color(0xFFFFC867),
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                    TextButton(onClick = { eliminar = factura }) { Text("BORRAR", color = Color(0xFFFF7181), fontSize = 9.sp) }
                }
            }
        }
    }
    editor?.let { original ->
        var cliente by remember(original) { mutableStateOf(original.cliente) }
        var concepto by remember(original) { mutableStateOf(original.concepto) }
        var importe by remember(original) { mutableStateOf(if (original.importe == 0.0) "" else original.importe.toString()) }
        var vencimiento by remember(original) { mutableStateOf(original.vencimiento) }
        val importeValido = importe.replace(',', '.').toDoubleOrNull()
        AlertDialog(
            onDismissRequest = { editor = null },
            containerColor = Color(0xFF0A1825),
            title = { Text(if (original.id == 0) "NUEVA FACTURA" else "EDITAR FACTURA", color = TitanioTexto, fontWeight = FontWeight.Black) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    OutlinedTextField(cliente, { cliente = it }, label = { Text("Cliente") }, placeholder = { Text(clientes.firstOrNull()?.nombre.orEmpty()) }, textStyle = TextStyle(fontSize = 15.sp), colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(concepto, { concepto = it }, label = { Text("Concepto *") }, textStyle = TextStyle(fontSize = 15.sp), colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(importe, { importe = it }, label = { Text("Importe *") }, textStyle = TextStyle(fontSize = 15.sp), colors = coloresCampoTitanio(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(vencimiento, { vencimiento = it }, label = { Text("Vencimiento") }, placeholder = { Text("Ejemplo: 20/08/2026") }, textStyle = TextStyle(fontSize = 15.sp), colors = coloresCampoTitanio(), modifier = Modifier.fillMaxWidth())
                }
            },
            dismissButton = { TextButton(onClick = { editor = null }) { Text("CANCELAR") } },
            confirmButton = {
                TextButton(
                    enabled = concepto.isNotBlank() && importeValido != null && importeValido >= 0,
                    onClick = {
                        onGuardar(original.copy(cliente = cliente.trim(), concepto = concepto.trim(), importe = importeValido ?: 0.0, vencimiento = vencimiento.trim()))
                        editor = null
                    }
                ) { Text("GUARDAR", color = TitanioAzul, fontWeight = FontWeight.Black) }
            }
        )
    }
    ConfirmarEliminacionTitanio(
        nombre = eliminar?.concepto,
        onCancelar = { eliminar = null },
        onConfirmar = {
            eliminar?.let { onEliminar(it.id) }
            eliminar = null
        }
    )
}

@Composable
private fun ResumenImporteTitanio(etiqueta: String, importe: Double, color: Color, modifier: Modifier = Modifier) {
    Surface(
        color = Color(0xFF0C1B28),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.border(1.dp, color.copy(.55f), RoundedCornerShape(16.dp))
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(etiqueta, color = TitanioTextoSecundario, fontSize = 8.sp, fontWeight = FontWeight.Black)
            Text(importeArgentino(importe), color = color, fontSize = 14.sp, fontWeight = FontWeight.Black, maxLines = 1)
        }
    }
}

@Composable
private fun PantallaHistorialTitanio(
    trabajos: List<TrabajoVista>,
    facturas: List<Factura>,
    onVolver: () -> Unit,
    onReabrir: (Int) -> Unit
) {
    var filtro by remember { mutableStateOf("") }
    val trabajosTerminados = trabajos.filter {
        it.completada && (filtro.isBlank() || listOf(it.descripcion, it.hora, it.cliente).any { campo -> campo.contains(filtro, true) })
    }.reversed()
    val cobros = facturas.filter {
        it.cobrada && (filtro.isBlank() || listOf(it.concepto, it.cliente, it.vencimiento).any { campo -> campo.contains(filtro, true) })
    }.reversed()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            CabeceraModuloTitanio(
                titulo = "Historial",
                subtitulo = "Trabajos realizados y cobros recibidos",
                cantidad = trabajos.count { it.completada } + facturas.count { it.cobrada },
                onVolver = onVolver
            )
        }
        item { BuscadorModuloTitanio(filtro, onCambio = { filtro = it }) }
        if (trabajosTerminados.isEmpty() && cobros.isEmpty()) item { EstadoVacioTitanio("Todavía no hay movimientos terminados") }
        if (trabajosTerminados.isNotEmpty()) item {
            Text("TRABAJOS REALIZADOS", color = TitanioAzul, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.3.sp)
        }
        items(trabajosTerminados.size, key = { "t${trabajosTerminados[it].id}" }) { indice ->
            val trabajo = trabajosTerminados[indice]
            Surface(
                color = Color(0xFF0C1B28),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, Color(0xFF2E8067), RoundedCornerShape(16.dp))
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("✓", color = Color(0xFF42E8B1), fontSize = 20.sp, fontWeight = FontWeight.Black)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(trabajo.descripcion, color = TitanioTexto, fontWeight = FontWeight.Bold)
                        Text(listOf(trabajo.cliente, trabajo.hora).filter { it.isNotBlank() }.joinToString(" · "), color = TitanioTextoSecundario, fontSize = 10.sp)
                    }
                    TextButton(onClick = { onReabrir(trabajo.id) }) { Text("REABRIR", color = TitanioAzul, fontSize = 9.sp) }
                }
            }
        }
        if (cobros.isNotEmpty()) item {
            Text("COBROS RECIBIDOS", color = TitanioAzul, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.3.sp)
        }
        items(cobros.size, key = { "f${cobros[it].id}" }) { indice ->
            val factura = cobros[indice]
            Surface(
                color = Color(0xFF0C1B28),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, Color(0xFF2E8067), RoundedCornerShape(16.dp))
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(factura.concepto, color = TitanioTexto, fontWeight = FontWeight.Bold)
                    Text(factura.cliente.ifBlank { "Consumidor final" }, color = TitanioTextoSecundario, fontSize = 10.sp)
                    Text(importeArgentino(factura.importe), color = Color(0xFF42E8B1), fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

@Composable
private fun BarraInferiorTitanio(
    seleccion: SeccionTitanio,
    nombresModulos: NombresModulos,
    onSeleccionar: (SeccionTitanio) -> Unit
) {
    Surface(color = Color(0xFF040C15), shadowElevation = 24.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(72.dp)
                .padding(horizontal = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val secciones = listOf(
                SeccionTitanio.INICIO to "INICIO",
                SeccionTitanio.CLIENTES to nombresModulos.clientes,
                SeccionTitanio.EQUIPOS to nombresModulos.equipos,
                SeccionTitanio.FACTURACION to nombresModulos.facturacion,
                SeccionTitanio.HISTORIAL to nombresModulos.historial
            )
            secciones.forEach { (seccion, etiqueta) ->
                val seleccionado = seleccion == seccion
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .sizeIn(minHeight = 48.dp)
                        .semantics {
                            selected = seleccionado
                            contentDescription = "Ir a $etiqueta"
                            role = Role.Tab
                        }
                        .clickable(role = Role.Tab) { onSeleccionar(seccion) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        Modifier
                            .size(if (seleccionado) 7.dp else 5.dp)
                            .background(if (seleccionado) TitanioAzul else Color(0xFF41586A), CircleShape)
                    )
                    Spacer(Modifier.height(7.dp))
                    Text(
                        etiqueta,
                        color = if (seleccionado) TitanioAzul else TitanioTextoSecundario,
                        fontSize = if (etiqueta.length > 10) 8.sp else 10.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
