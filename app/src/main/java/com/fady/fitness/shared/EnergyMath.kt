package com.fady.fitness.shared

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * Energy-expenditure and weight-management calculations. Pure Kotlin, no Android dependencies, so
 * every function here is covered by JVM unit tests. Methodology: docs/CALORIE_METHODOLOGY.md.
 */

const val KCAL_PER_KG = 7700.0
const val KCAL_PER_LB = 3500.0
const val LB_PER_KG = 2.2046226218
const val CM_PER_INCH = 2.54
const val KM_PER_MILE = 1.609344

fun kgToLb(kg: Double) = kg * LB_PER_KG
fun lbToKg(lb: Double) = lb * KG_PER_LB
fun cmToIn(cm: Double) = cm / CM_PER_INCH
fun inToCm(inch: Double) = inch * CM_PER_INCH
fun kmToMiles(km: Double) = km / KM_PER_MILE
fun milesToKm(mi: Double) = mi * KM_PER_MILE

/** Planning approximation only: ~7,700 kcal cumulative deficit ≈ 1 kg (≈3,500 kcal ≈ 1 lb). */
fun deficitForKg(kg: Double) = kg * KCAL_PER_KG
fun deficitForLb(lb: Double) = lb * KCAL_PER_LB
fun kgFromDeficit(kcal: Double) = kcal / KCAL_PER_KG

/** An estimate expressed as a range. Never shown as a single exact number. */
data class CalorieRange(val low: Int, val high: Int) {
    init { require(low <= high) { "low must be <= high" } }
    val mid: Int get() = (low + high) / 2
    operator fun plus(o: CalorieRange) = CalorieRange(low + o.low, high + o.high)
    fun label(): String = if (low == high) "≈$low kcal" else "$low–$high kcal"

    companion object {
        val ZERO = CalorieRange(0, 0)
        fun sum(items: Iterable<CalorieRange>) = items.fold(ZERO) { a, b -> a + b }
    }
}

/** Gross and net (above resting) estimates for one activity or session. */
data class ExpenditureEstimate(val gross: CalorieRange, val net: CalorieRange, val metLow: Double, val metHigh: Double)

/**
 * Relative uncertainty applied around a Compendium MET. Compendium values describe an average
 * adult; individual measured costs commonly differ by 15–20% or more (fitness, technique, economy,
 * terrain). ±15% is used for continuous, well-defined activities.
 */
const val MET_UNCERTAINTY = 0.15

/** 1 MET ≈ 3.5 ml O2/kg/min ≈ 1 kcal/kg/h (5 kcal per litre O2). kcal/min = MET × 3.5 × kg / 200. */
fun kcalPerMinute(met: Double, kg: Double) = met * 3.5 * kg / 200.0

fun estimateFromMet(met: Double, kg: Double, minutes: Double, uncertainty: Double = MET_UNCERTAINTY): ExpenditureEstimate {
    if (met <= 0 || kg <= 0 || minutes <= 0) return ExpenditureEstimate(CalorieRange.ZERO, CalorieRange.ZERO, 0.0, 0.0)
    val lo = met * (1 - uncertainty)
    val hi = met * (1 + uncertainty)
    return estimateFromMetRange(lo, hi, kg, minutes)
}

fun estimateFromMetRange(metLow: Double, metHigh: Double, kg: Double, minutes: Double): ExpenditureEstimate {
    if (kg <= 0 || minutes <= 0 || metHigh <= 0) return ExpenditureEstimate(CalorieRange.ZERO, CalorieRange.ZERO, 0.0, 0.0)
    val lo = min(metLow, metHigh); val hi = max(metLow, metHigh)
    fun kcal(m: Double) = kcalPerMinute(m, kg) * minutes
    val gross = CalorieRange(kcal(lo).roundToInt(), kcal(hi).roundToInt())
    // Net = energy above resting (subtract 1 MET for the same time); never negative.
    val net = CalorieRange(kcal(max(lo - 1.0, 0.0)).roundToInt(), kcal(max(hi - 1.0, 0.0)).roundToInt())
    return ExpenditureEstimate(gross, net, lo, hi)
}

// --------------------------------------------------------------------------------------------
// Speed / grade based METs (ACSM metabolic equations; valid ~3–7.5 km/h walking, >8 km/h running)
// --------------------------------------------------------------------------------------------

