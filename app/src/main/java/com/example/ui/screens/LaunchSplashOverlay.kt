package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun LaunchSplashOverlay(
    visible: Boolean,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)),
        modifier = modifier.fillMaxSize()
    ) {
        val logoScale = remember { Animatable(0.72f) }
        val logoAlpha = remember { Animatable(0f) }
        val titleAlpha = remember { Animatable(0f) }
        val titleOffsetY = remember { Animatable(22f) }
        val sheenProgress = remember { Animatable(-0.5f) }
        val waveExpansion = remember { Animatable(0f) }
        val creditAlpha = remember { Animatable(0f) }

        val infiniteTransition = rememberInfiniteTransition(label = "splashGlow")
        val glowPulse by infiniteTransition.animateFloat(
            initialValue = 0.72f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(1400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "glowPulse"
        )
        val waveSweep by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "waveSweep"
        )

        LaunchedEffect(Unit) {
            launch {
                logoAlpha.animateTo(1f, animationSpec = tween(380, easing = FastOutSlowInEasing))
            }
            launch {
                logoScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessLow
                    )
                )
            }
            launch {
                delay(180L)
                waveExpansion.animateTo(1f, animationSpec = tween(900, easing = FastOutSlowInEasing))
            }
            launch {
                delay(320L)
                sheenProgress.animateTo(1.5f, animationSpec = tween(850, easing = FastOutSlowInEasing))
            }
            launch {
                delay(280L)
                launch { titleAlpha.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing)) }
                launch { titleOffsetY.animateTo(0f, animationSpec = tween(460, easing = FastOutSlowInEasing)) }
            }
            launch {
                delay(520L)
                creditAlpha.animateTo(1f, animationSpec = tween(460, easing = FastOutSlowInEasing))
            }
            delay(2150L)
            onFinished()
        }

        val cyanGlow = Color(0xFF42E8F5)
        val violetGlow = Color(0xFFB35CFF)
        val deepNavy = Color(0xFF070C24)
        val midNavy = Color(0xFF121D36)
        val tealTint = Color(0xFF0E2A3A)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("launch_splash_overlay")
                .background(
                    Brush.radialGradient(
                        colors = listOf(midNavy, tealTint.copy(alpha = 0.92f), deepNavy),
                        radius = 1200f
                    )
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onFinished
                ),
            contentAlignment = Alignment.Center
        ) {
            // Ambient Aurora glow pools + animated broadcast wave rings matching the logo
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width * 0.5f, size.height * 0.44f)
                val minDim = size.minDimension

                // Soft cyan & violet aurora glow pools
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            cyanGlow.copy(alpha = 0.22f * glowPulse),
                            Color.Transparent
                        ),
                        center = Offset(center.x - minDim * 0.14f, center.y - minDim * 0.08f),
                        radius = minDim * 0.62f
                    ),
                    center = Offset(center.x - minDim * 0.14f, center.y - minDim * 0.08f),
                    radius = minDim * 0.62f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            violetGlow.copy(alpha = 0.20f * glowPulse),
                            Color.Transparent
                        ),
                        center = Offset(center.x + minDim * 0.18f, center.y + minDim * 0.04f),
                        radius = minDim * 0.58f
                    ),
                    center = Offset(center.x + minDim * 0.18f, center.y + minDim * 0.04f),
                    radius = minDim * 0.58f
                )

                // Expanding concentric glass broadcast wave arcs radiating from the logo
                val ringCount = 3
                for (i in 0 until ringCount) {
                    val phase = (waveSweep + i.toFloat() / ringCount) % 1f
                    val radius = (minDim * 0.16f) + phase * (minDim * 0.34f) * waveExpansion.value
                    val ringAlpha = (1f - phase) * 0.32f * waveExpansion.value
                    val arcSize = Size(radius * 2f, radius * 2f)
                    val topLeft = Offset(center.x - radius, center.y - radius)
                    val arcBrush = Brush.sweepGradient(
                        colors = listOf(
                            cyanGlow.copy(alpha = ringAlpha),
                            violetGlow.copy(alpha = ringAlpha * 0.9f),
                            cyanGlow.copy(alpha = ringAlpha * 0.4f),
                            cyanGlow.copy(alpha = ringAlpha)
                        ),
                        center = center
                    )
                    drawArc(
                        brush = arcBrush,
                        startAngle = -72f,
                        sweepAngle = 144f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = arcBrush,
                        startAngle = 108f,
                        sweepAngle = 144f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // Main centered brand emblem & wordmark
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(bottom = 26.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .graphicsLayer {
                            scaleX = logoScale.value
                            scaleY = logoScale.value
                            alpha = logoAlpha.value
                        }
                        .shadow(
                            elevation = 28.dp,
                            shape = RoundedCornerShape(32.dp),
                            ambientColor = cyanGlow.copy(alpha = 0.55f),
                            spotColor = violetGlow.copy(alpha = 0.55f)
                        )
                        .clip(RoundedCornerShape(32.dp))
                        .border(
                            width = 1.2.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.65f),
                                    cyanGlow.copy(alpha = 0.45f),
                                    violetGlow.copy(alpha = 0.45f)
                                )
                            ),
                            shape = RoundedCornerShape(32.dp)
                        )
                        .drawWithContent {
                            drawContent()
                            // Diagonal liquid-glass specular sheen sweep across logo
                            val x = sheenProgress.value * size.width
                            val sweepWidth = size.width * 0.42f
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.34f),
                                        Color.Transparent
                                    ),
                                    start = Offset(x - sweepWidth, 0f),
                                    end = Offset(x + sweepWidth, size.height)
                                )
                            )
                        }
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.beam_logo_mark),
                        contentDescription = stringResource(R.string.cd_beam_logo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(Modifier.height(16.dp))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.graphicsLayer {
                        alpha = titleAlpha.value
                        translationY = titleOffsetY.value
                    }
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp,
                            brush = Brush.linearGradient(
                                colors = listOf(Color.White, Color(0xFFD6F9FF), Color(0xFFEAD9FF))
                            )
                        )
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.splash_subtitle),
                        style = MaterialTheme.typography.bodySmall.copy(
                            letterSpacing = 2.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = Color.White.copy(alpha = 0.72f)
                    )
                }
            }

            // Bottom Creator Credit Pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 22.dp)
                    .graphicsLayer { alpha = creditAlpha.value }
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(
                        width = 0.8.dp,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                cyanGlow.copy(alpha = 0.40f),
                                violetGlow.copy(alpha = 0.40f)
                            )
                        ),
                        shape = RoundedCornerShape(24.dp)
                    )
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = Color.White.copy(alpha = 0.72f), fontWeight = FontWeight.Normal)) {
                            append(stringResource(R.string.credit_prefix))
                            append(" ")
                        }
                        withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.SemiBold)) {
                            append(stringResource(R.string.credit_author))
                        }
                    },
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.4.sp)
                )
            }
        }
    }
}
