package com.smsc.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.telephony.SmsMessage
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import com.smsc.app.ui.Motion
import com.smsc.app.ui.pressScale
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.smsc.app.crypto.MessageCrypto
import com.smsc.app.crypto.PasswordStore
import com.smsc.app.data.ContactsRepository
import com.smsc.app.data.Message
import com.smsc.app.data.MessageState
import com.smsc.app.data.PhoneUtils
import com.smsc.app.data.SmsRepository
import com.smsc.app.sms.Notifications
import com.smsc.app.sms.SmsSender
import com.smsc.app.ui.Avatar
import com.smsc.app.ui.dayHeader
import com.smsc.app.ui.fullDate
import com.smsc.app.ui.loadBitmap
import com.smsc.app.ui.rememberDataVersion
import com.smsc.app.ui.sameDay
import com.smsc.app.ui.theme.EncryptedGreen
import com.smsc.app.ui.theme.IncomingBubble
import com.smsc.app.ui.theme.OutgoingBubble
import com.smsc.app.ui.timeOnly
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class UiMessage(val m: Message, val result: MessageCrypto.Result)

private sealed interface ChatItem {
    data class Header(val text: String, val key: String) : ChatItem
    data class Msg(val ui: UiMessage, val showAvatar: Boolean) : ChatItem
}

private data class ChatData(
    val addresses: List<String>,
    val title: String,
    val photo: Uri?,
    val encrypted: Boolean,
    val messages: List<UiMessage>,
)

/**
 * Memoria de los últimos chats abiertos: al volver a entrar se muestran al instante y se
 * actualizan en segundo plano. Guarda como máximo 15 chats (los menos usados se descartan).
 */