/** ACSM walking equation. speed km/h, grade as percent. Returns MET. */
fun acsmWalkingMet(speedKph: Double, gradePercent: Double = 0.0): Double {
    val mPerMin = speedKph * 1000.0 / 60.0
    val vo2 = 3.5 + 0.1 * mPerMin + 1.8 * mPerMin * (max(gradePercent, 0.0) / 100.0)
    return vo2 / 3.5
}

/** ACSM running equation. speed km/h, grade as percent. Returns MET. */
fun acsmRunningMet(speedKph: Double, gradePercent: Double = 0.0): Double {
    val mPerMin = speedKph * 1000.0 / 60.0
    val vo2 = 3.5 + 0.2 * mPerMin + 0.9 * mPerMin * (max(gradePercent, 0.0) / 100.0)
    return vo2 / 3.5
}

/** Compendium 2024 running rows (km/h midpoint → MET), used for outdoor running from pace. */
private val runningTable = listOf(
    5.1 to 3.3, 6.6 to 6.5, 7.3 to 7.8, 8.2 to 8.5, 9.1 to 9.0, 9.9 to 9.3, 10.8 to 10.5, 11.3 to 11.0,
    12.1 to 11.8, 12.9 to 12.0, 13.8 to 12.5, 14.5 to 13.0, 15.3 to 14.8, 16.1 to 14.8, 17.7 to 16.8,
    19.3 to 18.5, 20.9 to 19.8, 22.5 to 23.0
)
/** Compendium 2024 level walking rows. */
private val walkingTable = listOf(
    2.4 to 2.3, 3.5 to 2.8, 4.0 to 3.0, 5.0 to 3.8, 6.0 to 4.8, 6.8 to 5.5, 7.6 to 7.0, 8.5 to 8.5
)
/** Compendium 2024 outdoor cycling rows. */
private val cyclingTable = listOf(
    8.9 to 3.5, 15.1 to 5.8, 17.7 to 6.8, 20.9 to 8.0, 24.1 to 10.0, 28.2 to 12.0, 32.2 to 16.8
)

internal fun interpolate(table: List<Pair<Double, Double>>, x: Double): Double {
    if (x <= table.first().first) return table.first().second
    if (x >= table.last().first) return table.last().second
    for (i in 1 until table.size) {
        val (x1, y1) = table[i]
        val (x0, y0) = table[i - 1]
        if (x <= x1) return y0 + (y1 - y0) * (x - x0) / (x1 - x0)
    }
    return table.last().second
}

fun runningMetForSpeed(kph: Double) = interpolate(runningTable, kph)
fun walkingMetForSpeed(kph: Double) = interpolate(walkingTable, kph)
fun cyclingMetForSpeed(kph: Double) = interpolate(cyclingTable, kph)

/** Inputs a duration activity may have. Unknown values are null. */
data class ActivityInputs(
    val name: String,
    val minutes: Double,
    val bodyWeightKg: Double,
    val intensityMet: Double?,
    val speedKph: Double? = null,
    val inclinePercent: Double? = null,
    val distanceKm: Double? = null
)

/**
 * Picks the most specific MET available: ACSM equation when treadmill speed (and grade) is known,
 * Compendium speed tables when distance/duration give a speed, otherwise the chosen intensity's MET.
 * Returns the MET and a short description of the method used.
 */
fun resolveMet(i: ActivityInputs): Pair<Double, String>? {
    val n = i.name.lowercase()
    val speed = i.speedKph?.takeIf { it > 0 }
        ?: if ((i.distanceKm ?: 0.0) > 0 && i.minutes > 0) i.distanceKm!! / (i.minutes / 60.0) else null
    val grade = i.inclinePercent ?: 0.0
    val isWalk = n.contains("walk") && !n.contains("nordic") && !n.contains("race")
    val isRun = (n.contains("run") || n.contains("jog")) && !n.contains("stroller") && !n.contains("stair")
    if (speed != null && speed > 0) {
        when {
            n.contains("treadmill") && isRun -> return acsmRunningMet(speed, grade) to "ACSM running equation"
            n.contains("treadmill") && isWalk -> return acsmWalkingMet(speed, grade) to "ACSM walking equation"
            isRun && speed >= 6.0 -> return (if (grade > 0) acsmRunningMet(speed, grade) else runningMetForSpeed(speed)) to "Compendium running speed table"
            isWalk && speed <= 8.5 -> return (if (grade > 0) acsmWalkingMet(speed, grade) else walkingMetForSpeed(speed)) to "Compendium walking speed table"
            (n.contains("outdoor cycling") || n.contains("road cycling") || n.contains("bike commuting")) -> return cyclingMetForSpeed(speed) to "Compendium cycling speed table"
        }
    }
    return i.intensityMet?.takeIf { it > 0 }?.let { it to "Compendium MET for selected intensity" }
}

