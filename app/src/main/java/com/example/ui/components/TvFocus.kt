package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalBeamGlass

/**
 * Combines single-node focusability (zero duplicate D-pad stops), a crisp luminous
 * TV remote focus ring, gentle scale lift, and native touch + DPAD_CENTER/ENTER click handling.
 */
fun Modifier.tvClickable(
    shape: Shape,
    enabled: Boolean = true,
    focusedScale: Float = 1.035f,
    borderWidth: Dp = 2.dp,
    onClick: () -> Unit
): Modifier = composed {
    val glass = LocalBeamGlass.current
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isFocused) focusedScale else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "tvFocusScale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .then(
            if (isFocused) {
                Modifier.border(
                    width = borderWidth,
                    brush = Brush.linearGradient(
                        colors = listOf(Color.White, glass.linkCyan, Color.White)
                    ),
                    shape = shape
                )
            } else {
                Modifier
            }
        )
        .clickable(
            interactionSource = interactionSource,
            indication = androidx.compose.material3.ripple(),
            enabled = enabled,
            onClick = onClick
        )
}

/**
 * Adds a visible TV remote focus outline around an element when using an existing
 * MutableInteractionSource (such as IconButtons or pre-styled clickable controls).
 */
@Composable
fun Modifier.tvFocusBorder(
    interactionSource: MutableInteractionSource,
    shape: Shape,
    borderWidth: Dp = 2.dp
): Modifier {
    val glass = LocalBeamGlass.current
    val isFocused by interactionSource.collectIsFocusedAsState()
    return if (isFocused) {
        this.border(
            width = borderWidth,
            brush = Brush.linearGradient(colors = listOf(Color.White, glass.linkCyan)),
            shape = shape
        )
    } else {
        this
    }
}
