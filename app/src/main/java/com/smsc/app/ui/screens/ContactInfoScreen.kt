package com.smsc.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import com.smsc.app.ui.Motion
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.smsc.app.crypto.PasswordStore
import com.smsc.app.data.ContactsRepository
import com.smsc.app.data.PhoneUtils
import com.smsc.app.data.SmsRepository
import com.smsc.app.ui.Avatar
import com.smsc.app.ui.fullDate
import com.smsc.app.ui.rememberDataVersion
import com.smsc.app.ui.theme.EncryptedGreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactInfoScreen(
    threadId: Long,
    address: String,
    onBack: () -> Unit,
    onSetupEncryption: () -> Unit,
    onDeleted: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val version = rememberDataVersion()
    var showIntro by remember { mutableStateOf(false) }
    var confirmDisable by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val lookup by produceState(ContactsRepository.Lookup(null, null), address) {
        value = withContext(Dispatchers.IO) { ContactsRepository.lookup(context, address) }
    }
    val secret by produceState<PasswordStore.ChatSecret?>(null, version) {
        value = withContext(Dispatchers.IO) { PasswordStore.get(context).get(address) }
    }
    val name = lookup.name ?: PhoneUtils.format(address)
    val firstName = (lookup.name ?: "esta persona").substringBefore(' ')
    val canEncrypt = address.any { it.isDigit() } && address.none { it.isLetter() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Detalles") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Atrás") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(16.dp))
            Avatar(name, address, lookup.photoUri, 96.dp)
            Spacer(Modifier.height(12.dp))
            Text(name, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            if (lookup.name != null) {
                Text(PhoneUtils.format(address), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (canEncrypt) FilledTonalButton(onClick = {
                    context.startActivity(Intent(Intent.ACTION_DIAL, "tel:${Uri.encode(address)}".toUri()))
                }) {
                    Icon(Icons.Default.Call, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Llamar")
                }
                FilledTonalButton(onClick = {
                    context.getSystemService(ClipboardManager::class.java)
                        .setPrimaryClip(ClipData.newPlainText("Número", address))
                    Toast.makeText(context, "Número copiado", Toast.LENGTH_SHORT).show()
                }) {
                    Icon(Icons.Default.Share, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Copiar número")
                }
            }

            Spacer(Modifier.height(24.dp))
            HorizontalDivider()

            // ---------- Cifrado de extremo a extremo ----------
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("Cifrado de extremo a extremo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                // La sección cambia con una transición suave al activar/desactivar el cifrado
                AnimatedContent(
                    targetState = secret,
                    contentKey = { it != null },
                    transitionSpec = { Motion.fadeThrough() },
                    label = "cifrado",
                ) { s -> Column {
                when {
                    !canEncrypt -> Text(
                        "Este remitente no es un número de teléfono, así que no se puede cifrar el chat.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    s == null -> {
                        Text(
                            "Este chat no está cifrado. Cualquiera con acceso a tus SMS (tu operador, o una app con " +
                                "permiso de SMS) puede leer los mensajes.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { showIntro = true }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Lock, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Establecer cifrado")
                        }
                    }
                    else -> {
                        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFE6F4EA))) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CheckCircle, null, tint = EncryptedGreen)
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text("Cifrado activado", fontWeight = FontWeight.Medium, color = EncryptedGreen)
                                    Text(
                                        "Desde: ${fullDate(s.since)}",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Los mensajes que envíes a $firstName se cifran con la contraseña que acordaron. " +
                                "Si $firstName no la ha establecido en su teléfono, no podrá leerlos.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(onClick = onSetupEncryption, modifier = Modifier.fillMaxWidth()) {
                            Text("Cambiar contraseña")
                        }
                        TextButton(onClick = { confirmDisable = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Desactivar cifrado", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                } }
            }

            HorizontalDivider()
            TextButton(
                onClick = { confirmDelete = true },
                modifier = Modifier.fillMaxWidth().padding(8.dp),
            ) {
                Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error)
                Spacer(Modifier.width(8.dp))
                Text("Eliminar conversación", color = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (showIntro) {
        AlertDialog(
            onDismissRequest = { showIntro = false },
            icon = { Icon(Icons.Default.Lock, null) },
            title = { Text("Antes de empezar") },
            text = {
                Text(
                    "El cifrado solo funciona si $firstName también lo activa.\n\n" +
                        "1. Acuerden juntos una contraseña, en persona o por llamada. No la envíes por SMS.\n\n" +
                        "2. Escríbela aquí.\n\n" +
                        "3. $firstName debe abrir SMS-C en su teléfono, entrar a tu chat → Detalles → " +
                        "Establecer cifrado, y escribir exactamente la misma contraseña.\n\n" +
                        "Mientras $firstName no lo haga, verá tus mensajes como \"mensaje cifrado\" y no podrá leerlos."
                )
            },
            confirmButton = { TextButton(onClick = { showIntro = false; onSetupEncryption() }) { Text("Entendido, continuar") } },
            dismissButton = { TextButton(onClick = { showIntro = false }) { Text("Cancelar") } },
        )
    }

    if (confirmDisable) {
        AlertDialog(
            onDismissRequest = { confirmDisable = false },
            title = { Text("¿Desactivar cifrado?") },
            text = {
                Text(
                    "Los próximos mensajes se enviarán sin cifrar. Se borrará la contraseña de este teléfono, " +
                        "así que los mensajes cifrados anteriores ya no se podrán leer.\n\n" +
                        "Avísale a $firstName para que también lo desactive."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDisable = false
                    scope.launch(Dispatchers.IO) { PasswordStore.get(context).remove(address) }
                }) { Text("Desactivar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDisable = false }) { Text("Cancelar") } },
        )
    }

    if (confirmDelete) {
        val isDefault = PhoneUtils.isDefaultSmsApp(context)
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("¿Eliminar conversación?") },
            text = {
                Text(
                    if (isDefault) "Se eliminarán todos los mensajes con $name. No se puede deshacer."
                    else "Para eliminar conversaciones, SMS-C debe ser tu app de SMS predeterminada."
                )
            },
            confirmButton = {
                if (isDefault) TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        withContext(Dispatchers.IO) { SmsRepository.deleteThread(context, threadId) }
                        onDeleted()
                    }
                }) { Text("Eliminar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(if (isDefault) "Cancelar" else "Cerrar") } },
        )
    }
}