private object ChatCache {
    private val map = object : LinkedHashMap<Long, ChatData>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, ChatData>?) = size > 15
    }

    @Synchronized fun get(threadId: Long): ChatData? = if (threadId > 0) map[threadId] else null
    @Synchronized fun put(threadId: Long, data: ChatData) { if (threadId > 0) map[threadId] = data }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    threadId: Long,
    address: String,
    initialDraft: String,
    isDefault: Boolean,
    onBack: () -> Unit,
    onOpenInfo: () -> Unit,
    onSetupEncryption: () -> Unit,
    onRequestDefault: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val version = rememberDataVersion()
    var thread by remember { mutableLongStateOf(threadId) }
    var draft by rememberSaveable { mutableStateOf(initialDraft) }
    var details by remember { mutableStateOf<UiMessage?>(null) }

    val data by produceState(ChatCache.get(threadId), version, thread) {
        value = withContext(Dispatchers.IO) {
            if (thread <= 0) thread = SmsRepository.threadIdFor(context, address)
            val addresses = SmsRepository.addressesForThread(context, thread).ifEmpty { listOf(address) }
            val single = addresses.size == 1
            val store = PasswordStore.get(context)
            val secret = if (single) store.get(addresses[0]) else null
            val passwords = secret?.allPasswords.orEmpty()
            val msgs = SmsRepository.loadMessages(context, thread).map { m ->
                UiMessage(m, MessageCrypto.open(m.body, passwords))
            }
            ChatData(
                addresses = addresses,
                title = addresses.joinToString(", ") { ContactsRepository.displayName(context, it) },
                photo = if (single) ContactsRepository.lookup(context, addresses[0]).photoUri else null,
                encrypted = secret != null,
                messages = msgs,
            ).also { ChatCache.put(thread, it) }
        }
    }

    // Mientras el chat está visible: no notificar sus mensajes y marcarlos como leídos.
    LifecycleResumeEffect(thread) {
        Notifications.visibleThreadId = thread
        Notifications.cancel(context, thread)
        onPauseOrDispose { Notifications.visibleThreadId = -1 }
    }
    LaunchedEffect(data) {
        val d = data ?: return@LaunchedEffect
        if (d.messages.any { it.m.incoming && (!it.m.read || !it.m.seen) }) {
            withContext(Dispatchers.IO) { SmsRepository.markThreadRead(context, thread) }
        }
    }

    val d = data
    val isGroup = (d?.addresses?.size ?: 1) > 1
    val mainAddress = d?.addresses?.firstOrNull() ?: address
    val canReply = !isGroup && mainAddress.any { it.isDigit() } && mainAddress.none { it.isLetter() }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Atrás") } },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable(enabled = !isGroup, onClick = onOpenInfo),
                    ) {
                        val title = d?.title ?: ContactsRepository.displayName(context, address)
                        Avatar(title, mainAddress, d?.photo, 36.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                            AnimatedVisibility(
                                visible = d?.encrypted == true,
                                enter = expandVertically(tween(Motion.MEDIUM, easing = Motion.Emphasized)) + fadeIn(),
                                exit = shrinkVertically(tween(Motion.MEDIUM, easing = Motion.Emphasized)) + fadeOut(),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Lock, null, tint = EncryptedGreen, modifier = Modifier.size(12.dp))
                                    Text(" Cifrado", style = MaterialTheme.typography.labelSmall, color = EncryptedGreen)
                                }
                            }
                        }
                    }
                },
                actions = {
                    if (!isGroup && canReply) IconButton(onClick = {
                        context.startActivity(Intent(Intent.ACTION_DIAL, "tel:${Uri.encode(mainAddress)}".toUri()))
                    }) { Icon(Icons.Default.Call, "Llamar") }
                    if (!isGroup) IconButton(onClick = onOpenInfo) { Icon(Icons.Default.Info, "Detalles del contacto") }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()).imePadding()) {
            AnimatedVisibility(
                visible = !isGroup && d != null,
                enter = expandVertically(tween(Motion.MEDIUM, easing = Motion.Emphasized)) + fadeIn(tween(Motion.MEDIUM)),
                exit = shrinkVertically(tween(Motion.SHORT)) + fadeOut(tween(Motion.SHORT)),
            ) {
                EncryptionBanner(d?.encrypted == true, onSetupEncryption)
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(targetState = d != null, transitionSpec = { Motion.fadeThrough() }, label = "carga") { loaded ->
                    val current = data
                    if (loaded && current != null) MessageList(
                        current, isGroup, isDefault,
                        onSetupEncryption = onSetupEncryption,
                        onDetails = { details = it },
                        onRequestDefault = onRequestDefault,
                    ) else LoadingBubbles()
                }
            }

            if (canReply) {
                Composer(
                    draft = draft,
                    encrypted = d?.encrypted == true,
                    onDraftChange = { draft = it },
                    onSend = {
                        val text = draft.trim()
                        if (text.isNotEmpty()) {
                            SmsSender.send(context, mainAddress, text) { error ->
                                if (error != null) Toast.makeText(context, "No se pudo enviar: $error", Toast.LENGTH_LONG).show()
                            }
                            draft = ""
                        }
                    },
                )
            } else {
                Text(
                    when {
                        isGroup -> "Las conversaciones de grupo (MMS) solo se pueden leer en esta versión."
                        else -> "No puedes responder a este remitente."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                )
            }
        }
    }

    details?.let { DetailsDialog(it, d?.title.orEmpty()) { details = null } }
}

@Composable
private fun EncryptionBanner(encrypted: Boolean, onSetup: () -> Unit) {
    val bg by animateColorAsState(
        if (encrypted) Color(0xFFE6F4EA) else MaterialTheme.colorScheme.surfaceContainer, tween(Motion.LONG), label = "banner",
    )
    val fg by animateColorAsState(
        if (encrypted) EncryptedGreen else MaterialTheme.colorScheme.onSurfaceVariant, tween(Motion.LONG), label = "bannerTxt",
    )
    Row(
        Modifier
            .fillMaxWidth()
            .background(bg)
            .clickable(onClick = onSetup)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Default.Lock, null, modifier = Modifier.size(14.dp), tint = fg)
        Spacer(Modifier.width(6.dp))
        AnimatedContent(targetState = encrypted, transitionSpec = { Motion.fadeThrough() }, label = "bannerTexto") { enc ->
            Text(
                if (enc) "Los mensajes que envíes en este chat se cifran de extremo a extremo"
                else "Mensajes sin cifrar · Toca para configurar el cifrado",
                style = MaterialTheme.typography.labelMedium,
                color = fg,
            )
        }
    }
}

