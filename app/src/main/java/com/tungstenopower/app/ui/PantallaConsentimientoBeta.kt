package com.tungstenopower.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tungstenopower.app.GestorConsentimientoBeta

@Composable
fun DialogoConsentimientoBeta(
    onDismiss: () -> Unit,
    onAceptar: (Boolean) -> Unit
) {
    var aceptado by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Evolución Beta de Tungsteno Power",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
        },
        text = {
            Column {
                Text(
                    "Ayudanos a mejorar la aplicación compartiendo datos de diagnóstico.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "Durante la Beta, si aceptás, se podrán registrar localmente:",
                    fontWeight = FontWeight.SemiBold
                )
                Text("• Nombres, teléfonos y notas dictadas.")
                Text("• Montos, clientes y equipos creados.")
                Text("• Transcripciones de voz (texto).")
                Spacer(Modifier.height(8.dp))
                Text(
                    "IMPORTANTE: No se graba audio. No se envía nada por Internet sin tu autorización explícita.",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = aceptado, onCheckedChange = { aceptado = it })
                    Spacer(Modifier.width(8.dp))
                    Text("Acepto compartir diagnósticos sensibles")
                }
            }
        },
        confirmButton = {
            Button(onClick = { onAceptar(aceptado) }) {
                Text(if (aceptado) "Aceptar y continuar" else "Continuar sin compartir")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun SeccionConfiguracionPrivacidad(
    consentimientoActual: Boolean,
    onCambiarConsentimiento: (Boolean) -> Unit,
    onVerDiagnostico: () -> Unit
) {
    Column(modifier = Modifier.padding(16.dp)) {
        Text("Privacidad y Diagnóstico", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Compartir diagnósticos sensibles", modifier = Modifier.weight(1f))
            Checkbox(
                checked = consentimientoActual,
                onCheckedChange = onCambiarConsentimiento
            )
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = onVerDiagnostico,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Ver Diagnóstico Beta (Protegido)")
        }
    }
}
