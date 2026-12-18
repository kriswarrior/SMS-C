package com.smsc.app.ui

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

/**
 * Sistema de movimiento de la app (curvas y duraciones de Material 3).
 * Todas las animaciones usan estos valores para que la app tenga un ritmo uniforme.
 */
object Motion {
    /** Curva "enfatizada" de Material 3: arranca rápido y se posa suave. */
    val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    const val SHORT = 150
    const val MEDIUM = 300
    const val LONG = 450

    /** Muelle suave para posiciones (listas, burbujas). */
    val gentleOffset = spring<IntOffset>(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
    val gentleFloat = spring<Float>(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)

    /** Navegación entre pantallas (eje X compartido). */
    fun sharedAxisX(forward: Boolean): ContentTransform {
        val dir = if (forward) 1 else -1
        return (slideInHorizontally(tween(MEDIUM + 50, easing = EmphasizedDecelerate)) { w -> dir * w / 5 } +
            fadeIn(tween(MEDIUM - 80, delayMillis = 60))) togetherWith
            (slideOutHorizontally(tween(MEDIUM, easing = EmphasizedAccelerate)) { w -> -dir * w / 8 } +
                fadeOut(tween(SHORT)))
    }

    /** Cambio de contenido en el mismo sitio (cargando → lista, estados, etc.). */
    fun fadeThrough(): ContentTransform =
        (fadeIn(tween(MEDIUM - 80, delayMillis = 70)) + scaleIn(tween(MEDIUM - 80, delayMillis = 70), initialScale = 0.96f)) togetherWith
            fadeOut(tween(SHORT - 60))
}

/** Encoge ligeramente el elemento mientras se mantiene pulsado (sensación táctil). */
@Composable
fun Modifier.pressScale(interaction: MutableInteractionSource, pressed: Float = 0.94f): Modifier {
    val isPressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (isPressed) pressed else 1f, Motion.gentleFloat, label = "press")
    return this.graphicsLayer { scaleX = scale; scaleY = scale }
}

/** Entrada escalonada: el elemento sube un poco y aparece tras [delayMs] milisegundos. */
@Composable
fun Modifier.enterUp(delayMs: Int): Modifier {
    val progress = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(delayMs.toLong())
        progress.animateTo(1f, tween(Motion.LONG, easing = Motion.EmphasizedDecelerate))
    }
    return this.graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 28.dp.toPx()
    }
}
