package com.tungstenopower.app.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.tungstenopower.app.CriptografiaBeta
import com.tungstenopower.app.DiagnosticoBeta
import com.tungstenopower.app.GestorConsentimientoBeta
import com.tungstenopower.app.ResumenDiagnosticoBeta
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PantallaDiagnosticoLocal(
    onVolver: () -> Unit,
    onExportar: (Boolean) -> Unit
) {
    val context = LocalContext.current
    var mostrarConfirmacionBorrado by remember { mutableStateOf(false) }
    var mostrarDialogoExportar by remember { mutableStateOf(false) }
    
    val resumen = remember { DiagnosticoBeta.resumen(context) }
    val registrosTecnicos = remember { mutableStateListOf<String>().apply { addAll(DiagnosticoBeta.leerRegistrosTecnicos(context)) } }
    val registrosSensibles = remember { mutableStateListOf<String>().apply { addAll(DiagnosticoBeta.leerRegistrosSensibles(context)) } }
    
    var filtroSensible by remember { mutableStateOf(true) }
    var filtroTecnico by remember { mutableStateOf(true) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Diagnóstico Beta") },
                navigationIcon = {
                    IconButton(onClick = onVolver) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    IconButton(onClick = { mostrarDialogoExportar = true }) {
                        Icon(Icons.Default.Share, contentDescription = "Exportar")
                    }
                    IconButton(onClick = { mostrarConfirmacionBorrado = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Borrar todo")
                    }
                }
            )
        }
    ) { padding ->
        // ... (resto del contenido sin cambios significativos en estructura)
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            ResumenCriptoCard(context, resumen)
            
            // Sección de reversibilidad integrada
            var consentimientoActual by remember { mutableStateOf(GestorConsentimientoBeta.estaAceptado(context)) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium)
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Diagnóstico Sensible", fontWeight = FontWeight.Bold)
                    Text("Permite registrar nombres, montos y dictados localmente.", fontSize = 11.sp)
                }
                Switch(
                    checked = consentimientoActual,
                    onCheckedChange = { nuevo ->
                        GestorConsentimientoBeta.guardarConsentimiento(context, nuevo)
                        consentimientoActual = nuevo
                        DiagnosticoBeta.registrarEvento("cambio_consentimiento_panel", mapOf("aceptado" to nuevo))
                    }
                )
            }
            
            Row(modifier = Modifier.padding(horizontal = 16.dp)) {
                FilterChip(
                    selected = filtroTecnico,
                    onClick = { filtroTecnico = !filtroTecnico },
                    label = { Text("Técnicos") }
                )
                Spacer(Modifier.width(8.dp))
                FilterChip(
                    selected = filtroSensible,
                    onClick = { filtroSensible = !filtroSensible },
                    label = { Text("Sensibles") }
                )
            }

            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val combinados = mutableListOf<Pair<Boolean, String>>()
                if (filtroTecnico) registrosTecnicos.forEach { combinados.add(false to it) }
                if (filtroSensible) registrosSensibles.forEach { combinados.add(true to it) }
                
                // Ordenar por fecha (asumiendo formato JSON con campo "fecha")
                val ordenados = combinados.sortedByDescending { pair ->
                    runCatching { JSONObject(pair.second).getString("fecha") }.getOrDefault("")
                }

                items(ordenados) { (esSensible, json) ->
                    ItemRegistro(esSensible, json)
                    HorizontalDivider(color = Color.LightGray.copy(alpha = 0.3f))
                }
            }
        }
    }

    if (mostrarDialogoExportar) {
        AlertDialog(
            onDismissRequest = { mostrarDialogoExportar = false },
            title = { Text("Exportar Diagnóstico") },
            text = { Text("¿Qué nivel de detalle deseás exportar?") },
            confirmButton = {
                Button(onClick = { 
                    onExportar(true)
                    mostrarDialogoExportar = false 
                }) { Text("Técnico + Sensible") }
            },
            dismissButton = {
                OutlinedButton(onClick = { 
                    onExportar(false)
                    mostrarDialogoExportar = false 
                }) { Text("Solo Técnico") }
            }
        )
    }

    if (mostrarConfirmacionBorrado) {
        AlertDialog(
            onDismissRequest = { mostrarConfirmacionBorrado = false },
            title = { Text("Confirmar borrado") },
            text = { Text("¿Estás seguro de que querés borrar los registros de diagnóstico? Tus datos operativos (clientes, tareas, etc.) no se verán afectados.") },
            confirmButton = {
                TextButton(onClick = {
                    DiagnosticoBeta.borrarTodo(context)
                    registrosTecnicos.clear()
                    registrosSensibles.clear()
                    mostrarConfirmacionBorrado = false
                }) { Text("Borrar", color = Color.Red) }
            },
            dismissButton = {
                TextButton(onClick = { mostrarConfirmacionBorrado = false }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
internal fun ResumenCriptoCard(context: Context, resumen: com.tungstenopower.app.ResumenDiagnosticoBeta) {
    Card(modifier = Modifier.padding(16.dp).fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text("Estado de Protección", fontWeight = FontWeight.Bold)
            Text("Hardware: ${CriptografiaBeta.obtenerInformacionHardware()}", fontSize = 12.sp)
            Text("ID Instalación: ${GestorConsentimientoBeta.obtenerUuidInstalacion(context).take(8)}...", fontSize = 12.sp)
            Text("Consentimiento: ${if (GestorConsentimientoBeta.estaAceptado(context)) "Aceptado" else "Rechazado"}", fontSize = 12.sp)
            Spacer(Modifier.height(4.dp))
            Text("Métricas: ${resumen.eventos} eventos, ${resumen.errores} errores", fontSize = 12.sp)
        }
    }
}

@Composable
fun ItemRegistro(esSensible: Boolean, json: String) {
    val obj = remember(json) { runCatching { JSONObject(json) }.getOrNull() }
    val tipo = obj?.optString("tipo", "desconocido") ?: "error"
    val fecha = obj?.optString("fecha", "")?.takeLast(13) ?: "" // Mostrar solo hora

    Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(if (esSensible) Color(0xFFFF9800) else Color(0xFF4CAF50), shape = MaterialTheme.shapes.small)
            )
            Spacer(Modifier.width(8.dp))
            Text(tipo.uppercase(), fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Spacer(Modifier.weight(1f))
            Text(fecha, fontSize = 10.sp, color = Color.Gray)
        }
        Text(
            json, 
            fontSize = 11.sp, 
            fontFamily = FontFamily.Monospace,
            maxLines = 3,
            modifier = Modifier.padding(start = 16.dp)
        )
    }
}
