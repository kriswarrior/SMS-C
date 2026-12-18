package com.smsc.app.ui.screens

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.smsc.app.ui.theme.EncryptedGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(isDefault: Boolean, onBack: () -> Unit, onRequestDefault: () -> Unit) {
    val context = LocalContext.current
    fun open(intent: Intent) = runCatching { context.startActivity(intent) }
    val appDetails = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ajustes") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Atrás") } },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            SettingsItem(
                icon = if (isDefault) Icons.Default.CheckCircle else Icons.Default.Lock,
                title = "App de SMS predeterminada",
                subtitle = if (isDefault) "SMS-C es tu app de SMS predeterminada"
                else "SMS-C no es la predeterminada. Toca para establecerla.",
                highlight = isDefault,
                onClick = {
                    if (!isDefault) onRequestDefault()
                    else open(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
                },
            )
            HorizontalDivider()
            SettingsItem(
                icon = Icons.Default.Notifications,
                title = "Notificaciones",
                subtitle = "Sonido, vibración y cómo se muestran los mensajes nuevos",
                onClick = {
                    if (Build.VERSION.SDK_INT >= 26) {
                        open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                    } else open(appDetails)
                },
            )
            HorizontalDivider()
            SettingsItem(
                icon = Icons.Default.Settings,
                title = "Permisos de la app",
                subtitle = "Mensajes, contactos y notificaciones",
                onClick = { open(appDetails) },
            )
        }
    }
}

@Composable
private fun SettingsItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    highlight: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon, null,
            tint = if (highlight) EncryptedGreen else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(16.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
