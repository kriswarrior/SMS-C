package com.smsc.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.smsc.app.data.Contact
import com.smsc.app.data.ContactsRepository
import com.smsc.app.data.PhoneUtils
import com.smsc.app.ui.Avatar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewChatScreen(onBack: () -> Unit, onPick: (String) -> Unit) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var numericKeyboard by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val contacts by produceState<List<Contact>>(emptyList()) {
        value = withContext(Dispatchers.IO) { ContactsRepository.allPhoneContacts(context) }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    val q = query.trim().lowercase()
    val qDigits = q.filter { it.isDigit() }
    val filtered = if (q.isEmpty()) contacts else contacts.filter {
        it.name.lowercase().contains(q) || (qDigits.length >= 2 && it.number.filter(Char::isDigit).contains(qDigits))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Nueva conversación") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Atrás") } },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Para:", style = MaterialTheme.typography.titleMedium)
                TextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Escribe un nombre o número") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (numericKeyboard) KeyboardType.Phone else KeyboardType.Text,
                        imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(onGo = {
                        if (PhoneUtils.looksLikeNumber(query)) onPick(PhoneUtils.clean(query))
                        else filtered.firstOrNull()?.let { onPick(it.number) }
                    }),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier.weight(1f).focusRequester(focus),
                )
                Text(
                    if (numericKeyboard) "ABC" else "123",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clickable { numericKeyboard = !numericKeyboard }.padding(8.dp),
                )
            }
            LazyColumn(Modifier.fillMaxSize()) {
                if (PhoneUtils.looksLikeNumber(query)) {
                    item {
                        Row(
                            Modifier.fillMaxWidth().clickable { onPick(PhoneUtils.clean(query)) }.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp).padding(8.dp))
                            Spacer(Modifier.width(16.dp))
                            Text("Enviar a ${query.trim()}", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
                if (contacts.isEmpty() && q.isEmpty()) {
                    item {
                        Text(
                            "Escribe un número de teléfono para empezar.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
                items(filtered, key = { it.name + it.number }) { c ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onPick(c.number) }.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(c.name, c.number, c.photoUri, 40.dp)
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text(c.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${c.type} · ${c.number}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
