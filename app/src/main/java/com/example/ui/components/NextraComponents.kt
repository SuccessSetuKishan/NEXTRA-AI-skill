package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LocalNextraExtras
import com.example.ui.theme.NextraCyan
import com.example.ui.theme.NextraViolet
import com.example.viewmodel.VoicePhase
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun avatarDrawableFor(avatarKey: String): Int = when (avatarKey.lowercase()) {
    "aria" -> R.drawable.img_avatar_aria
    "kai" -> R.drawable.img_avatar_kai
    else -> R.drawable.img_avatar_nova
}

@Composable
fun NextraDrawableImage(
    @DrawableRes resId: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(resId) else null
    AsyncImage(
        model = resId,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = contentScale,
        modifier = modifier
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    borderColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val extras = LocalNextraExtras.current
    val shape = RoundedCornerShape(20.dp)
    val baseModifier = modifier
        .clip(shape)
        .background(extras.glassSurface)
        .border(BorderStroke(1.dp, borderColor ?: extras.glassBorder), shape)
    val finalModifier = if (onClick != null) baseModifier.clickable(onClick = onClick) else baseModifier

    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Column(
            modifier = finalModifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    testTag: String = "gradient_button",
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val extras = LocalNextraExtras.current
    Button(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .height(52.dp)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (enabled) extras.primaryGradient
                    else Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.surfaceVariant,
                            MaterialTheme.colorScheme.surfaceVariant
                        )
                    ),
                    shape = RoundedCornerShape(16.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 20.dp)
            ) {
                if (leadingIcon != null) {
                    leadingIcon()
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun NextraLogoMark(size: Dp = 44.dp, pulse: Boolean = false) {
    val extras = LocalNextraExtras.current
    val scale = if (pulse && !extras.reducedMotion) {
        val inf = rememberInfiniteTransition(label = "logo_pulse")
        val anim by inf.animateFloat(
            initialValue = 0.96f,
            targetValue = 1.05f,
            animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "logo_scale"
        )
        anim
    } else 1f

    Box(
        modifier = Modifier
            .size(size)
            .scale(scale)
            .clip(RoundedCornerShape(size * 0.28f))
            .border(1.5.dp, Brush.linearGradient(listOf(NextraCyan, NextraViolet)), RoundedCornerShape(size * 0.28f)),
        contentAlignment = Alignment.Center
    ) {
        NextraDrawableImage(
            resId = R.drawable.ic_nextra_icon_art,
            contentDescription = "NEXTRA SKILL logo",
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun NextraAmbientBackground(
    graphicsQuality: String = "MEDIUM",
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val extras = LocalNextraExtras.current
    val shouldAnimate = !extras.reducedMotion && graphicsQuality != "LOW"
    val particleCount = when (graphicsQuality) {
        "HIGH" -> 18
        "MEDIUM" -> 9
        else -> 0
    }

    val drift = if (shouldAnimate) {
        val inf = rememberInfiniteTransition(label = "ambient_drift")
        val anim by inf.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(14_000, easing = LinearEasing)),
            label = "drift_phase"
        )
        anim
    } else 0f

    Box(modifier = modifier.fillMaxSize().background(extras.backgroundGradient)) {
        if (graphicsQuality != "LOW") {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val orb1 = Offset(
                    x = w * (0.22f + 0.08f * sin(drift)),
                    y = h * (0.16f + 0.05f * sin(drift * 0.7f))
                )
                val orb2 = Offset(
                    x = w * (0.82f - 0.07f * sin(drift * 0.9f)),
                    y = h * (0.72f + 0.06f * sin(drift))
                )
                val alphaScale = if (graphicsQuality == "HIGH") 0.16f else 0.10f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(NextraCyan.copy(alpha = alphaScale), Color.Transparent),
                        center = orb1,
                        radius = w * 0.65f
                    ),
                    center = orb1,
                    radius = w * 0.65f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(NextraViolet.copy(alpha = alphaScale), Color.Transparent),
                        center = orb2,
                        radius = w * 0.7f
                    ),
                    center = orb2,
                    radius = w * 0.7f
                )
                for (i in 0 until particleCount) {
                    val fx = ((i * 37 + 13) % 100) / 100f
                    val fy = ((i * 53 + 7) % 100) / 100f
                    val px = w * (fx + 0.02f * sin(drift + i))
                    val py = h * (fy + 0.025f * sin(drift * 0.8f + i * 1.3f))
                    val rad = (1.5f + (i % 3) * 0.9f).dp.toPx()
                    drawCircle(
                        color = (if (i % 2 == 0) NextraCyan else ElectricBlue).copy(alpha = 0.18f),
                        radius = rad,
                        center = Offset(px, py)
                    )
                }
            }
        }
        content()
    }
}

