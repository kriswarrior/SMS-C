package com.smsc.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.smsc.app.ui.enterUp

@Composable
fun PermissionsScreen(
    isDefault: Boolean,
    onRequestDefault: () -> Unit,
    onRequestPermissions: () -> Unit,
) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(32.dp))
            Icon(Icons.Default.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.enterUp(0).size(64.dp))
            Spacer(Modifier.height(16.dp))
            Text("Bienvenido a SMS-C", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Medium, modifier = Modifier.enterUp(90))
            Spacer(Modifier.height(8.dp))
            Text(
                "Mensajes SMS normales, con la opción de cifrar de extremo a extremo los chats que tú elijas.",
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(32.dp))

            Step(
                modifier = Modifier.enterUp(200),
                n = 1,
                title = "Usar SMS-C como app de SMS predeterminada",
                text = "Recomendado. Así podrás recibir mensajes al instante, responder desde la notificación " +
                    "y marcar mensajes como leídos. Puedes volver a tu app anterior cuando quieras desde Ajustes.",
            )
            Button(onClick = onRequestDefault, enabled = !isDefault, modifier = Modifier.fillMaxWidth()) {
                Text(if (isDefault) "Ya es la app predeterminada" else "Establecer como predeterminada")
            }
            Spacer(Modifier.height(24.dp))
            Step(
                modifier = Modifier.enterUp(300),
                n = 2,
                title = "Permitir acceso a mensajes y contactos",
                text = "Para mostrar tus conversaciones, enviar mensajes y ver los nombres de tus contactos. " +
                    "Nada sale de tu teléfono.",
            )
            OutlinedButton(onClick = onRequestPermissions, modifier = Modifier.fillMaxWidth()) {
                Text("Conceder permisos")
            }
        }
    }
}

@Composable
private fun Step(n: Int, title: String, text: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.primaryContainer) {
            Text("$n", Modifier.padding(horizontal = 12.dp, vertical = 6.dp), fontWeight = FontWeight.Bold)
        }
        Column {
            Text(title, fontWeight = FontWeight.Medium)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
