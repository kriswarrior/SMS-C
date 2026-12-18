package com.smsc.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ripple
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.graphics.graphicsLayer
import com.smsc.app.ui.Motion
import com.smsc.app.ui.pressScale
import kotlinx.coroutines.delay
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.smsc.app.crypto.MessageCrypto
import com.smsc.app.crypto.PasswordStore
import com.smsc.app.data.Conversation
import com.smsc.app.data.SmsRepository
import com.smsc.app.ui.Avatar
import com.smsc.app.ui.listTime
import com.smsc.app.ui.rememberDataVersion
import com.smsc.app.ui.theme.EncryptedGreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Conversación + vista previa ya procesada (descifrada si se puede). */
private data class ConversationRow(val c: Conversation, val preview: String, val encrypted: Boolean, val chatEncrypted: Boolean)

/** Última lista cargada: al volver desde un chat se muestra al instante mientras se actualiza. */
@Volatile
private var cachedRows: List<ConversationRow>? = null

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ConversationListScreen(
    isDefault: Boolean,
    onRequestDefault: () -> Unit,
    onOpen: (Conversation) -> Unit,
    onNewChat: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val version = rememberDataVersion()
    var query by remember { mutableStateOf("") }
    var toDelete by remember { mutableStateOf<Conversation?>(null) }
    var menuOpen by remember { mutableStateOf(false) }

    val rows by produceState(cachedRows, version) {
        value = withContext(Dispatchers.IO) {
            val store = PasswordStore.get(context)
            SmsRepository.loadConversations(context).map { c ->
                val secret = if (c.isGroup) null else store.get(c.mainAddress)
                val snippet = c.snippet.ifBlank { "Mensaje multimedia" }
                if (MessageCrypto.isEncrypted(snippet)) {
                    val preview = when (val r = MessageCrypto.open(snippet, secret?.allPasswords.orEmpty())) {
                        is MessageCrypto.Result.Decrypted -> r.text
                        MessageCrypto.Result.NoPassword -> "Mensaje cifrado"
                        MessageCrypto.Result.WrongPassword -> "Mensaje cifrado (contraseña incorrecta)"
                        is MessageCrypto.Result.Plain -> r.text
                    }
                    ConversationRow(c, preview, true, secret != null)
                } else ConversationRow(c, snippet, false, secret != null)
            }.also { cachedRows = it }
        }
    }

    val listState = rememberLazyListState()
    // Como en Google Mensajes: el botón muestra el texto arriba del todo y se contrae al desplazarse
    val fabExpanded by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 } }
    // Entrada en cascada solo la primera vez que se ve cada conversación
    val entranceDone = remember { mutableSetOf<Long>() }
    val animateEntrance = remember { cachedRows == null }
    var fabVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { fabVisible = true }

    Scaffold(
        floatingActionButton = {
            AnimatedVisibility(
                visible = fabVisible,
                enter = scaleIn(Motion.gentleFloat, initialScale = 0.6f) + fadeIn(tween(Motion.MEDIUM, delayMillis = 120)),
            ) {
                val fabInteraction = remember { MutableInteractionSource() }
                ExtendedFloatingActionButton(
                    onClick = onNewChat,
                    expanded = fabExpanded,
                    icon = { Icon(Icons.Default.Edit, null) },
                    text = { Text("Iniciar chat") },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    interactionSource = fabInteraction,
                    modifier = Modifier.pressScale(fabInteraction),
                )
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
            // Barra de búsqueda tipo "píldora" + menú de opciones (⋮)
            Row(
                Modifier.statusBarsPadding().fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Buscar conversaciones") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    trailingIcon = {
                        AnimatedVisibility(
                            visible = query.isNotEmpty(),
                            enter = scaleIn(Motion.gentleFloat) + fadeIn(),
                            exit = scaleOut(tween(Motion.SHORT)) + fadeOut(tween(Motion.SHORT)),
                        ) {
                            IconButton(onClick = { query = "" }) { Icon(Icons.Default.Clear, "Borrar") }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                    modifier = Modifier.weight(1f),
                )
                Box {
                    IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, "Más opciones") }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Ajustes") },
                            leadingIcon = { Icon(Icons.Default.Settings, null) },
                            onClick = { menuOpen = false; onOpenSettings() },
                        )
                        DropdownMenuItem(
                            text = { Text("Sobre nosotros") },
                            leadingIcon = { Icon(Icons.Default.Info, null) },
                            onClick = { menuOpen = false; onOpenAbout() },
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = !isDefault,
                enter = expandVertically(tween(Motion.MEDIUM, easing = Motion.Emphasized)) + fadeIn(tween(Motion.MEDIUM)),
                exit = shrinkVertically(tween(Motion.MEDIUM, easing = Motion.Emphasized)) + fadeOut(tween(Motion.SHORT)),
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("SMS-C no es tu app de SMS predeterminada", fontWeight = FontWeight.Medium)
                        Text(
                            "Puedes leer y enviar, pero para recibir al instante, responder desde la notificación " +
                                "y marcar como leídos, establécela como predeterminada.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        TextButton(onClick = onRequestDefault, modifier = Modifier.align(Alignment.End)) {
                            Text("Establecer como predeterminada")
                        }
                    }
                }
            }

            val list = rows
            val state = when {
                list == null -> 0
                list.isEmpty() -> 1
                else -> 2
            }
            AnimatedContent(targetState = state, transitionSpec = { Motion.fadeThrough() }, label = "lista") { st ->
                when (st) {
                    0 -> SkeletonList()
                    1 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Aún no hay conversaciones", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    else -> {
                        val all = list.orEmpty()
                        val q = query.trim().lowercase()
                        val filtered = if (q.isEmpty()) all else all.filter {
                            it.c.title.lowercase().contains(q) || it.c.addresses.any { a -> a.contains(q) } ||
                                it.preview.lowercase().contains(q)
                        }
                        LazyColumn(Modifier.fillMaxSize(), state = listState) {
                            itemsIndexed(filtered, key = { _, r -> r.c.threadId }) { index, row ->
                                val entrance = remember {
                                    animateEntrance && q.isEmpty() && index < 14 && entranceDone.add(row.c.threadId)
                                }
                                ConversationItem(
                                    row,
                                    entranceDelay = if (entrance) index * 35 else -1,
                                    onClick = { onOpen(row.c) },
                                    onLongClick = { toDelete = row.c },
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = tween(Motion.MEDIUM),
                                        placementSpec = Motion.gentleOffset,
                                        fadeOutSpec = tween(Motion.SHORT),
                                    ),
                                )
                            }
                            item { Spacer(Modifier.height(88.dp)) }
                        }
                    }
                }
            }
        }
    }

    toDelete?.let { c ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("¿Eliminar conversación?") },
            text = {
                Text(
                    if (isDefault) "Se eliminarán todos los mensajes con ${c.title}. No se puede deshacer."
                    else "Para eliminar conversaciones, SMS-C debe ser tu app de SMS predeterminada."
                )
            },
            confirmButton = {
                if (isDefault) TextButton(onClick = {
                    scope.launch(Dispatchers.IO) { SmsRepository.deleteThread(context, c.threadId) }
                    toDelete = null
                }) { Text("Eliminar") }
                else TextButton(onClick = { toDelete = null; onRequestDefault() }) { Text("Establecer") }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancelar") } },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationItem(
    row: ConversationRow,
    entranceDelay: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = row.c
    val unread = c.unreadCount > 0
    // Entrada en cascada: cada fila sube un poco y aparece, con un pequeño retraso según su posición
    val progress = remember { Animatable(if (entranceDelay >= 0) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (entranceDelay >= 0) {
            delay(entranceDelay.toLong())
            progress.animateTo(1f, tween(Motion.MEDIUM + 80, easing = Motion.EmphasizedDecelerate))
        }
    }
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = progress.value
                translationY = (1f - progress.value) * 24.dp.toPx()
            }
            .pressScale(interaction, 0.98f)
            .combinedClickable(
                interactionSource = interaction,
                indication = ripple(),
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(c.title, c.mainAddress, c.photoUri, 48.dp)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    c.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    fontWeight = if (unread) FontWeight.Bold else FontWeight.Normal,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (row.chatEncrypted) {
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Default.Lock, "Chat cifrado", tint = EncryptedGreen, modifier = Modifier.size(14.dp))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (c.hasError) {
                    Icon(Icons.Default.Warning, "Error", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                }
                if (row.encrypted) {
                    Icon(Icons.Default.Lock, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    row.preview.replace('\n', ' '), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (unread) FontWeight.Bold else FontWeight.Normal,
                    color = if (unread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                listTime(c.date), style = MaterialTheme.typography.labelMedium,
                fontWeight = if (unread) FontWeight.Bold else FontWeight.Normal,
                color = if (unread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AnimatedVisibility(
                visible = unread,
                enter = scaleIn(Motion.gentleFloat) + fadeIn(),
                exit = scaleOut(tween(Motion.SHORT)) + fadeOut(tween(Motion.SHORT)),
            ) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
                    Text(
                        if (c.unreadCount > 99) "99+" else c.unreadCount.toString(),
                        color = MaterialTheme.colorScheme.onPrimary,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}

/** Filas "fantasma" que laten suavemente mientras se cargan las conversaciones. */
@Composable
private fun SkeletonList() {
    val transition = rememberInfiniteTransition(label = "esqueleto")
    val alpha by transition.animateFloat(
        initialValue = 0.45f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(800, easing = Motion.Emphasized), RepeatMode.Reverse),
        label = "alpha",
    )
    val shade = MaterialTheme.colorScheme.surfaceContainerHigh
    Column(Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha }) {
        repeat(8) { i ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(CircleShape).background(shade))
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Box(Modifier.fillMaxWidth(0.35f + (i % 3) * 0.12f).height(14.dp).clip(RoundedCornerShape(7.dp)).background(shade))
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.fillMaxWidth(0.6f + (i % 2) * 0.2f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(shade))
                }
            }
        }
    }
}