fun estimateActivity(i: ActivityInputs): ExpenditureEstimate {
    val met = resolveMet(i)?.first ?: return estimateFromMet(0.0, 0.0, 0.0)
    return estimateFromMet(met, i.bodyWeightKg, i.minutes)
}

// --------------------------------------------------------------------------------------------
// Resistance training: session-level estimate
// --------------------------------------------------------------------------------------------

/** Effort levels offered for resistance work, with Compendium anchors. */
object ResistanceEffort {
    const val LIGHT = "Light"
    const val MODERATE = "Moderate"
    const val VIGOROUS = "Vigorous"
    val all = listOf(LIGHT, MODERATE, VIGOROUS)
}

object TrainingStyle {
    const val TRADITIONAL = "Traditional"
    const val CIRCUIT = "Circuit"
    val all = listOf(TRADITIONAL, CIRCUIT)
}

/** One exercise within a resistance session. */
data class ResistanceBlock(
    val compound: Boolean,
    val sets: Int,
    val minutes: Double?,
    val restSeconds: Int?,
    val effort: String?,
    val style: String?
)

data class ResistanceSessionEstimate(
    val minutes: Double,
    val estimate: ExpenditureEstimate,
    val compoundShare: Double,
    val averageRestSeconds: Int
)

/** Typical working time per set (seconds) when the user did not record a duration. */
const val WORK_SECONDS_PER_SET = 40
const val DEFAULT_REST_SECONDS = 90

/** Estimated minutes for one block when no duration was recorded: sets × (work + rest). */
fun estimatedBlockMinutes(b: ResistanceBlock): Double =
    b.minutes?.takeIf { it > 0 } ?: (b.sets.coerceAtLeast(1) * (WORK_SECONDS_PER_SET + (b.restSeconds ?: DEFAULT_REST_SECONDS)) / 60.0)

/**
 * Session MET band.
 *  Traditional: Compendium 02054 (multiple exercises, 8–15 reps) 3.5 → 02052 (squats/deadlifts) 5.0 →
 *  02050 (vigorous lifting/bodybuilding) 6.0. Circuit: 02034 light 3.5, 02035 moderate 5.0,
 *  02055 supersets 5.8, 02040 vigorous 7.5.
 * The band is then shifted by exercise mix (compound share) and density (rest periods), and widened
 * by ±20% because resistance-training cost is far less certain than steady-state cardio.
 */
fun resistanceSessionMetBand(effort: String, style: String, compoundShare: Double, avgRestSeconds: Int): Pair<Double, Double> {
    val (lo, hi) = when (style) {
        TrainingStyle.CIRCUIT -> when (effort) {
            ResistanceEffort.LIGHT -> 3.5 to 5.0
            ResistanceEffort.VIGOROUS -> 5.8 to 7.5
            else -> 5.0 to 5.8
        }
        else -> when (effort) {
            ResistanceEffort.LIGHT -> 3.0 to 3.5
            ResistanceEffort.VIGOROUS -> 5.0 to 6.0
            else -> 3.5 to 5.0
        }
    }
    // Position inside the band from exercise mix: isolation-heavy sessions sit low, compound-heavy high.
    val mixPos = compoundShare.coerceIn(0.0, 1.0)
    // Density: ≤60 s rest raises cost, ≥180 s lowers it (factor 0.85–1.10).
    val density = when {
        avgRestSeconds <= 60 -> 1.10
        avgRestSeconds >= 180 -> 0.85
        else -> 1.10 - (avgRestSeconds - 60) / 120.0 * 0.25
    }
    val centre = (lo + (hi - lo) * mixPos) * density
    return centre * 0.80 to centre * 1.20
}

