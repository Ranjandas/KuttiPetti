package com.utube.tv.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.utube.tv.R
import kotlin.math.cos
import kotlin.math.sin

enum class ParallaxTheme(
    val id: String,
    val displayName: String,
    val emoji: String,
    val layer1Res: Int,
    val layer2Res: Int,
    val baseColor: Color,
    val rayPrimary: Color,
    val raySecondary: Color,
    val moteColor: Color,
    val scrimBottom: Color
) {
    FOREST(
        id = "forest",
        displayName = "Forest",
        emoji = "🌲",
        layer1Res = R.drawable.forest_layer1_bg,
        layer2Res = R.drawable.forest_layer2_mid,
        baseColor = Color(0xFF0A2A3B),
        rayPrimary = Color(0xFFFEF9C3),
        raySecondary = Color(0xFFFDE047),
        moteColor = Color(0xFFFEF9C3),
        scrimBottom = Color(0xFF04120B)
    ),
    BEACH(
        id = "beach",
        displayName = "Beach",
        emoji = "🏖️",
        layer1Res = R.drawable.beach_layer1_bg,
        layer2Res = R.drawable.beach_layer2_mid,
        baseColor = Color(0xFF083344),
        rayPrimary = Color(0xFFFEF3C7),
        raySecondary = Color(0xFFBAE6FD),
        moteColor = Color(0xFFFFFFFF),
        scrimBottom = Color(0xFF06202B)
    ),
    MEADOW(
        id = "meadow",
        displayName = "Meadow",
        emoji = "🌼",
        layer1Res = R.drawable.meadow_layer1_bg,
        layer2Res = R.drawable.meadow_layer2_mid,
        baseColor = Color(0xFF14532D),
        rayPrimary = Color(0xFFFEF9C3),
        raySecondary = Color(0xFFECFCCB),
        moteColor = Color(0xFFFEF08A),
        scrimBottom = Color(0xFF0B2914)
    );

    companion object {
        fun fromId(id: String): ParallaxTheme =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: FOREST
    }
}

/**
 * Multi-layer 2.5D parallax background stage inspired by nano-banana-parallax.
 * Layer 1 (opaque horizon/sky) moves slowly behind Layer 2 (alpha-transparent
 * framing trees/wildlife). Volumetric golden sunbeams breathe between them.
 */
