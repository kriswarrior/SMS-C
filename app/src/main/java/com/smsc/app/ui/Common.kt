package com.smsc.app.ui

import android.content.Context
import android.database.ContentObserver
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.text.format.DateUtils
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.smsc.app.crypto.PasswordStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Contador que aumenta cada vez que cambia la base de datos de SMS o las contraseñas de cifrado.
 * Las pantallas lo usan como clave para recargar: así todo se actualiza en tiempo real.
 */
@Composable
fun rememberDataVersion(): Int {
    val context = LocalContext.current
    var version by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) {
        val handler = Handler(Looper.getMainLooper())
        val observer = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) { version++ }
        }
        val cr = context.contentResolver
        runCatching { cr.registerContentObserver("content://mms-sms/".toUri(), true, observer) }
        runCatching { cr.registerContentObserver("content://sms/".toUri(), true, observer) }
        val store = PasswordStore.get(context)
        val listener: () -> Unit = { handler.post { version++ } }
        store.addListener(listener)
        onDispose {
            cr.unregisterContentObserver(observer)
            store.removeListener(listener)
        }
    }
    return version
}

private val avatarColors = listOf(
    Color(0xFF1A73E8), Color(0xFFD93025), Color(0xFF188038), Color(0xFFE37400),
    Color(0xFF9334E6), Color(0xFF007B83), Color(0xFFC5221F), Color(0xFF3949AB),
)

@Composable
fun Avatar(name: String, key: String, photoUri: Uri?, size: Dp = 40.dp) {
    val context = LocalContext.current
    val photo by produceState<ImageBitmap?>(null, photoUri) {
        value = photoUri?.let { loadBitmap(context, it, 256) }
    }
    val color = avatarColors[(key.hashCode() and 0x7fffffff) % avatarColors.size]
    Box(
        modifier = Modifier.size(size).clip(CircleShape).background(color),
        contentAlignment = Alignment.Center,
    ) {
        val initial = name.firstOrNull { it.isLetter() }
        // La foto aparece con un fundido suave cuando termina de cargarse
        Crossfade(targetState = photo, animationSpec = tween(Motion.MEDIUM), label = "avatar") { p ->
            Box(Modifier.size(size), contentAlignment = Alignment.Center) {
                when {
                    p != null -> Image(p, null, Modifier.size(size), contentScale = ContentScale.Crop)
                    initial != null -> Text(
                        initial.uppercase(), color = Color.White,
                        fontSize = (size.value * 0.42f).sp, fontWeight = FontWeight.Medium
                    )
                    else -> Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(size * 0.6f))
                }
            }
        }
    }
}

suspend fun loadBitmap(context: Context, uri: Uri, maxSize: Int): ImageBitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        var sample = 1
        while (opts.outWidth / sample > maxSize * 2 || opts.outHeight / sample > maxSize * 2) sample *= 2
        val real = BitmapFactory.Options().apply { inSampleSize = sample }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, real) }?.asImageBitmap()
    }.getOrNull()
}

// ---------------- Fechas ----------------

private fun fmt(pattern: String, t: Long) = SimpleDateFormat(pattern, Locale.getDefault()).format(Date(t))

fun timeOnly(t: Long) = fmt("HH:mm", t)

/** Hora corta para la lista de conversaciones. */
fun listTime(t: Long): String {
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = t }
    return when {
        DateUtils.isToday(t) -> timeOnly(t)
        now.timeInMillis - t < 6 * DateUtils.DAY_IN_MILLIS -> fmt("EEE", t)
        now.get(Calendar.YEAR) == then.get(Calendar.YEAR) -> fmt("d MMM", t)
        else -> fmt("dd/MM/yy", t)
    }
}

/** Separador de día dentro del chat. */
fun dayHeader(t: Long): String = when {
    DateUtils.isToday(t) -> "Hoy"
    DateUtils.isToday(t + DateUtils.DAY_IN_MILLIS) -> "Ayer"
    System.currentTimeMillis() - t < 6 * DateUtils.DAY_IN_MILLIS -> fmt("EEEE", t).replaceFirstChar { it.uppercase() }
    else -> fmt("EEEE, d 'de' MMMM 'de' yyyy", t).replaceFirstChar { it.uppercase() }
}

fun fullDate(t: Long) = fmt("EEEE d 'de' MMMM yyyy, HH:mm:ss", t).replaceFirstChar { it.uppercase() }

fun sameDay(a: Long, b: Long): Boolean {
    val ca = Calendar.getInstance().apply { timeInMillis = a }
    val cb = Calendar.getInstance().apply { timeInMillis = b }
    return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR) && ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR)
}
