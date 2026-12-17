package com.fady.fitness.desktop

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fady.fitness.shared.*

internal val GoodGreen = Color(0xFF5BE3A1)
internal val AmberSoft = Color(0xFFFFC266)

/** Everything the Food and Goals tabs need to talk about calories consistently. */
internal data class EnergyContext(
    val weightKg: Double,
    val bmr: Int?,
    val maintenance: MaintenanceEstimate?,
    val plan: GoalPlan?,
    val method: EnergyMethod,
    val level: ActivityLevel
)

internal fun energyContext(profile: FitnessProfile): EnergyContext {
    val weight = bodyWeightOn(profile, System.currentTimeMillis())
    val method = EnergyMethod.of(profile.energyMethod)
    val level = ActivityLevel.of(profile.activityLevel)
    val bmr = mifflinStJeor(profile.age, profile.sex ?: "", weight, profile.heightCm)
        ?: return EnergyContext(weight, null, null, null, method, level)
    val m = maintenanceFor(bmr, method, level, profile.averageDailyActiveCalories)
    val plan = buildGoalPlan(m.maintenance, bmr, profile.sex, weight, profile.goalWeightKg, profile.weeklyGoalKg)
    return EnergyContext(weight, bmr, m, plan, method, level)
}

internal fun weightUnit(profile: FitnessProfile) = if (profile.weightUnit == "lb") "lb" else "kg"
internal fun showWeight(profile: FitnessProfile, kg: Double) = if (weightUnit(profile) == "lb") kgToLb(kg) else kg
internal fun fmtWeight(profile: FitnessProfile, kg: Double) = "${formatNumber(Math.round(showWeight(profile, kg) * 10) / 10.0)} ${weightUnit(profile)}"
internal fun signedRange(r: CalorieRange): String = if (r.low == r.high) "${r.low}" else "${r.low} to ${r.high}"

/** Animated horizontal progress bar. */
@Composable
internal fun ProgressBar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    val f by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(800), label = "bar")
    Box(modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(Color(0x22FFFFFF))) {
        Box(Modifier.fillMaxWidth(f).fillMaxHeight().clip(RoundedCornerShape(5.dp)).background(color))
    }
}

@Composable
internal fun MetricTile(label: String, value: String, caption: String = "", color: Color = InkWhite, modifier: Modifier = Modifier) {
    GlassPanel(modifier) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, color = MutedText, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
            Text(value, color = color, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            if (caption.isNotBlank()) Text(caption, color = MutedText, fontSize = 10.sp)
        }
    }
}

@Composable
internal fun TileGrid(tiles: List<@Composable (Modifier) -> Unit>, perRow: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(perRow).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { it(Modifier.weight(1f)) }
                repeat(perRow - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}