@Composable
fun EnchantedForestParallaxStage(
    targetOffsetX: Float,
    targetOffsetY: Float = 0f,
    theme: ParallaxTheme = ParallaxTheme.FOREST,
    showBottomScrim: Boolean = true,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "forest_ambient")
    val ambientPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ambient_phase"
    )
    val rayPulse by infinite.animateFloat(
        initialValue = 0.20f,
        targetValue = 0.42f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ray_pulse"
    )

    val smoothX by animateFloatAsState(
        targetValue = targetOffsetX.coerceIn(-1f, 1f),
        animationSpec = spring(stiffness = 70f, dampingRatio = 0.9f),
        label = "parallax_x"
    )
    val smoothY by animateFloatAsState(
        targetValue = targetOffsetY.coerceIn(-1f, 1f),
        animationSpec = spring(stiffness = 70f, dampingRatio = 0.9f),
        label = "parallax_y"
    )

    val driftX = sin(ambientPhase.toDouble()).toFloat() * 0.16f
    val driftY = cos(ambientPhase.toDouble()).toFloat() * 0.10f
    val camX = (smoothX + driftX).coerceIn(-1.2f, 1.2f)
    val camY = (smoothY + driftY).coerceIn(-1.2f, 1.2f)

    Box(modifier = modifier.fillMaxSize().background(theme.baseColor)) {
        // PLATE 1: Deep opaque sky, sun & distant horizon (moves slowly)
        Image(
            painter = painterResource(id = theme.layer1Res),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.13f
                    scaleY = 1.13f
                    translationX = -camX * 18f
                    translationY = -camY * 10f
                }
        )

        // SANDWICHED VOLUMETRIC SUNBEAMS (between Layer 1 & Layer 2)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = -camX * 34f
                    translationY = -camY * 16f
                }
        ) {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        theme.rayPrimary.copy(alpha = rayPulse),
                        theme.raySecondary.copy(alpha = rayPulse * 0.25f),
                        Color.Transparent
                    ),
                    start = Offset(size.width * 0.48f, 0f),
                    end = Offset(size.width * 0.36f, size.height * 0.92f)
                )
            )
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = rayPulse * 0.72f),
                        theme.rayPrimary.copy(alpha = rayPulse * 0.2f),
                        Color.Transparent
                    ),
                    start = Offset(size.width * 0.56f, 0f),
                    end = Offset(size.width * 0.68f, size.height * 0.85f)
                )
            )
        }

        // ANIMATED OCEAN WAVES & SUNLIT WATER SHIMMER (Beach theme only, between Layer 1 & Layer 2)
        if (theme == ParallaxTheme.BEACH) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = -camX * 26f
                        translationY = -camY * 12f
                    }
            ) {
                val w = size.width
                val h = size.height

                // Three gentle rolling translucent wave-crest bands
                val waveConfigs = listOf(
                    Triple(0.60f, 3.5f, 0.26f),
                    Triple(0.67f, 5.2f, 0.32f),
                    Triple(0.74f, 6.8f, 0.40f)
                )
                waveConfigs.forEachIndexed { idx, (baseYFrac, amp, baseAlpha) ->
                    val phase = ambientPhase * (1.8f + idx * 0.45f) + idx * 1.9f
                    val lapY = sin((ambientPhase * 1.4f + idx).toDouble()).toFloat() * 4.5f
                    val path = Path()
                    val steps = 28
                    for (i in 0..steps) {
                        val t = i.toFloat() / steps.toFloat()
                        val x = w * t
                        val y = h * baseYFrac + lapY + sin((t * 10.0 + phase)).toFloat() * amp
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        color = Color(0xFFE0F2FE).copy(alpha = baseAlpha),
                        style = Stroke(width = 3.2f + idx * 1.4f, cap = StrokeCap.Round)
                    )
                }

                // Soft shoreline foam shimmer lapping where turquoise meets golden sand
                val foamLap = sin((ambientPhase * 2.2f).toDouble()).toFloat() * 6f
                val foamPath = Path().apply {
                    moveTo(0f, h * 0.785f + foamLap)
                    var x = 0f
                    val seg = w / 16f
                    var i = 0
                    while (x <= w + seg) {
                        val ny = h * 0.785f + foamLap + sin((i * 1.1 + ambientPhase * 2.0)).toFloat() * 4.5f
                        lineTo(x, ny)
                        x += seg
                        i++
                    }
                }
                drawPath(
                    path = foamPath,
                    color = Color.White.copy(alpha = 0.42f),
                    style = Stroke(width = 7f, cap = StrokeCap.Round)
                )

                // Twinkling golden sun-reflection sparkles along the water path
                for (i in 0 until 16) {
                    val rowFrac = 0.57f + (i / 16f) * 0.19f
                    val spread = 0.05f + (i / 16f) * 0.12f
                    val p = ambientPhase * 3.0f + i * 1.37f
                    val sx = w * (0.50f + sin(p.toDouble() * 0.7).toFloat() * spread)
                    val sy = h * rowFrac + cos(p.toDouble()).toFloat() * 2.5f
                    val glintAlpha = (0.20f + 0.65f * ((sin(p.toDouble()).toFloat() + 1f) * 0.5f))
                    val glintWidth = 10f + (i % 4) * 7f
                    drawLine(
                        color = Color(0xFFFEF9C3).copy(alpha = glintAlpha),
                        start = Offset(sx - glintWidth * 0.5f, sy),
                        end = Offset(sx + glintWidth * 0.5f, sy),
                        strokeWidth = 2.6f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        // PLATE 2: Alpha-transparent framing nature & wildlife (moves faster!)
        Image(
            painter = painterResource(id = theme.layer2Res),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.16f
                    scaleY = 1.16f
                    translationX = -camX * 64f
                    translationY = -camY * 26f
                }
        )

        // FLOATING SUNLIT MOTES (closest plane)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = -camX * 92f
                    translationY = -camY * 36f
                }
        ) {
            val motes = listOf(
                Triple(0.42f, 0.48f, 0.0f),
                Triple(0.55f, 0.56f, 1.4f),
                Triple(0.49f, 0.39f, 2.7f),
                Triple(0.35f, 0.62f, 3.9f),
                Triple(0.62f, 0.44f, 5.1f)
            )
            motes.forEach { (fx, fy, phaseOffset) ->
                val p = ambientPhase + phaseOffset
                val mx = size.width * fx + sin(p.toDouble()).toFloat() * 24f
                val my = size.height * fy + cos(p.toDouble()).toFloat() * 18f
                val alpha = 0.35f + 0.5f * ((sin((p * 1.8).toDouble()).toFloat() + 1f) * 0.5f)
                drawCircle(
                    color = theme.moteColor.copy(alpha = alpha),
                    radius = 4.5f,
                    center = Offset(mx, my)
                )
            }
        }

        // Gentle bottom gradient scrim for legible glass video rail
        if (showBottomScrim) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.16f),
                            0.42f to Color.Transparent,
                            0.72f to theme.scrimBottom.copy(alpha = 0.32f),
                            1.0f to theme.scrimBottom.copy(alpha = 0.72f)
                        )
                    )
            )
        }
    }
}
