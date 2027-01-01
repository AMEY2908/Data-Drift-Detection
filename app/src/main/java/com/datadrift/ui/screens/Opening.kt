package com.datadrift.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/**
 * The brand moment on a fresh start: the name on a full-screen background that folds into the
 * Home header. One clock drives every part. Parts read it only during layout or drawing.
 */
@Stable
class Opening(skip: Boolean) {
    private val clock = Animatable(if (skip) LENGTH else 0f)
    val running: Boolean get() = clock.value < LENGTH

    suspend fun play() { clock.animateTo(LENGTH, tween(LENGTH.toInt(), easing = LinearEasing)) }
    suspend fun finish() = clock.snapTo(LENGTH)

    private fun part(from: Int, to: Int, easing: Easing) = easing.transform(((clock.value - from) / (to - from)).coerceIn(0f, 1f))

    val name get() = part(0, 350, LinearOutSlowInEasing)
    val fold get() = part(500, 1150, FastOutSlowInEasing)
    val details get() = part(1000, 1300, LinearOutSlowInEasing)
    val curves get() = part(900, 1700, LinearOutSlowInEasing)
    val curveFill get() = part(1350, 1800, LinearEasing)
    val bar get() = part(1050, 1450, FastOutSlowInEasing)
    fun card(index: Int) = part(950 + index * 90, 1400 + index * 90, FastOutSlowInEasing)

    private companion object { const val LENGTH = 1800f }
}

/** Home content that rises into place after the header folds up. */
internal fun Modifier.rises(opening: Opening, index: Int) = graphicsLayer {
    val shown = opening.card(index)
    alpha = shown
    translationY = (1 - shown) * 46.dp.toPx()
}
