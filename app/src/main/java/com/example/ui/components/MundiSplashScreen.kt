package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.MundiEmeraldBright
import com.example.ui.theme.MundiEmeraldDeep
import com.example.ui.theme.MundiMintLight
import kotlinx.coroutines.delay

/**
 * Branded start-up loading screen shown while Firebase auth and the user profile are resolved.
 */
@Composable
fun MundiSplashScreen() {
    val dark = isSystemInDarkTheme()
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(60L)
        started = true
    }

    val logoScale by animateFloatAsState(
        targetValue = if (started) 1f else 0.86f,
        animationSpec = tween(durationMillis = 650),
        label = "splash_logo_scale"
    )
    val glow by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (started) 1.16f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "splash_glow"
    )

    val background = if (dark) {
        Brush.radialGradient(
            colors = listOf(Color(0xFF123326), Color(0xFF0A1510)),
            radius = 1100f
        )
    } else {
        Brush.radialGradient(
            colors = listOf(Color(0xFFE4F8EC), Color(0xFFF8FCF9)),
            radius = 1100f
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        // Organic waves, as in the reference kit (adapted to the ARCUS mint palette).
        // Declared before the content so they render behind it.
        Canvas(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(190.dp)
        ) {
            val waveColor = if (dark) MundiEmeraldBright.copy(alpha = 0.16f)
            else MundiMintLight.copy(alpha = 0.85f)
            val waveColorSoft = if (dark) MundiEmeraldBright.copy(alpha = 0.10f)
            else MundiMintLight.copy(alpha = 0.45f)
            val height = size.height
            val width = size.width

            drawPath(
                path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(0f, height * 0.55f)
                    cubicTo(width * 0.22f, height * 0.30f, width * 0.42f, height * 0.78f, width * 0.62f, height * 0.58f)
                    cubicTo(width * 0.82f, height * 0.38f, width * 0.92f, height * 0.62f, width, height * 0.48f)
                    lineTo(width, height)
                    lineTo(0f, height)
                    close()
                },
                color = waveColorSoft
            )
            drawPath(
                path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(0f, height * 0.78f)
                    cubicTo(width * 0.25f, height * 0.58f, width * 0.45f, height * 0.96f, width * 0.70f, height * 0.76f)
                    cubicTo(width * 0.86f, height * 0.64f, width * 0.94f, height * 0.86f, width, height * 0.74f)
                    lineTo(width, height)
                    lineTo(0f, height)
                    close()
                },
                color = waveColor
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(168.dp)
                        .scale(glow)
                        .clip(CircleShape)
                        .background(
                            if (dark) MundiEmeraldBright.copy(alpha = 0.12f)
                            else MundiMintLight.copy(alpha = 0.55f)
                        )
                )
                Box(
                    modifier = Modifier
                        .size(124.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.78f))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.mundi_food_logo),
                        contentDescription = "Logotipo MUNDI FOOD",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .scale(logoScale)
                            .clip(CircleShape)
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))
            Text(
                text = "MUNDI FOOD",
                style = MaterialTheme.typography.displaySmall,
                color = if (dark) Color(0xFFE9F5ED) else MundiEmeraldDeep,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "ARCUS  ·  TU CIUDAD, A UN BOCADO",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(44.dp))
            CircularProgressIndicator(
                strokeWidth = 2.5.dp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Preparando tu experiencia...",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
