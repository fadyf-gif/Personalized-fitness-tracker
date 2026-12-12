package com.fady.fitness.desktop

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---- Palette: midnight navy, electric blue, bright cyan, cool white/gray ----
internal val Midnight = Color(0xFF040918)
internal val NavySurface = Color(0xFF0B1630)
internal val MenuSurface = Color(0xFF0E1D40)
internal val AccentBlue = Color(0xFF2F7BFF)
internal val AccentCyan = Color(0xFF38D5FF)
internal val InkWhite = Color(0xFFF2F6FF)
internal val MutedText = Color(0xFF8FA3C4)
internal val DangerSoft = Color(0xFFFF8290)
internal val GoldPill = Color(0xFFF5B83D)

/** Glassmorphism card: translucent layered fill, luminous border that brightens on hover. */
@Composable
internal fun GlassPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val glow by animateFloatAsState(if (hovered) 1f else 0f, tween(240), label = "panelGlow")
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0x40245FE0).copy(alpha = 0.25f + 0.10f * glow),
                        Color(0x2208183F)
                    )
                )
            )
            .border(
                1.dp,
                Brush.linearGradient(
                    listOf(
                        AccentCyan.copy(alpha = 0.28f + 0.5f * glow),
                        AccentBlue.copy(alpha = 0.16f + 0.3f * glow)
                    )
                ),
                shape
            )
            .hoverable(source),
        content = content
    )
}

@Composable
internal fun GlowButton(
    text: String,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val hovered by source.collectIsHoveredAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, spring(stiffness = Spring.StiffnessMedium), label = "press")
    val shape = RoundedCornerShape(14.dp)
    val brush = when {
        primary -> Brush.horizontalGradient(listOf(AccentBlue, AccentCyan.copy(alpha = 0.85f)))
        else -> Brush.horizontalGradient(listOf(Color(0x332B6BFF), Color(0x1A38D5FF)))
    }
    val textColor = when {
        primary -> Color(0xFF031026)
        danger -> DangerSoft
        else -> InkWhite
    }
    Box(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(brush)
            .border(1.dp, AccentCyan.copy(alpha = if (hovered) 0.9f else 0.35f), shape)
            .hoverable(source)
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = textColor, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

/** Animated selectable pill (gender, exercise type, etc.). */
@Composable
internal fun SelectChip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) AccentBlue.copy(alpha = 0.45f) else Color(0x14FFFFFF), tween(220), label = "chipBg")
    val border by animateColorAsState(if (selected) AccentCyan else Color(0x333A6BC8), tween(220), label = "chipBorder")
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (selected) InkWhite else MutedText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}

@Composable
internal fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, color = AccentCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
}

@Composable
internal fun NeonField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    supporting: String? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        supportingText = supporting?.let { { Text(it, fontSize = 10.sp) } },
        modifier = modifier,
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = AccentCyan,
            unfocusedBorderColor = Color(0x553A6BC8),
            focusedLabelColor = AccentCyan,
            unfocusedLabelColor = MutedText,
            cursorColor = AccentCyan,
            focusedTextColor = InkWhite,
            unfocusedTextColor = InkWhite,
            focusedContainerColor = Color(0x14FFFFFF),
            unfocusedContainerColor = Color(0x0AFFFFFF),
            focusedSupportingTextColor = MutedText,
            unfocusedSupportingTextColor = MutedText
        )
    )
}

/** Numeric counter that animates from its previous value to the new one. */
@Composable
internal fun AnimatedNumber(
    target: Double?,
    format: (Double) -> String,
    color: Color = InkWhite,
    fontSize: TextUnit = 32.sp,
    fontWeight: FontWeight = FontWeight.Bold
) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(target) {
        if (target != null) anim.animateTo(target.toFloat(), tween(900, easing = FastOutSlowInEasing))
    }
    Text(
        if (target == null) "—" else format(anim.value.toDouble()),
        color = color, fontSize = fontSize, fontWeight = fontWeight
    )
}

/** Slowly drifting blue light behind the whole application. */
@Composable
internal fun AmbientBackground() {
    val transition = rememberInfiniteTransition(label = "ambient")
    val p by transition.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(18000, easing = LinearEasing), RepeatMode.Reverse),
        label = "ambientP"
    )
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF040918), Color(0xFF071634), Color(0xFF050B1E))))
        val r = size.maxDimension * 0.6f
        drawCircle(
            Brush.radialGradient(
                listOf(AccentBlue.copy(alpha = 0.30f), Color.Transparent),
                center = Offset(size.width * (0.15f + 0.6f * p), size.height * 0.12f), radius = r
            ),
            radius = r, center = Offset(size.width * (0.15f + 0.6f * p), size.height * 0.12f)
        )
        drawCircle(
            Brush.radialGradient(
                listOf(AccentCyan.copy(alpha = 0.14f), Color.Transparent),
                center = Offset(size.width * (0.9f - 0.5f * p), size.height * 0.95f), radius = r * 0.8f
            ),
            radius = r * 0.8f, center = Offset(size.width * (0.9f - 0.5f * p), size.height * 0.95f)
        )
    }
}

/** Simple line icons: 0 = profile, 1 = training (dumbbell), 2 = progress (bars). */
@Composable
internal fun NavIcon(kind: Int, color: Color, modifier: Modifier = Modifier.size(22.dp)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.09f
        when (kind) {
            0 -> {
                drawCircle(color, w * 0.2f, Offset(w / 2f, h * 0.32f), style = Stroke(sw))
                drawArc(
                    color, 180f, 180f, false,
                    topLeft = Offset(w * 0.15f, h * 0.58f), size = Size(w * 0.7f, h * 0.7f),
                    style = Stroke(sw, cap = StrokeCap.Round)
                )
            }
            1 -> {
                drawLine(color, Offset(w * 0.22f, h / 2f), Offset(w * 0.78f, h / 2f), sw)
                drawRoundRect(color, Offset(w * 0.06f, h * 0.28f), Size(w * 0.14f, h * 0.44f), CornerRadius(sw))
                drawRoundRect(color, Offset(w * 0.80f, h * 0.28f), Size(w * 0.14f, h * 0.44f), CornerRadius(sw))
            }
            else -> {
                drawRoundRect(color, Offset(w * 0.12f, h * 0.55f), Size(w * 0.2f, h * 0.35f), CornerRadius(sw))
                drawRoundRect(color, Offset(w * 0.40f, h * 0.35f), Size(w * 0.2f, h * 0.55f), CornerRadius(sw))
                drawRoundRect(color, Offset(w * 0.68f, h * 0.12f), Size(w * 0.2f, h * 0.78f), CornerRadius(sw))
            }
        }
    }
}