fun estimateResistanceSession(blocks: List<ResistanceBlock>, bodyWeightKg: Double): ResistanceSessionEstimate? {
    if (blocks.isEmpty() || bodyWeightKg <= 0) return null
    val minutesEach = blocks.map { estimatedBlockMinutes(it) }
    val total = minutesEach.sum()
    if (total <= 0) return null
    val compoundShare = blocks.indices.sumOf { if (blocks[it].compound) minutesEach[it] else 0.0 } / total
    val avgRest = (blocks.indices.sumOf { (blocks[it].restSeconds ?: DEFAULT_REST_SECONDS) * minutesEach[it] } / total).roundToInt()
    // Most frequent effort/style in the session (by time) decides the band.
    val effort = blocks.indices.groupBy { blocks[it].effort ?: ResistanceEffort.MODERATE }
        .maxByOrNull { (_, idx) -> idx.sumOf { minutesEach[it] } }!!.key
    val style = blocks.indices.groupBy { blocks[it].style ?: TrainingStyle.TRADITIONAL }
        .maxByOrNull { (_, idx) -> idx.sumOf { minutesEach[it] } }!!.key
    val (lo, hi) = resistanceSessionMetBand(effort, style, compoundShare, avgRest)
    return ResistanceSessionEstimate(total, estimateFromMetRange(lo, hi, bodyWeightKg, total), compoundShare, avgRest)
}

/** Epley estimated one-repetition maximum. Reliability drops above ~12 reps. */
fun epley1Rm(loadKg: Double, reps: Int): Double? = if (loadKg <= 0 || reps <= 0) null else if (reps == 1) loadKg else loadKg * (1 + reps / 30.0)

// --------------------------------------------------------------------------------------------
// BMR, TDEE and targets
// --------------------------------------------------------------------------------------------

enum class ActivityLevel(val label: String, val factor: Double, val description: String) {
    SEDENTARY("Sedentary", 1.2, "Desk job, little planned exercise"),
    LIGHT("Lightly active", 1.375, "Light exercise 1–3 days/week"),
    MODERATE("Moderately active", 1.55, "Moderate exercise 3–5 days/week"),
    VERY("Very active", 1.725, "Hard exercise 6–7 days/week"),
    EXTRA("Extra active", 1.9, "Physical job plus hard training");

    companion object { fun of(name: String?) = entries.firstOrNull { it.name == name } ?: SEDENTARY }
}

/**
 * Two consistent accounting methods — never mixed:
 *  BASELINE_PLUS_EXERCISE: maintenance = BMR × 1.2 (sedentary); logged exercise adds its NET calories.
 *  ACTIVITY_TDEE: maintenance = BMR × activity factor (or BMR + wearable active calories); logged
 *  exercise is already included and is shown for information only.
 */
enum class EnergyMethod(val label: String) {
    BASELINE_PLUS_EXERCISE("Sedentary baseline + logged exercise"),
    ACTIVITY_TDEE("Activity-adjusted TDEE (exercise already included)");

    companion object { fun of(name: String?) = entries.firstOrNull { it.name == name } ?: BASELINE_PLUS_EXERCISE }
}

/** Mifflin–St Jeor. */
fun mifflinStJeor(age: Int, sex: String, weightKg: Double, heightCm: Double): Int? {
    if (age <= 0 || weightKg <= 0.0 || heightCm <= 0.0 || sex !in listOf("Male", "Female")) return null
    return (10.0 * weightKg + 6.25 * heightCm - 5.0 * age + if (sex == "Male") 5.0 else -161.0).roundToInt()
}

data class MaintenanceEstimate(val bmr: Int, val maintenance: Int, val method: EnergyMethod, val basis: String)

fun maintenanceFor(
    bmr: Int, method: EnergyMethod, level: ActivityLevel, wearableActiveCalories: Int? = null
): MaintenanceEstimate = when (method) {
    EnergyMethod.BASELINE_PLUS_EXERCISE ->
        MaintenanceEstimate(bmr, (bmr * 1.2).roundToInt(), method, "BMR × 1.2 (sedentary baseline)")
    EnergyMethod.ACTIVITY_TDEE ->
        if (wearableActiveCalories != null && wearableActiveCalories > 0)
            MaintenanceEstimate(bmr, bmr + wearableActiveCalories, method, "BMR + average wearable active calories")
        else MaintenanceEstimate(bmr, (bmr * level.factor).roundToInt(), method, "BMR × ${level.factor} (${level.label})")
}

