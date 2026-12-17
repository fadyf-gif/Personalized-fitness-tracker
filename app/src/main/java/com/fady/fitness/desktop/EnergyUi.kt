package com.fady.fitness.desktop

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
    val plan = buildGoalPlan(m.maintenance, bmr, profile.sex, weight, profile.goalWeightKg, profile.weeklyGoalKg, UnitPrefs.unit)
    return EnergyContext(weight, bmr, m, plan, method, level)
}

// Display helpers. They read the GLOBAL unit preference; the profile parameter is kept so existing
// call sites stay unchanged. Values passed in are always kilograms.
internal fun weightUnit(@Suppress("UNUSED_PARAMETER") profile: FitnessProfile? = null) = UnitPrefs.unit.symbol
internal fun showWeight(@Suppress("UNUSED_PARAMETER") profile: FitnessProfile?, kg: Double) = fromKg(kg, UnitPrefs.unit)
internal fun fmtWeight(@Suppress("UNUSED_PARAMETER") profile: FitnessProfile?, kg: Double, decimals: Int = 1) = formatWeight(kg, UnitPrefs.unit, decimals)
internal fun fmtWeight(kg: Double, decimals: Int = 1) = formatWeight(kg, UnitPrefs.unit, decimals)

/** Weight box with a kg/lbs selector beside it: "Weight lifted [100] [lbs ▾]". */
@Composable
internal fun WeightField(
    value: String,
    unit: WeightUnit,
    onValue: (String) -> Unit,
    onUnit: (WeightUnit) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    supporting: String? = null
) {
    var open by remember { mutableStateOf(false) }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        NeonField(value, { onValue(it.filter { c -> c.isDigit() || c == '.' }) }, label, Modifier.weight(1f), supporting)
        Box {
            Text(
                "${unit.symbol} ▾", color = InkWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0x332B6BFF))
                    .border(1.dp, AccentCyan.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .clickable { open = true }.padding(horizontal = 12.dp, vertical = 14.dp)
            )
            DropdownMenu(open, { open = false }, Modifier.background(MenuSurface)) {
                WeightUnit.entries.forEach { u ->
                    DropdownMenuItem(text = { Text(u.label, color = if (u == unit) AccentCyan else InkWhite) }, onClick = { onUnit(u); open = false })
                }
            }
        }
    }
}

/** Global preference chips (kg / lbs). Changing it only affects display. */
@Composable
internal fun UnitPreferenceSelector(modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Weight unit", color = MutedText, fontSize = 11.sp)
        WeightUnit.entries.forEach { u -> SelectChip(u.label, UnitPrefs.unit == u) { if (UnitPrefs.unit != u) setWeightUnit(u) } }
    }
}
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
