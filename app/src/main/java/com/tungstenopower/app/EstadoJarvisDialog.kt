package com.tungstenopower.app

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun EstadoJarvisDialog(
    jarvisActivo: Boolean,
    modoConduccionActivo: Boolean,
    estadoServicio: String,
    onCerrar: () -> Unit
) {
    val context = LocalContext.current
    var diagnostico by remember { mutableStateOf(DiagnosticoJarvis.leer()) }
    val audio = context.tienePermiso(Manifest.permission.RECORD_AUDIO)
    val ubicacionPrecisa = context.tienePermiso(Manifest.permission.ACCESS_FINE_LOCATION)
    val ubicacionAproximada = context.tienePermiso(Manifest.permission.ACCESS_COARSE_LOCATION)
    val locationManager = context.getSystemService(LocationManager::class.java)
    val gpsDisponible = runCatching {
        locationManager?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true
    }.getOrDefault(false)
    val powerManager = context.getSystemService(PowerManager::class.java)
    val bateriaSinRestriccion = powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
    val alarmasExactas = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true
    } else true

    AlertDialog(
        onDismissRequest = onCerrar,
        containerColor = Color(0xFF0A1725),
        titleContentColor = Color(0xFFEAF7FF),
        textContentColor = Color(0xFFB9CDDB),
        title = { Text("Estado de Jarvis", fontWeight = FontWeight.Black) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                EstadoLinea("Servicio", if (modoConduccionActivo) "Activo" else "Detenido", modoConduccionActivo)
                EstadoLinea("Micrófono", if (audio) "Permitido" else "Sin permiso", audio)
                EstadoLinea("GPS", if (gpsDisponible) "Disponible" else "Desactivado", gpsDisponible)
                EstadoLinea(
                    "Ubicación",
                    when {
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && context.tienePermiso(Manifest.permission.ACCESS_BACKGROUND_LOCATION) -> "Siempre (OK)"
                        ubicacionPrecisa -> "Solo en uso (Limitado)"
                        ubicacionAproximada -> "Aproximada"
                        else -> "Sin permiso"
                    },
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && context.tienePermiso(Manifest.permission.ACCESS_BACKGROUND_LOCATION)) || ubicacionPrecisa || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
                )
                EstadoLinea("Alarmas", if (alarmasExactas) "Preparadas" else "Limitadas", alarmasExactas)
                EstadoLinea(
                    "Batería",
                    if (bateriaSinRestriccion) "Sin restricción" else "Optimizada por Android",
                    bateriaSinRestriccion
                )
                HorizontalDivider(color = Color(0xFF294154))
                Text("Estado: ${traducirEstado(estadoServicio, jarvisActivo)}", fontSize = 12.sp)
                Text(
                    "Velocidad: ${diagnostico.velocidadKmH?.let { String.format(Locale.ROOT, "%.1f km/h", it) } ?: "Sin lectura"}",
                    fontSize = 12.sp
                )
                Text("Proveedor: ${diagnostico.proveedorUbicacion}", fontSize = 12.sp)
                Text("Última frase: ${diagnostico.ultimaFrase}", fontSize = 12.sp)
                Text("Última acción: ${diagnostico.ultimaAccion}", fontSize = 12.sp)
                if (diagnostico.actualizadoEn > 0L) {
                    Text(
                        "Actualizado: ${SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(Date(diagnostico.actualizadoEn))}",
                        color = Color(0xFF7F99AD),
                        fontSize = 10.sp
                    )
                }
                TextButton(onClick = {
                    Thread { AlarmaTareaReceiver().reproducirAlarmaFuturista() }.start()
                }) { Text("PROBAR ALARMA DE 3 SEGUNDOS") }
                if (!bateriaSinRestriccion) {
                    TextButton(onClick = {
                        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    }) { Text("REVISAR AHORRO DE BATERÍA") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { diagnostico = DiagnosticoJarvis.leer() }) { Text("ACTUALIZAR") }
        },
        dismissButton = { TextButton(onClick = onCerrar) { Text("CERRAR") } }
    )
}

@Composable
private fun EstadoLinea(etiqueta: String, valor: String, correcto: Boolean) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(etiqueta, fontSize = 12.sp)
        Text(
            (if (correcto) "● " else "○ ") + valor,
            color = if (correcto) Color(0xFF42E8B1) else Color(0xFFFFB74D),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

private fun Context.tienePermiso(permiso: String): Boolean =
    ContextCompat.checkSelfPermission(this, permiso) == PackageManager.PERMISSION_GRANTED

private fun traducirEstado(estado: String, activo: Boolean): String = when (estado) {
    JarvisVoiceService.STATE_LISTENING -> "Escuchando"
    JarvisVoiceService.STATE_PROCESSING -> "Procesando"
    JarvisVoiceService.STATE_AUDIO_PAUSED -> "Audio ocupado"
    JarvisVoiceService.STATE_DRIVING_MONITORING -> "Esperando velocidad"
    JarvisVoiceService.STATE_ERROR -> "Necesita atención"
    else -> if (activo) "En espera" else "Micrófono apagado"
}
