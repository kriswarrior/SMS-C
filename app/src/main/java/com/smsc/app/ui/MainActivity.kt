package com.smsc.app.ui

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Telephony
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.smsc.app.data.ContactsRepository
import com.smsc.app.data.PhoneUtils
import com.smsc.app.data.SmsRepository
import com.smsc.app.sms.Notifications
import com.smsc.app.ui.screens.AboutScreen
import com.smsc.app.ui.screens.ChatScreen
import com.smsc.app.ui.screens.ContactInfoScreen
import com.smsc.app.ui.screens.ConversationListScreen
import com.smsc.app.ui.screens.EncryptionSetupScreen
import com.smsc.app.ui.screens.NewChatScreen
import com.smsc.app.ui.screens.PermissionsScreen
import com.smsc.app.ui.screens.SettingsScreen
import com.smsc.app.ui.theme.SmsCTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Pantallas de la app. */
sealed interface Screen {
    data object Conversations : Screen
    data class NewChat(val draft: String = "") : Screen
    data class Chat(val threadId: Long, val address: String, val draft: String = "") : Screen
    data class ContactInfo(val threadId: Long, val address: String) : Screen
    data class EncryptionSetup(val address: String) : Screen
    data object Settings : Screen
    data object About : Screen
}

class MainActivity : ComponentActivity() {

