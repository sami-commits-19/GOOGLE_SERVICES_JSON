package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlinx.coroutines.delay

@Composable
fun AnimatedIntroScreen(
    onFinished: () -> Unit
) {
    // 0 = Animated Logo, 1 = Welcome Message, 2 = Company Name
    var stage by remember { mutableIntStateOf(0) }
    val logoScale = remember { Animatable(0.35f) }
    val logoAlpha = remember { Animatable(0f) }

    val pulseTransition = rememberInfiniteTransition(label = "intro_pulse")
    val ringScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ring_scale"
    )
    val ringAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ring_alpha"
    )

    LaunchedEffect(Unit) {
        logoAlpha.animateTo(1f, tween(450))
        logoScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow
            )
        )
        delay(650)
        stage = 1
        delay(1250)
        stage = 2
        delay(1200)
        onFinished()
    }

    val backgroundBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF0A162C),
            Color(0xFF102343),
            Color(0xFF18315A)
        )
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onFinished
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("animated_intro_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 28.dp)
        ) {
            // Animated Logo with Ambient Halo Ring
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(196.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .size(168.dp)
                        .scale(ringScale)
                ) {
                    drawCircle(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color(0xFFFF7A45).copy(alpha = ringAlpha),
                                Color(0xFF20D3B8).copy(alpha = ringAlpha),
                                Color(0xFFFFB547).copy(alpha = ringAlpha),
                                Color(0xFFFF7A45).copy(alpha = ringAlpha)
                            )
                        ),
                        style = Stroke(width = 6f)
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = Color(0xFF102544),
                    shadowElevation = 16.dp,
                    modifier = Modifier
                        .size(134.dp)
                        .scale(logoScale.value)
                        .clip(CircleShape)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.social_world_fixed_1798374877563),
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            AnimatedContent(
                targetState = stage,
                transitionSpec = {
                    (fadeIn(tween(420)) + slideInVertically { it / 3 }) togetherWith fadeOut(tween(260))
                },
                label = "intro_stage_text"
            ) { currentStage ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (currentStage) {
                        0 -> {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "FIND YOURSELF",
                                style = MaterialTheme.typography.labelMedium,
                                letterSpacing = 3.sp,
                                color = Color(0xFFFFD166),
                                textAlign = TextAlign.Center
                            )
                        }
                        1 -> {
                            Text(
                                text = stringResource(R.string.intro_powered_label).uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                letterSpacing = 2.5.sp,
                                color = Color(0xFF8BE8D9),
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = stringResource(R.string.company_name),
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                        }
                        else -> {
                            Text(
                                text = stringResource(R.string.intro_produced_label).uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                letterSpacing = 2.5.sp,
                                color = Color(0xFFFFB56B),
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = stringResource(R.string.studio_name),
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        // Bottom subtle tap-to-skip hint & progress dots
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 28.dp)
        ) {
            androidx.compose.foundation.layout.Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(3) { index ->
                    val active = index <= stage
                    Box(
                        modifier = Modifier
                            .size(width = if (index == stage) 22.dp else 8.dp, height = 8.dp)
                            .clip(CircleShape)
                            .background(
                                if (active) Color(0xFFFF7A45) else Color.White.copy(alpha = 0.28f)
                            )
                    )
                }
            }
            Text(
                text = stringResource(R.string.intro_tap_continue),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.65f)
            )
        }
    }
}