@Composable
private fun MessageList(
    d: ChatData,
    isGroup: Boolean,
    isDefault: Boolean,
    onSetupEncryption: () -> Unit,
    onDetails: (UiMessage) -> Unit,
    onRequestDefault: () -> Unit,
) {
    // Lista invertida: el mensaje más reciente queda abajo y la vista arranca ahí.
    val items = remember(d.messages) {
        val out = mutableListOf<ChatItem>()
        d.messages.forEachIndexed { i, ui ->
            val prev = d.messages.getOrNull(i - 1)
            if (prev == null || !sameDay(prev.m.date, ui.m.date)) out += ChatItem.Header(dayHeader(ui.m.date), "h${ui.m.date}")
            val next = d.messages.getOrNull(i + 1)
            val lastOfGroup = next == null || next.m.incoming != ui.m.incoming || next.m.address != ui.m.address ||
                !sameDay(next.m.date, ui.m.date)
            out += ChatItem.Msg(ui, ui.m.incoming && lastOfGroup)
        }
        out.reversed()
    }
    val listState = rememberLazyListState()
    LaunchedEffect(d.messages.size) { if (d.messages.isNotEmpty()) listState.animateScrollToItem(0) }
    // Los mensajes que ya estaban al abrir el chat no se animan; los que llegan o se envían después, sí.
    val initialKeys = remember { d.messages.map { msgKey(it.m) }.toHashSet() }

    if (d.messages.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Escribe el primer mensaje", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    LazyColumn(
        state = listState,
        reverseLayout = true,
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp),
    ) {
        items(items, key = {
            when (it) {
                is ChatItem.Header -> it.key
                is ChatItem.Msg -> msgKey(it.ui.m)
            }
        }) { item ->
            val itemModifier = Modifier.animateItem(
                fadeInSpec = tween(Motion.MEDIUM),
                placementSpec = Motion.gentleOffset,
                fadeOutSpec = tween(Motion.SHORT),
            )
            when (item) {
                is ChatItem.Header -> Text(
                    item.text,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = itemModifier.fillMaxWidth().padding(vertical = 12.dp),
                )
                is ChatItem.Msg -> MessageBubble(
                    item.ui, d, item.showAvatar, isGroup, isDefault,
                    onSetupEncryption, onDetails, onRequestDefault,
                    isNew = msgKey(item.ui.m) !in initialKeys,
                    modifier = itemModifier,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    ui: UiMessage,
    d: ChatData,
    showAvatar: Boolean,
    isGroup: Boolean,
    isDefault: Boolean,
    onSetupEncryption: () -> Unit,
    onDetails: (UiMessage) -> Unit,
    onRequestDefault: () -> Unit,
    isNew: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val m = ui.m
    // Los mensajes nuevos "brotan" desde su esquina (abajo a la derecha si los envías tú, a la izquierda si los recibes)
    val appear = remember { Animatable(if (isNew) 0f else 1f) }
    LaunchedEffect(Unit) { if (isNew) appear.animateTo(1f, Motion.gentleFloat) }
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val (text, isError) = when (val r = ui.result) {
        is MessageCrypto.Result.Plain -> r.text to false
        is MessageCrypto.Result.Decrypted -> r.text to false
        MessageCrypto.Result.NoPassword ->
            "🔒 Este mensaje está cifrado y no puedes leerlo porque este chat no tiene el cifrado activado.\n" +
                "Toca aquí y establece la misma contraseña que acordaste con esta persona." to true
        MessageCrypto.Result.WrongPassword ->
            "🔒 No se pudo descifrar: la contraseña de este chat no coincide con la que usó quien lo envió.\n" +
                "Comprueben que ambos escribieron exactamente la misma contraseña (mayúsculas y símbolos incluidos)." to true
    }

    val bubbleColor = when {
        isError -> Color(0xFFFCE8E6)
        m.incoming -> IncomingBubble
        else -> OutgoingBubble
    }
    val shape = RoundedCornerShape(
        topStart = 20.dp, topEnd = 20.dp,
        bottomStart = if (m.incoming) 4.dp else 20.dp,
        bottomEnd = if (m.incoming) 20.dp else 4.dp,
    )

    val bubbleColorAnimated by animateColorAsState(bubbleColor, tween(Motion.MEDIUM), label = "burbuja")
    Row(
        modifier
            .fillMaxWidth()
            .graphicsLayer {
                val p = appear.value
                alpha = p.coerceIn(0f, 1f)
                scaleX = 0.82f + 0.18f * p
                scaleY = 0.82f + 0.18f * p
                translationY = (1f - p) * 18.dp.toPx()
                transformOrigin = TransformOrigin(if (m.incoming) 0f else 1f, 1f)
            }
            .padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalArrangement = if (m.incoming) Arrangement.Start else Arrangement.End,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (m.incoming) {
            Box(Modifier.width(36.dp)) {
                if (showAvatar) {
                    val name = if (isGroup) ContactsRepository.displayName(context, m.address) else d.title
                    Avatar(name, m.address.ifBlank { d.addresses.first() }, if (isGroup) null else d.photo, 28.dp)
                }
            }
        }
        Column(
            horizontalAlignment = if (m.incoming) Alignment.Start else Alignment.End,
            modifier = Modifier.widthIn(max = 300.dp),
        ) {
            if (isGroup && m.incoming && m.address.isNotBlank()) {
                Text(
                    ContactsRepository.displayName(context, m.address),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp, bottom = 2.dp),
                )
            }
            Box {
                Surface(
                    color = bubbleColorAnimated,
                    shape = shape,
                    modifier = Modifier.clip(shape).combinedClickable(
                        onClick = {
                            when {
                                ui.result == MessageCrypto.Result.NoPassword || ui.result == MessageCrypto.Result.WrongPassword -> onSetupEncryption()
                                m.state == MessageState.FAILED && !m.isMms && isDefault -> SmsSender.resend(context, m.uri) { e -> if (e != null) Toast.makeText(context, "No se pudo enviar: $e", Toast.LENGTH_LONG).show() }
                                m.state == MessageState.FAILED && !isDefault -> onRequestDefault()
                            }
                        },
                        onLongClick = { menu = true },
                    ),
                ) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        m.images.forEach { MmsImage(it) }
                        if (m.otherAttachments > 0) {
                            Text("📎 ${m.otherAttachments} archivo(s) adjunto(s)", fontStyle = FontStyle.Italic)
                        }
                        if (!m.subject.isNullOrBlank()) Text(m.subject, fontWeight = FontWeight.Bold)
                        if (text.isNotEmpty()) Text(
                            text,
                            style = if (isError) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                            fontStyle = if (isError) FontStyle.Italic else FontStyle.Normal,
                            color = if (isError) Color(0xFF8C1D18) else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    if (!isError && text.isNotEmpty()) DropdownMenuItem(text = { Text("Copiar texto") }, onClick = {
                        menu = false
                        copy(context, text)
                    })
                    if (m.state == MessageState.FAILED && !m.isMms && isDefault) {
                        DropdownMenuItem(text = { Text("Reintentar envío") }, onClick = {
                            menu = false
                            SmsSender.resend(context, m.uri) { e -> if (e != null) Toast.makeText(context, "No se pudo enviar: $e", Toast.LENGTH_LONG).show() }
                        })
                    }
                    DropdownMenuItem(text = { Text("Ver detalles") }, onClick = { menu = false; onDetails(ui) })
                    DropdownMenuItem(text = { Text("Eliminar") }, onClick = { menu = false; confirmDelete = true })
                }
            }
            MessageFooter(ui)
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("¿Eliminar mensaje?") },
            text = {
                Text(
                    if (isDefault) "Se eliminará de este teléfono."
                    else "Para eliminar mensajes, SMS-C debe ser tu app de SMS predeterminada."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    if (isDefault) Thread { SmsRepository.deleteMessage(context, m) }.start() else onRequestDefault()
                }) { Text(if (isDefault) "Eliminar" else "Establecer") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }
}

/** Línea pequeña bajo cada burbuja: estado de cifrado · hora · estado de envío. */
@Composable
private fun MessageFooter(ui: UiMessage) {
    val m = ui.m
    val parts = mutableListOf<String>()
    val encrypted = ui.result !is MessageCrypto.Result.Plain
    parts += when (ui.result) {
        is MessageCrypto.Result.Decrypted -> "Mensaje cifrado"
        MessageCrypto.Result.NoPassword, MessageCrypto.Result.WrongPassword -> "Cifrado · no se pudo leer"
        is MessageCrypto.Result.Plain -> "Mensaje no cifrado"
    }
    parts += timeOnly(m.date)
    if (!m.incoming) parts += when (m.state) {
        MessageState.SENDING -> "Enviando…"
        MessageState.SENT -> "Enviado"
        MessageState.DELIVERED -> "Entregado"
        MessageState.FAILED -> "No enviado · Toca para reintentar"
        else -> ""
    }
    val color = when {
        m.state == MessageState.FAILED -> MaterialTheme.colorScheme.error
        ui.result is MessageCrypto.Result.Decrypted -> EncryptedGreen
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        if (encrypted) {
            Icon(Icons.Default.Lock, null, tint = color, modifier = Modifier.size(11.dp))
            Spacer(Modifier.width(3.dp))
        }
        val animatedColor by animateColorAsState(color, tween(Motion.MEDIUM), label = "pie")
        AnimatedContent(
            targetState = parts.filter { it.isNotEmpty() }.joinToString(" · "),
            transitionSpec = {
                (fadeIn(tween(Motion.MEDIUM)) + slideInVertically(tween(Motion.MEDIUM, easing = Motion.Emphasized)) { it / 2 }) togetherWith
                    (fadeOut(tween(Motion.SHORT)) + slideOutVertically(tween(Motion.SHORT)) { -it / 2 })
            },
            label = "estado",
        ) { label -> Text(label, fontSize = 11.sp, color = animatedColor) }
    }
}

@Composable
private fun MmsImage(uri: Uri) {
    val context = LocalContext.current
    val bmp by produceState<ImageBitmap?>(null, uri) { value = loadBitmap(context, uri, 600) }
    bmp?.let {
        Image(
            it, "Imagen", contentScale = ContentScale.Fit,
            modifier = Modifier.widthIn(max = 260.dp).heightIn(max = 320.dp).clip(RoundedCornerShape(12.dp)).padding(bottom = 6.dp),
        )
    } ?: Text("🖼 Imagen", fontStyle = FontStyle.Italic)
}

@Composable
private fun Composer(draft: String, encrypted: Boolean, onDraftChange: (String) -> Unit, onSend: () -> Unit) {
    val segments = remember(draft, encrypted) { smsCount(draft, encrypted) }
    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainer)
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        TextField(
            value = draft,
            onValueChange = onDraftChange,
            placeholder = { Text(if (encrypted) "Mensaje cifrado" else "Mensaje de texto") },
            leadingIcon = if (encrypted) {
                { Icon(Icons.Default.Lock, "Cifrado", tint = EncryptedGreen, modifier = Modifier.size(18.dp)) }
            } else null,
            shape = RoundedCornerShape(24.dp),
            maxLines = 6,
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
            modifier = Modifier.weight(1f).animateContentSize(tween(Motion.SHORT + 50, easing = Motion.Emphasized)),
        )
        Spacer(Modifier.width(8.dp))
        val ready = draft.isNotBlank()
        val scope = rememberCoroutineScope()
        val btnColor by animateColorAsState(
            if (ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
            tween(Motion.MEDIUM), label = "enviarFondo",
        )
        val iconColor by animateColorAsState(
            if (ready) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            tween(Motion.MEDIUM), label = "enviarIcono",
        )
        val readyScale by animateFloatAsState(if (ready) 1f else 0.9f, Motion.gentleFloat, label = "enviarEscala")
        // "Despegue" del avión de papel: sale por la derecha y vuelve a entrar desde la izquierda
        val fly = remember { Animatable(0f) }
        val interaction = remember { MutableInteractionSource() }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AnimatedVisibility(
                visible = ready && segments > 1,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                AnimatedContent(targetState = segments, transitionSpec = { Motion.fadeThrough() }, label = "segmentos") { n ->
                    Text("$n SMS", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(
                onClick = {
                    onSend()
                    scope.launch {
                        fly.animateTo(1f, tween(160, easing = Motion.EmphasizedAccelerate))
                        fly.snapTo(-1f)
                        fly.animateTo(0f, Motion.gentleFloat)
                    }
                },
                enabled = ready,
                interactionSource = interaction,
                modifier = Modifier
                    .size(48.dp)
                    .pressScale(interaction, 0.88f)
                    .graphicsLayer { scaleX = readyScale; scaleY = readyScale }
                    .clip(CircleShape)
                    .background(btnColor),
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Send, "Enviar",
                    tint = iconColor,
                    modifier = Modifier.graphicsLayer {
                        translationX = fly.value * 22.dp.toPx()
                        translationY = -fly.value.coerceAtLeast(0f) * 8.dp.toPx()
                        alpha = 1f - kotlin.math.abs(fly.value)
                    },
                )
            }
        }
    }
}

/** Cuántos SMS ocupará el texto (el cifrado añade ~50 caracteres y usa solo caracteres GSM). */
private fun smsCount(text: String, encrypted: Boolean): Int = runCatching {
    if (text.isEmpty()) return 0
    val payload = if (encrypted) {
        val bytes = 1 + MessageCrypto.SALT_LEN + 12 + text.toByteArray().size + 16
        MessageCrypto.PREFIX + "A".repeat((bytes + 2) / 3 * 4)
    } else text
    SmsMessage.calculateLength(payload, false)[0]
}.getOrDefault(1)

@Composable
private fun DetailsDialog(ui: UiMessage, title: String, onDismiss: () -> Unit) {
    val m = ui.m
    val rows = buildList {
        add("Tipo" to if (m.isMms) "MMS (multimedia)" else "SMS")
        add((if (m.incoming) "De" else "Para") to (if (m.incoming && m.address.isNotBlank()) PhoneUtils.format(m.address) else title))
        if (m.incoming) {
            if (m.dateSent > 0) add("Enviado" to fullDate(m.dateSent))
            add("Recibido" to fullDate(m.date))
            add("Leído" to if (m.read) "Sí" else "No")
        } else {
            add("Creado" to fullDate(m.date))
            if (m.dateSent > 0) add("Enviado" to fullDate(m.dateSent))
            add(
                "Estado" to when (m.state) {
                    MessageState.SENDING -> "Enviando"
                    MessageState.SENT -> "Enviado (sin confirmación de entrega)"
                    MessageState.DELIVERED -> "Entregado al destinatario"
                    MessageState.FAILED -> "No enviado"
                    else -> "—"
                }
            )
        }
        add(
            "Cifrado" to when (ui.result) {
                is MessageCrypto.Result.Plain -> "No"
                is MessageCrypto.Result.Decrypted -> "Sí (AES-256-GCM), descifrado correctamente"
                MessageCrypto.Result.NoPassword -> "Sí, pero este chat no tiene contraseña"
                MessageCrypto.Result.WrongPassword -> "Sí, pero la contraseña no coincide"
            }
        )
        if (m.errorCode != 0) add("Código de error" to m.errorCode.toString())
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Detalles del mensaje") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { (k, v) ->
                    Column {
                        Text(k, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(v, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } },
    )
}

private fun copy(context: Context, text: String) {
    val cm = context.getSystemService(ClipboardManager::class.java)
    cm.setPrimaryClip(ClipData.newPlainText("Mensaje", text))
    Toast.makeText(context, "Texto copiado", Toast.LENGTH_SHORT).show()
}

private fun msgKey(m: Message) = (if (m.isMms) "mms" else "sms") + m.id

/** Burbujas "fantasma" que laten mientras se cargan los mensajes. */
@Composable
private fun LoadingBubbles() {
    val transition = rememberInfiniteTransition(label = "cargando")
    val alpha by transition.animateFloat(
        initialValue = 0.4f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(750, easing = Motion.Emphasized), RepeatMode.Reverse),
        label = "alpha",
    )
    val widths = listOf(0.55f, 0.4f, 0.65f, 0.35f, 0.5f, 0.6f)
    Column(
        Modifier.fillMaxSize().padding(12.dp).graphicsLayer { this.alpha = alpha },
        verticalArrangement = Arrangement.Bottom,
    ) {
        widths.forEachIndexed { i, w ->
            val incoming = i % 2 == 0
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = if (incoming) Arrangement.Start else Arrangement.End) {
                Box(
                    Modifier
                        .fillMaxWidth(w)
                        .height(40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (incoming) IncomingBubble else OutgoingBubble)
                )
            }
        }
        Text(
            "Cargando mensajes…",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
    }
}
