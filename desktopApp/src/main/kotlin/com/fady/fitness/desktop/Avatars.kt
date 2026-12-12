@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.fady.fitness.desktop

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import javax.imageio.ImageIO
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.loadSvgPainter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal data class AvatarOption(val key: String, val style: String, val collection: String)

/** Six built-in avatars. Each key maps to desktopApp/src/main/resources/avatars/<key>.svg */
internal val avatarOptions = listOf(
    AvatarOption("female_athlete", "Athlete", "Female"),
    AvatarOption("female_runner", "Runner", "Female"),
    AvatarOption("female_strength", "Strength", "Female"),
    AvatarOption("male_athlete", "Athlete", "Male"),
    AvatarOption("male_runner", "Runner", "Male"),
    AvatarOption("male_strength", "Strength", "Male")
)

/**
 * Old profiles stored just "athlete" / "runner" / "strength". Those are mapped to the matching
 * avatar of the profile's gender so existing saved data still shows a sensible avatar.
 */
internal fun resolveAvatarKey(avatarId: String, sex: String): String {
    if (avatarOptions.any { it.key == avatarId }) return avatarId
    val prefix = if (sex == "Female") "female" else "male"
    val style = if (avatarId in listOf("athlete", "runner", "strength")) avatarId else "athlete"
    return "${prefix}_$style"
}

@Composable
internal fun AvatarImage(key: String, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Fit) {
    val density = LocalDensity.current
    // Prefer the PNG artwork; fall back to the bundled SVG if the PNG is missing.
    val painter: Painter? = remember(key, density) {
        runCatching {
            val loader = Thread.currentThread().contextClassLoader
            loader.getResourceAsStream("avatars/$key.png")?.use { stream ->
                ImageIO.read(stream)?.let { BitmapPainter(it.toComposeImageBitmap()) }
            } ?: loader.getResourceAsStream("avatars/$key.svg")?.use { loadSvgPainter(it, density) }
        }.getOrNull()
    }
    if (painter != null) {
        Image(painter, contentDescription = key, modifier = modifier, contentScale = contentScale)
    } else {
        FallbackAvatar(modifier)
    }
}

@Composable
private fun FallbackAvatar(modifier: Modifier) {
    Canvas(modifier) {
        val cx = size.width / 2f
        drawCircle(Color(0xFFFFC99C), size.minDimension * 0.15f, Offset(cx, size.height * 0.28f))
        drawRoundRect(
            Color(0xFF2586D8), Offset(cx - size.width * 0.24f, size.height * 0.46f),
            androidx.compose.ui.geometry.Size(size.width * 0.48f, size.height * 0.42f),
            androidx.compose.ui.geometry.CornerRadius(size.width * 0.1f)
        )
    }
}

@Composable
private fun AvatarCard(option: AvatarOption, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scale by animateFloatAsState(
        if (selected) 1.06f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "avatarScale"
    )
    val border by animateColorAsState(if (selected) AccentCyan else Color(0x333A6BC8), tween(240), label = "avatarBorder")
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.graphicsLayer { scaleX = scale; scaleY = scale },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(shape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            if (selected) AccentBlue.copy(alpha = 0.55f) else Color(0x331E4FB8),
                            Color(0x1A071634)
                        )
                    )
                )
                .border(if (selected) 2.dp else 1.dp, border, shape)
                .clickable(onClick = onClick)
        ) {
            AvatarImage(option.key, Modifier.fillMaxWidth().aspectRatio(1f))
        }
        Text(
            option.style,
            color = if (selected) AccentCyan else MutedText,
            fontSize = 12.sp, fontWeight = FontWeight.SemiBold
        )
    }
}

/** Six-avatar selector: Female and Male collections, three styles each. */
@Composable
internal fun AvatarPicker(selectedKey: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        listOf("Female", "Male").forEach { collection ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "${collection.uppercase()} COLLECTION",
                    color = MutedText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    avatarOptions.filter { it.collection == collection }.forEach { option ->
                        AvatarCard(
                            option, selectedKey == option.key,
                            Modifier.weight(1f).padding(vertical = 4.dp)
                        ) { onSelect(option.key) }
                    }
                }
            }
        }
    }
}
