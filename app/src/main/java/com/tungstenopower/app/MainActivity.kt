package com.tungstenopower.app

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import com.tungstenopower.app.ui.DialogoConsentimientoBeta
import com.tungstenopower.app.ui.PantallaDiagnosticoLocal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.foundation.text.KeyboardOptions

internal class SesionTungstenoViewModel : ViewModel() {
    var autenticado by mutableStateOf(false)
    var mensajeBloqueo by mutableStateOf("Autenticate para ver tus tareas")
    var solicitudVisible = false
    var mostrandoDiagnostico by mutableStateOf(false)
    var consentimientoPendiente by mutableStateOf(false)
}

class MainActivity : FragmentActivity() {
    private val sesion by viewModels<SesionTungstenoViewModel>()
    private val masterViewModel by viewModels<MainViewModel>()
    private lateinit var biometricPrompt: BiometricPrompt
    private var inicioPrimerPlano = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Desactivar FLAG_SECURE en modo debug
        val esDebug = (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (!esDebug) {
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        }

        // AUTO-DESBLOQUEO PARA EMULADOR/DEBUG
        if (esDebug) {
            sesion.autenticado = true
        }

        checkAndRequestAllPermissions()

        biometricPrompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    desbloquearAplicacion()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    sesion.solicitudVisible = false
                    sesion.autenticado = false
                    sesion.mensajeBloqueo = errString.toString()
                }

                override fun onAuthenticationFailed() {
                    sesion.mensajeBloqueo = "No se pudo reconocer la identidad. Intentá nuevamente."
                }
            }
        )
        setContent {
            MaterialTheme {
                if (sesion.autenticado) {
                    if (sesion.mostrandoDiagnostico) {
                        PantallaDiagnosticoLocal(
                            onVolver = { sesion.mostrandoDiagnostico = false },
                            onExportar = { /* Implementación Spark */ }
                        )
                    } else {
                        ContenidoTareasJarvis(
                            onVerDiagnostico = {
                                mostrarAutenticacionParaAccion { sesion.mostrandoDiagnostico = true }
                            },
                            viewModel = masterViewModel
                        )
                    }

                    if (sesion.consentimientoPendiente) {
                        DialogoConsentimientoBeta(
                            onDismiss = { sesion.consentimientoPendiente = false },
                            onAceptar = { aceptado: Boolean ->
                                sesion.consentimientoPendiente = false
                            }
                        )
                    }
                } else PantallaBloqueada(sesion.mensajeBloqueo, ::mostrarAutenticacion, ::desbloquearAplicacion)
            }
        }
    }

    private fun desbloquearAplicacion() {
        sesion.solicitudVisible = false
        sesion.autenticado = true
    }

    private fun mostrarAutenticacionParaAccion(onExito: () -> Unit) {
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onExito()
                }
            })
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Acceso Protegido")
                .setSubtitle("Confirmá tu identidad")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                .build()
        )
    }

    override fun onResume() {
        super.onResume()
        if (!sesion.autenticado && !sesion.solicitudVisible) mostrarAutenticacion()
    }

    private fun mostrarAutenticacion() {
        if (sesion.solicitudVisible) return
        sesion.solicitudVisible = true
        biometricPrompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Desbloquear TUNGSTENO POWER")
                .setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
                .build()
        )
    }

    private val requestPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results[Manifest.permission.READ_CONTACTS] == true) {
            masterViewModel.loadContacts()
        }
        // Si se concedió la ubicación pero falta el permiso en segundo plano (Android 10+)
        if (results[Manifest.permission.ACCESS_FINE_LOCATION] == true || results[Manifest.permission.ACCESS_COARSE_LOCATION] == true) {
            checkAndRequestBackgroundLocation()
        }
    }

    private val backgroundLocationLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            Log.i("MainActivity", "Permiso de ubicación en segundo plano concedido")
        }
    }

    private fun checkAndRequestAllPermissions() {
        val permissions = mutableListOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        
        val missingPermissions = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        
        if (missingPermissions.isNotEmpty()) {
            requestPermissionsLauncher.launch(missingPermissions.toTypedArray())
        } else {
            masterViewModel.loadContacts()
            checkAndRequestBackgroundLocation()
        }
    }

    private fun checkAndRequestBackgroundLocation() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_BACKGROUND_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                // En Android 11+ el usuario debe elegir "Permitir siempre" en los ajustes
                backgroundLocationLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            }
        }
    }
}