    private val backStack = mutableStateListOf<Screen>(Screen.Conversations)
    private var permissionsVersion by mutableIntStateOf(0)
    var isDefaultSms by mutableStateOf(false)
        private set

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            ContactsRepository.clearCache()
            refreshState()
        }

    private val roleLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            refreshState()
            // Al ser predeterminada Android concede los permisos de SMS; pedir el resto (contactos, notificaciones)
            if (isDefaultSms) requestPermissions()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        refreshState()
        handleIntent(intent)
        setContent {
            SmsCTheme {
                // Leer permissionsVersion hace que la pantalla se recomponga al conceder permisos
                val ready = permissionsVersion >= 0 && hasSmsPermissions()
                AnimatedContent(
                    targetState = ready,
                    transitionSpec = { Motion.fadeThrough() },
                    label = "permisos",
                ) { ok ->
                    if (!ok) {
                        PermissionsScreen(
                            isDefault = isDefaultSms,
                            onRequestDefault = ::requestDefaultSmsRole,
                            onRequestPermissions = ::requestPermissions,
                        )
                    } else {
                        BackHandler(enabled = backStack.size > 1) { pop() }
                        AppNavigation()
                    }
                }
            }
        }
    }

    @Composable
    private fun AppNavigation() {
        // Transición entre pantallas: al avanzar la nueva entra desde la derecha; al volver, al revés.
        AnimatedContent(
            targetState = backStack.toList(),
            transitionSpec = { Motion.sharedAxisX(forward = targetState.size >= initialState.size) },
            contentKey = { it.last() },
            label = "navegacion",
        ) { stack ->
            ScreenContent(stack.last())
        }
    }

    @Composable
    private fun ScreenContent(s: Screen) {
        when (s) {
            Screen.Conversations -> ConversationListScreen(
                isDefault = isDefaultSms,
                onRequestDefault = ::requestDefaultSmsRole,
                onOpen = { push(Screen.Chat(it.threadId, it.mainAddress)) },
                onNewChat = { push(Screen.NewChat()) },
                onOpenSettings = { push(Screen.Settings) },
                onOpenAbout = { push(Screen.About) },
            )
            Screen.Settings -> SettingsScreen(
                isDefault = isDefaultSms,
                onBack = ::pop,
                onRequestDefault = ::requestDefaultSmsRole,
            )
            Screen.About -> AboutScreen(onBack = ::pop)
            is Screen.NewChat -> NewChatScreen(
                onBack = ::pop,
                onPick = { address -> openChatFor(address, s.draft, replace = true) },
            )
            is Screen.Chat -> ChatScreen(
                threadId = s.threadId,
                address = s.address,
                initialDraft = s.draft,
                isDefault = isDefaultSms,
                onBack = ::pop,
                onOpenInfo = { push(Screen.ContactInfo(s.threadId, s.address)) },
                onSetupEncryption = { push(Screen.ContactInfo(s.threadId, s.address)) },
                onRequestDefault = ::requestDefaultSmsRole,
            )
            is Screen.ContactInfo -> ContactInfoScreen(
                threadId = s.threadId,
                address = s.address,
                onBack = ::pop,
                onSetupEncryption = { push(Screen.EncryptionSetup(s.address)) },
                onDeleted = { backStack.removeAll { it !is Screen.Conversations } },
            )
            is Screen.EncryptionSetup -> EncryptionSetupScreen(
                address = s.address,
                onBack = ::pop,
                onDone = ::pop,
            )
        }
    }

    private fun push(s: Screen) { backStack.add(s) }
    private fun pop() { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }

    private fun openChatFor(address: String, draft: String, replace: Boolean) {
        lifecycleScope.launch {
            val threadId = withContext(Dispatchers.IO) { SmsRepository.threadIdFor(this@MainActivity, address) }
            if (replace && backStack.last() is Screen.NewChat) pop()
            if (backStack.size > 1) backStack.removeAll { it !is Screen.Conversations }
            push(Screen.Chat(threadId, address, draft))
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        refreshState()
    }

    /** Abrir un chat desde una notificación, un enlace sms:, "compartir texto", etc. */
    private fun handleIntent(intent: Intent?) {
        intent ?: return
        val threadIdExtra = intent.getLongExtra(Notifications.EXTRA_THREAD_ID, -2)
        val addressExtra = intent.getStringExtra(Notifications.EXTRA_ADDRESS)
        when {
            addressExtra != null && threadIdExtra != -2L -> {
                if (threadIdExtra > 0) {
                    backStack.removeAll { it !is Screen.Conversations }
                    push(Screen.Chat(threadIdExtra, addressExtra))
                } else openChatFor(addressExtra, "", replace = false)
            }
            intent.action == Intent.ACTION_SENDTO || (intent.action == Intent.ACTION_SEND && intent.data != null) ||
                intent.action == Intent.ACTION_VIEW && intent.data?.scheme?.startsWith("sms") == true -> {
                val data: Uri = intent.data ?: return
                val address = Uri.decode(data.schemeSpecificPart.substringBefore('?')).split(',', ';').first()
                val body = intent.getStringExtra("sms_body") ?: intent.getStringExtra(Intent.EXTRA_TEXT)
                    ?: data.schemeSpecificPart.substringAfter("body=", "").let(Uri::decode)
                if (address.isNotBlank()) openChatFor(PhoneUtils.clean(address), body, replace = false)
                else push(Screen.NewChat(body))
            }
            intent.action == Intent.ACTION_SEND && intent.type == "text/plain" -> {
                push(Screen.NewChat(intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()))
            }
        }
        setIntent(Intent(this, MainActivity::class.java))
    }

    private fun refreshState() {
        isDefaultSms = PhoneUtils.isDefaultSmsApp(this)
        permissionsVersion++
    }

    private fun hasSmsPermissions(): Boolean = has(this, Manifest.permission.READ_SMS)

    private fun requestPermissions() {
        val perms = mutableListOf(
            Manifest.permission.READ_SMS,
            Manifest.permission.SEND_SMS,
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.READ_CONTACTS,
        )
        if (Build.VERSION.SDK_INT >= 33) perms += Manifest.permission.POST_NOTIFICATIONS
        permissionLauncher.launch(perms.toTypedArray())
    }

    private fun requestDefaultSmsRole() {
        val intent = if (Build.VERSION.SDK_INT >= 29) {
            val rm = getSystemService(RoleManager::class.java)
            if (rm == null || !rm.isRoleAvailable(RoleManager.ROLE_SMS)) return
            rm.createRequestRoleIntent(RoleManager.ROLE_SMS)
        } else {
            Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT)
                .putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, packageName)
        }
        runCatching { roleLauncher.launch(intent) }
    }

    companion object {
        fun has(context: Context, perm: String) =
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }
}
