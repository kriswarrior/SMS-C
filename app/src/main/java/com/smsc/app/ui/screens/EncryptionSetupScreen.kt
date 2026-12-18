package com.smsc.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import com.smsc.app.ui.Motion
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.smsc.app.crypto.MessageCrypto
import com.smsc.app.crypto.PasswordStore
import com.smsc.app.data.ContactsRepository
import com.smsc.app.ui.theme.EncryptedGreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EncryptionSetupScreen(address: String, onBack: () -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var success by remember { mutableStateOf(false) }

    val name by produceState("esta persona", address) {
        value = withContext(Dispatchers.IO) { ContactsRepository.lookup(context, address).name?.substringBefore(' ') } ?: "esta persona"
    }
    val changing = remember { PasswordStore.get(context).isEncrypted(address) }
    val check = MessageCrypto.checkPassword(password)
    val matches = password.isNotEmpty() && password == confirm
    val transformation = if (visible) VisualTransformation.None else PasswordVisualTransformation()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (changing) "Cambiar contraseña" else "Establecer cifrado") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Atrás") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        ) {
            Text(
                "Escribe la contraseña que acordaste con $name. $name debe escribir exactamente la misma en su teléfono.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Contraseña") },
                singleLine = true,
                visualTransformation = transformation,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = confirm,
                onValueChange = { confirm = it },
                label = { Text("Repite la contraseña") },
                singleLine = true,
                isError = confirm.isNotEmpty() && !matches,
                supportingText = { if (confirm.isNotEmpty() && !matches) Text("Las contraseñas no coinciden") },
                visualTransformation = transformation,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = visible, onCheckedChange = { visible = it })
                Text("Mostrar contraseña")
            }

            Spacer(Modifier.height(8.dp))
            Text("La contraseña debe tener:", style = MaterialTheme.typography.labelLarge)
            Rule(check.longEnough, "Al menos 8 caracteres")
            Rule(check.hasLetter, "Al menos una letra")
            Rule(check.hasDigit, "Al menos un número")
            Rule(check.hasSymbol, "Al menos un símbolo (por ejemplo ! ? # @ \$ %)")

            Spacer(Modifier.height(16.dp))
            Text(
                "Consejos: no la envíes por SMS; díganla en persona o por llamada. Respeten mayúsculas, minúsculas " +
                    "y tildes. Si alguno de los dos la cambia, el otro debe cambiarla también.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(24.dp))
            Button(
                onClick = {
                    saving = true
                    scope.launch {
                        withContext(Dispatchers.IO) { PasswordStore.get(context).set(address, password) }
                        saving = false
                        success = true
                    }
                },
                enabled = check.ok && matches && !saving,
                modifier = Modifier.fillMaxWidth(),
            ) {
                AnimatedContent(targetState = saving, transitionSpec = { Motion.fadeThrough() }, label = "guardar") { busy ->
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Lock, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (changing) "Guardar nueva contraseña" else "Activar cifrado")
                    }
                }
            }
        }
    }

    if (success) {
        AlertDialog(
            onDismissRequest = { success = false; onDone() },
            icon = { Icon(Icons.Default.Lock, null, tint = EncryptedGreen) },
            title = { Text(if (changing) "Contraseña cambiada" else "Cifrado activado") },
            text = {
                Text(
                    "Desde ahora tus mensajes a $name se envían cifrados.\n\n" +
                        "Recuerda: $name debe abrir SMS-C, entrar a tu chat → Detalles → Establecer cifrado " +
                        "y escribir la misma contraseña. Hasta entonces no podrá leer tus mensajes."
                )
            },
            confirmButton = { TextButton(onClick = { success = false; onDone() }) { Text("Entendido") } },
        )
    }
}

@Composable
private fun Rule(ok: Boolean, text: String) {
    val color by animateColorAsState(
        if (ok) EncryptedGreen else MaterialTheme.colorScheme.onSurfaceVariant, tween(Motion.MEDIUM), label = "regla",
    )
    // Pequeño "rebote" al cumplirse el requisito
    val bounce = remember { Animatable(1f) }
    LaunchedEffect(ok) {
        if (ok) {
            bounce.snapTo(0.6f)
            bounce.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
        AnimatedContent(
            targetState = ok,
            transitionSpec = { (fadeIn(tween(Motion.SHORT)) + scaleIn(tween(Motion.SHORT))) togetherWith fadeOut(tween(Motion.SHORT)) },
            label = "icono",
        ) { done ->
            Icon(
                if (done) Icons.Default.Check else Icons.Default.Close, null,
                tint = color,
                modifier = Modifier.size(18.dp).graphicsLayer { scaleX = bounce.value; scaleY = bounce.value },
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(text, color = color)
    }
}
