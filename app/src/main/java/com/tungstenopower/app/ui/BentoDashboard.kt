package com.tungstenopower.app.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tungstenopower.app.*

private val DarkForest = Color(0xFF1E3A34)
private val MintPrimary = Color(0xFF52B788)
private val BorderAqua = Color(0xFFBFE3DC)
private val TextMuted = Color(0xFF52796F)

@Composable
fun AquaPastelBackground() {
    val bgGradient = Brush.verticalGradient(
        colors = listOf(Color(0xFFE8F7F4), Color(0xFFD6EFEA))
    )
    Box(modifier = Modifier.fillMaxSize().background(bgGradient))
}

@Composable
fun TungstenoBentoDashboard(
    pendientesCount: Int,
    cajaHoy: String,
    velocidad: Float,
    jarvisActivo: Boolean,
    onMicClick: () -> Unit,
    onVerTareas: () -> Unit,
    onVerFinanzas: () -> Unit,
    onVerConfiguracion: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        AquaPastelBackground()
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Cabecera Profesional
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "TUNGSTENO POWER",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = DarkForest,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "Gestión Técnica Profesional",
                        fontSize = 12.sp,
                        color = TextMuted
                    )
                }
                IconButton(onClick = onVerConfiguracion) {
                    Icon(Icons.Default.Settings, contentDescription = "Ajustes", tint = DarkForest)
                }
            }

            // 2. Grilla Bento Superior (Finanzas + Tareas)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                BentoCard(
                    modifier = Modifier.weight(1f),
                    titulo = "CAJA HOY",
                    valor = cajaHoy,
                    subtitulo = "Ver ingresos →",
                    colorEtiqueta = Color(0xFFE76F51),
                    colorFondoEtiqueta = Color(0xFFFFE5D9),
                    onClick = onVerFinanzas
                )
                BentoCard(
                    modifier = Modifier.weight(1f),
                    titulo = "PENDIENTES",
                    valor = pendientesCount.toString(),
                    subtitulo = "Tareas activas →",
                    colorEtiqueta = DarkForest,
                    colorFondoEtiqueta = Color(0xFFD0F0E8),
                    onClick = onVerTareas
                )
            }

            // 3. Tarjeta de Telemetría y Ruta
            Card(
                modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(24.dp)),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(24.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderAqua)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Navigation, contentDescription = null, tint = MintPrimary)
                            Spacer(Modifier.width(8.dp))
                            Text("TELEMETRÍA", fontWeight = FontWeight.Bold, color = DarkForest)
                        }
                        Text(
                            text = "${"%.0f".format(velocidad)} KM/H",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                            color = MintPrimary
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Estado del Asistente: ${if (jarvisActivo) "ESCUCHANDO" else "EN ESPERA"}",
                        fontSize = 12.sp,
                        color = TextMuted
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            // 4. Botón de Jarvis Central
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                FloatingActionButton(
                    onClick = onMicClick,
                    containerColor = if (jarvisActivo) Color(0xFFE63946) else MintPrimary,
                    contentColor = Color.White,
                    shape = androidx.compose.foundation.shape.CircleShape,
                    modifier = Modifier.size(72.dp).shadow(8.dp, androidx.compose.foundation.shape.CircleShape)
                ) {
                    Icon(
                        imageVector = if (jarvisActivo) Icons.Default.Mic else Icons.Default.MicNone,
                        contentDescription = "Jarvis",
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun BentoCard(
    modifier: Modifier = Modifier,
    titulo: String,
    valor: String,
    subtitulo: String,
    colorEtiqueta: Color,
    colorFondoEtiqueta: Color,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .height(160.dp)
            .clickable { onClick() }
            .shadow(4.dp, RoundedCornerShape(24.dp)),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(24.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderAqua)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Surface(
                color = colorFondoEtiqueta,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = titulo,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorEtiqueta,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = valor,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                color = DarkForest
            )
            Spacer(Modifier.weight(1f))
            Text(text = subtitulo, fontSize = 11.sp, color = TextMuted)
        }
    }
}