/** How much logged exercise counts toward expenditure under each method. Prevents double-counting. */
fun exerciseCreditedToExpenditure(method: EnergyMethod, exerciseNet: CalorieRange): CalorieRange =
    if (method == EnergyMethod.BASELINE_PLUS_EXERCISE) exerciseNet else CalorieRange.ZERO

/** Daily balance; positive deficit = eating less than estimated expenditure. */
data class DayBalance(
    val intake: Int,
    val maintenance: Int,
    val exerciseLogged: CalorieRange,
    val exerciseCredited: CalorieRange,
    val expenditure: CalorieRange,
    val deficit: CalorieRange
)

fun dayBalance(intake: Int, maintenance: Int, method: EnergyMethod, exerciseNet: CalorieRange): DayBalance {
    val credited = exerciseCreditedToExpenditure(method, exerciseNet)
    val expenditure = CalorieRange(maintenance + credited.low, maintenance + credited.high)
    return DayBalance(intake, maintenance, exerciseNet, credited, expenditure,
        CalorieRange(expenditure.low - intake, expenditure.high - intake))
}

/** Minimum intakes commonly used as a floor for unsupervised calorie targets. */
fun minimumIntake(sex: String): Int = if (sex == "Male") 1500 else 1200

data class GoalPlan(
    val maintenance: Int,
    /** Requested weekly loss after safety capping (kg/week). */
    val weeklyLossKg: Double,
    val plannedDailyDeficit: Int,
    val dailyTarget: Int,
    val floor: Int,
    val cappedForSafety: Boolean,
    val restrictive: Boolean,
    val kgToGo: Double,
    val daysToGoal: Int?,
    val notes: List<String>
)

/** Max planned loss: 1% of body weight per week, and never more than 1 kg/week. */
fun maxWeeklyLossKg(weightKg: Double) = min(weightKg * 0.01, 1.0)

/**
 * Builds the calorie target. The target never counts on exercise: under the baseline method logged
 * exercise adds to the deficit rather than to the food allowance, so users are not prompted to eat
 * back every estimated exercise calorie.
 */
fun buildGoalPlan(maintenance: Int, bmr: Int, sex: String, weightKg: Double, goalWeightKg: Double?, weeklyGoalKg: Double?, unit: WeightUnit = WeightUnit.KG): GoalPlan {
    val notes = mutableListOf<String>()
    val kgToGo = if (goalWeightKg != null && goalWeightKg > 0) max(weightKg - goalWeightKg, 0.0) else 0.0
    val requested = if (kgToGo > 0) (weeklyGoalKg ?: 0.5).coerceAtLeast(0.0) else 0.0
    val cap = maxWeeklyLossKg(weightKg)
    val weekly = min(requested, cap)
    val capped = requested > cap + 1e-9
    if (capped) notes += "Your requested rate was reduced to ${weightNumber(weekly, unit, 2)} ${unit.symbol}/week (about 1% of body weight or ${formatWeight(1.0, unit, 1)}, whichever is lower)."
    var deficit = (weekly * KCAL_PER_KG / 7.0).roundToInt()
    val floor = max(minimumIntake(sex), 0)
    var target = maintenance - deficit
    var restrictive = false
    if (target < floor) {
        restrictive = true
        target = floor
        deficit = max(maintenance - floor, 0)
        notes += "The target is held at $floor kcal so it does not become excessively restrictive. A slower pace is more sustainable."
    }
    if (deficit > maintenance * 0.25) {
        restrictive = true
        notes += "This deficit is more than 25% of your estimated maintenance. Consider a gentler rate or speak with a health professional."
    }
    if (target < bmr) notes += "The target is below your estimated BMR. That can be hard to sustain."
    val days = if (kgToGo > 0 && deficit > 0) (kgToGo * KCAL_PER_KG / deficit).roundToInt() else null
    if (goalWeightKg != null && goalWeightKg >= weightKg) notes += "You are at or below your goal weight; the target is set to maintenance."
    return GoalPlan(maintenance, weekly, deficit, target, floor, capped, restrictive, kgToGo, days, notes)
}