@Composable
private fun PantallaBloqueada(mensaje: String, onReintentar: () -> Unit, onDesbloquearConPin: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    Surface(color = Color(0xFFF2F2F2), modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("TUNGSTENO POWER", fontWeight = FontWeight.Bold, fontSize = 24.sp)
            Spacer(Modifier.height(8.dp))
            Text(mensaje, color = Color.Gray)
            Spacer(Modifier.height(32.dp))
            Button(onClick = onDesbloquearConPin, modifier = Modifier.fillMaxWidth(0.8f)) {
                Text("INGRESAR AL SISTEMA")
            }
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = pin,
                onValueChange = { if (it.length <= 4) pin = it },
                label = { Text("PIN") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            Button(onClick = { if (pin == "1234") onDesbloquearConPin() }) {
                Text("Desbloquear con PIN")
            }
            TextButton(onClick = onReintentar) { Text("Usar Biometría") }
        }
    }
}

@Composable
private fun ContenidoTareasJarvis(onVerDiagnostico: () -> Unit, viewModel: MainViewModel) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    
    // Vinculación de datos Jarvis -> Motor Spark
    val tareas = uiState.tareas
    val clientes = uiState.clientes
    val equipos = uiState.equipos
    val facturas = uiState.facturas
    val movimientos = uiState.movimientos
    val pagosProgramados = uiState.pagos
    val nombresModulos = uiState.nombresModulos
    
    // Estados locales para Jarvis
    var jarvisActivo by remember { mutableStateOf(false) }
    var estadoJarvis by remember { mutableStateOf("inactive") }
    var modoConduccionActivo by remember { mutableStateOf(false) }

    // Lanzador de permisos para el Servicio/Voz
    val lanzadorPermisosJarvis = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { resultados ->
        if (resultados[Manifest.permission.RECORD_AUDIO] == true) {
            viewModel.startListening(context)
        }
    }

    TungstenoDashboardNuevo(
        pendientes = tareas.count { !it.completada },
        tareasPendientes = tareas.filter { !it.completada }.map {
            TareaPendienteVista(it.id, it.descripcion, it.hora, it.fecha, it.herramientas, it.herramientasMarcadas)
        },
        trabajos = tareas.map {
            TrabajoVista(it.id, it.descripcion, it.hora, it.cliente, it.equipo, it.completada, it.fecha, DatosTecnicosTrabajo())
        },
        clientes = clientes,
        clientesUnificados = uiState.clientesUnificados,
        clientSearchQuery = uiState.clientSearchQuery,
        onClientSearchQueryChange = { viewModel.setClientSearchQuery(it) },
        equipos = equipos,
        facturas = facturas,
        nombresModulos = nombresModulos,
        movimientos = movimientos,
        pagosProgramados = pagosProgramados,
        jarvisActivo = uiState.isRecording,
        estadoJarvis = if(uiState.isRecording) "listening" else "inactive",
        modoConduccionActivo = false,
        solicitudPendientes = 0,
        solicitudClienteVoz = null,
        onConsumirSolicitudClienteVoz = {},
        solicitudSeccionVoz = null,
        onConsumirSolicitudSeccionVoz = {},
        onVoz = {
            val p = Manifest.permission.RECORD_AUDIO
            if (ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED) {
                viewModel.startListening(context)
            } else {
                lanzadorPermisosJarvis.launch(arrayOf(p))
            }
        },
        onGuardarNombres = {},
        onAgregarMovimiento = { tipo, concepto, importe, fecha -> viewModel.agregarMovimiento(tipo, concepto, importe, fecha) },
        onEliminarMovimiento = { id -> viewModel.eliminarMovimiento(id) },
        onGuardarPagoProgramado = {},
        onEliminarPagoProgramado = {},
        onCambiarPagoProgramado = { _, _, _ -> },
        onCrearTarea = { desc, fecha, hora -> viewModel.crearTarea(desc, fecha, hora) },
        onAlternarHerramienta = { _, _ -> },
        onCrearTrabajoEquipo = { _ -> },
        onCompletarTarea = { id -> viewModel.completarTarea(id) },
        onEditarTarea = { _, _, _, _ -> },
        onReabrirTarea = { _ -> },
        onGuardarCliente = { c -> viewModel.guardarCliente(cliente = c) },
        onEliminarCliente = { id -> viewModel.eliminarCliente(id) },
        onGuardarEquipo = { e -> viewModel.guardarEquipo(equipo = e) },
        onEliminarEquipo = { id -> viewModel.eliminarEquipo(id) },
        onGuardarFactura = { f -> viewModel.guardarFactura(factura = f) },
        onEliminarFactura = { id -> viewModel.eliminarFactura(id) },
        onCambiarCobro = { _, _ -> },
        onVerDiagnostico = onVerDiagnostico
    )
}
