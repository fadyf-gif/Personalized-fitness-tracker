package com.fady.fitness.desktop
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fady.fitness.R
internal data class AvatarOption(val key: String, val style: String, val collection: String)

/** Built-in avatars: the original six plus the twenty-avatar crew pack (10 female, 10 male). */
internal val avatarOptions = listOf(
    AvatarOption("female_athlete", "Athlete", "Female"),
    AvatarOption("female_runner", "Runner", "Female"),
    AvatarOption("female_strength", "Strength", "Female"),
    AvatarOption("male_athlete", "Athlete", "Male"),
    AvatarOption("male_runner", "Runner", "Male"),
    AvatarOption("male_strength", "Strength", "Male")
) + listOf("Curls", "Sprint", "Flex", "Poise", "Spark", "Power", "Glow", "Grind", "Silver", "Crimson")
    .mapIndexed { i, style -> AvatarOption("avatar_female_%02d".format(i + 1), style, "Female") } +
    listOf("Classic", "Mass", "Steady", "Pocket", "Beard", "Sprint", "Titan", "Lean", "Iron", "Ape")
        .mapIndexed { i, style -> AvatarOption("avatar_male_%02d".format(i + 1), style, "Male") }

private val avatarResources: Map<String, Int> = mapOf(
    "female_athlete" to R.drawable.female_athlete, "female_runner" to R.drawable.female_runner,
    "female_strength" to R.drawable.female_strength, "male_athlete" to R.drawable.male_athlete,
    "male_runner" to R.drawable.male_runner, "male_strength" to R.drawable.male_strength,
    "avatar_female_01" to R.drawable.avatar_female_01, "avatar_female_02" to R.drawable.avatar_female_02,
    "avatar_female_03" to R.drawable.avatar_female_03, "avatar_female_04" to R.drawable.avatar_female_04,
    "avatar_female_05" to R.drawable.avatar_female_05, "avatar_female_06" to R.drawable.avatar_female_06,
    "avatar_female_07" to R.drawable.avatar_female_07, "avatar_female_08" to R.drawable.avatar_female_08,
    "avatar_female_09" to R.drawable.avatar_female_09, "avatar_female_10" to R.drawable.avatar_female_10,
    "avatar_male_01" to R.drawable.avatar_male_01, "avatar_male_02" to R.drawable.avatar_male_02,
    "avatar_male_03" to R.drawable.avatar_male_03, "avatar_male_04" to R.drawable.avatar_male_04,
    "avatar_male_05" to R.drawable.avatar_male_05, "avatar_male_06" to R.drawable.avatar_male_06,
    "avatar_male_07" to R.drawable.avatar_male_07, "avatar_male_08" to R.drawable.avatar_male_08,
    "avatar_male_09" to R.drawable.avatar_male_09, "avatar_male_10" to R.drawable.avatar_male_10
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

@Composable internal fun AvatarImage(key: String, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Fit) {
    val id = avatarResources[key] ?: avatarResources[resolveAvatarKey(key, if (key.startsWith("female")) "Female" else "Male")] ?: R.drawable.male_strength
    Image(painterResource(id), contentDescription = key, modifier = modifier, contentScale = contentScale)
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

/** Avatar selector: Female and Male collections shown as a grid (originals first, then the crew pack). */
@Composable
internal fun AvatarPicker(selectedKey: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        listOf("Female", "Male").forEach { collection ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "${collection.uppercase()} COLLECTION",
                    color = MutedText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp
                )
                avatarOptions.filter { it.collection == collection }.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { option ->
                            AvatarCard(
                                option, selectedKey == option.key,
                                Modifier.weight(1f).padding(vertical = 4.dp)
                            ) { onSelect(option.key) }
                        }
                        repeat(4 - row.size) { Box(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}