@Composable
fun CharacterAvatar(
    avatarKey: String,
    name: String,
    size: Dp = 56.dp,
    voicePhase: VoicePhase = VoicePhase.IDLE,
    modifier: Modifier = Modifier
) {
    val extras = LocalNextraExtras.current
    val glowColor = when (voicePhase) {
        VoicePhase.LISTENING -> NextraCyan
        VoicePhase.THINKING -> NextraViolet
        VoicePhase.SPEAKING -> ElectricBlue
        VoicePhase.IDLE -> extras.glassBorder
    }

    val ringPulse = if (voicePhase != VoicePhase.IDLE && !extras.reducedMotion) {
        val inf = rememberInfiniteTransition(label = "avatar_glow")
        val p by inf.animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "ring_alpha"
        )
        p
    } else 1f

    val orbitAngle = if (voicePhase != VoicePhase.IDLE && !extras.reducedMotion) {
        val inf = rememberInfiniteTransition(label = "avatar_orbit")
        val a by inf.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
            label = "orbit_deg"
        )
        a
    } else 0f

    Box(
        modifier = modifier.size(size + 12.dp),
        contentAlignment = Alignment.Center
    ) {
        if (voicePhase != VoicePhase.IDLE) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(glowColor.copy(alpha = 0.05f), glowColor.copy(alpha = ringPulse), NextraCyan.copy(alpha = ringPulse))),
                    startAngle = orbitAngle,
                    sweepAngle = 220f,
                    useCenter = false,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }
        Box(
            modifier = Modifier
                .size(size + 6.dp)
                .clip(CircleShape)
                .border(
                    width = if (voicePhase == VoicePhase.IDLE) 1.5.dp else 2.dp,
                    color = glowColor.copy(alpha = ringPulse),
                    shape = CircleShape
                )
                .padding(3.dp),
            contentAlignment = Alignment.Center
        ) {
            NextraDrawableImage(
                resId = avatarDrawableFor(avatarKey),
                contentDescription = "$name AI avatar",
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        }
    }
}

@Composable
fun AnimatedVoiceWaveform(
    phase: VoicePhase,
    modifier: Modifier = Modifier
) {
    val extras = LocalNextraExtras.current
    val inf = rememberInfiniteTransition(label = "waveform")
    val phaseShift by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing)),
        label = "wave_shift"
    )
    val barColor = when (phase) {
        VoicePhase.LISTENING -> NextraCyan
        VoicePhase.THINKING -> NextraViolet
        VoicePhase.SPEAKING -> ElectricBlue
        VoicePhase.IDLE -> MaterialTheme.colorScheme.outline
    }

    Canvas(modifier = modifier.height(28.dp).fillMaxWidth()) {
        val bars = 18
        val gap = size.width / (bars * 2f)
        val barWidth = (size.width - gap * (bars - 1)) / bars
        for (i in 0 until bars) {
            val factor = when {
                extras.reducedMotion || phase == VoicePhase.IDLE -> 0.22f
                phase == VoicePhase.THINKING -> 0.35f + 0.35f * abs(sin(phaseShift + i * 0.6f))
                phase == VoicePhase.LISTENING -> 0.3f + 0.65f * abs(sin(phaseShift * 1.4f + i * 0.45f))
                else -> 0.25f + 0.72f * abs(sin(phaseShift * 1.8f + i * 0.55f))
            }
            val h = size.height * factor.coerceIn(0.15f, 1f)
            val x = i * (barWidth + gap)
            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, (size.height - h) / 2f),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun DailyGoalRing(
    progress: Float,
    valueLabel: String,
    caption: String,
    modifier: Modifier = Modifier
) {
    val clamped = progress.coerceIn(0f, 1f)
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(modifier = modifier.size(92.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 9.dp.toPx()
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(listOf(ElectricBlue, NextraCyan, NextraViolet, ElectricBlue)),
                startAngle = -90f,
                sweepAngle = 360f * clamped.coerceAtLeast(0.03f),
                useCenter = false,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(valueLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(caption, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun WeeklyProgressChart(
    bars: List<Pair<String, Float>>,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Column(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxWidth().height(92.dp)) {
            if (bars.isEmpty()) return@Canvas
            val maxVal = bars.maxOf { it.second }.coerceAtLeast(1f)
            val slotWidth = size.width / bars.size
            val barW = slotWidth * 0.48f
            bars.forEachIndexed { idx, (_, value) ->
                val x = idx * slotWidth + (slotWidth - barW) / 2f
                drawRoundRect(
                    color = track,
                    topLeft = Offset(x, 0f),
                    size = Size(barW, size.height),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
                val h = (value / maxVal).coerceIn(0.08f, 1f) * size.height
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(NextraCyan, primary, NextraViolet)),
                    topLeft = Offset(x, size.height - h),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            bars.forEach { (label, _) ->
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun DisclaimerBanner(text: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    color: Color = MaterialTheme.colorScheme.tertiary,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.4f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (trailing != null) trailing()
    }
}

@Composable
fun DeterministicQrCode(seed: String, modifier: Modifier = Modifier) {
    val grid = 15
    Canvas(
        modifier = modifier
            .size(132.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .padding(10.dp)
    ) {
        val cell = size.width / grid
        val hash = seed.hashCode()
        for (r in 0 until grid) {
            for (c in 0 until grid) {
                val isCorner = (r < 4 && c < 4) || (r < 4 && c >= grid - 4) || (r >= grid - 4 && c < 4)
                val fill = if (isCorner) {
                    val rr = if (r >= grid - 4) r - (grid - 4) else r
                    val cc = if (c >= grid - 4) c - (grid - 4) else c
                    rr == 0 || rr == 3 || cc == 0 || cc == 3 || (rr in 1..2 && cc in 1..2 && (rr == cc || (rr == 1 && cc == 2) || (rr == 2 && cc == 1)))
                } else {
                    val v = ((hash xor (r * 73856093) xor (c * 19349663)) and 0x7fffffff)
                    v % 2 == 0
                }
                if (fill) {
                    drawRect(
                        color = Color(0xFF0B1228),
                        topLeft = Offset(c * cell, r * cell),
                        size = Size(cell * 0.96f, cell * 0.96f)
                    )
                }
            }
        }
    }
}

@Composable
fun NextraBrandSplash() {
    val extras = LocalNextraExtras.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(extras.backgroundGradient),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            NextraLogoMark(size = 92.dp, pulse = true)
            Spacer(Modifier.height(20.dp))
            Text(
                text = "NEXTRA SKILL",
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = NextraCyan,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "by NEXTRA AI • Learn. Practice. Perform. Succeed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
