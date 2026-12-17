package com.fady.fitness.shared

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt

fun epochDayOf(timestamp: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
    Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate().toEpochDay()

fun startOfDay(epochDay: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
    LocalDate.ofEpochDay(epochDay).atStartOfDay(zone).toInstant().toEpochMilli()

/** Weigh-ins sorted by date, falling back to the profile's current weight. */
fun weighIns(profile: FitnessProfile): List<WeightEntry> = (profile.weightHistory ?: emptyList()).sortedBy { it.date }

/** Body weight to use for an activity on [timestamp]: latest weigh-in on or before it, else profile weight. */
fun bodyWeightOn(profile: FitnessProfile, timestamp: Long): Double {
    val prior = weighIns(profile).lastOrNull { it.date <= timestamp + 86_399_999L }
    return prior?.weightKg ?: weighIns(profile).firstOrNull()?.weightKg ?: profile.weightKg
}

/** Effective body weight for a log: what was recorded at logging time, else the weigh-in history. */
fun logBodyWeight(log: WorkoutLog, profile: FitnessProfile): Double =
    log.bodyWeightKg?.takeIf { it > 0 } ?: bodyWeightOn(profile, log.date)

fun defaultMetFor(name: String, custom: List<ExerciseInfo> = emptyList()): Double? =
    ExerciseLibrary.find(name, custom)?.intensities?.firstOrNull()?.met

/** Duration-activity estimate for one cardio log. Null for resistance logs or missing data. */
fun estimateCardioLog(log: WorkoutLog, profile: FitnessProfile, custom: List<ExerciseInfo> = emptyList()): ExpenditureEstimate? {
    if (log.sets > 0 || log.minutes <= 0) return null
    val met = log.met ?: defaultMetFor(log.activity, custom) ?: 4.0
    return estimateActivity(
        ActivityInputs(log.activity, log.minutes.toDouble(), logBodyWeight(log, profile), met,
            log.speedKph, log.inclinePercent, log.distanceKm.takeIf { it > 0 })
    )
}

fun isCompound(name: String, custom: List<ExerciseInfo>): Boolean =
    (ExerciseLibrary.find(name, custom)?.mechanics ?: "Compound") == "Compound"

fun blockOf(log: WorkoutLog, custom: List<ExerciseInfo>) = ResistanceBlock(
    compound = isCompound(log.activity, custom),
    sets = log.sets,
    minutes = log.minutes.takeIf { it > 0 }?.toDouble(),
    restSeconds = log.restSeconds,
    effort = log.intensityLabel,
    style = log.trainingStyle
)

/** Resistance work on one day forms one session estimate (individual-set estimates would mislead). */
fun estimateResistanceDay(dayLogs: List<WorkoutLog>, profile: FitnessProfile, custom: List<ExerciseInfo> = emptyList()): ResistanceSessionEstimate? {
    val strength = dayLogs.filter { it.sets > 0 }
    if (strength.isEmpty()) return null
    val kg = strength.mapNotNull { it.bodyWeightKg }.firstOrNull() ?: bodyWeightOn(profile, strength.first().date)
    return estimateResistanceSession(strength.map { blockOf(it, custom) }, kg)
}

/** Training volume (documented definition): Σ load(kg) × reps for externally loaded sets. */
fun volumeKg(log: WorkoutLog): Double {
    if (log.sets <= 0) return 0.0
    val loads = log.loadsPerSetKg
    val reps = log.repsPerSet
    if (loads != null && reps != null && loads.size == reps.size && loads.isNotEmpty())
        return loads.indices.sumOf { if (loads[it] > 0) loads[it] * reps[it] else 0.0 }
    return if (log.loadKg > 0) log.loadKg * log.reps else 0.0
}

/** Load used on set [i] (kg): the per-set value when recorded, otherwise the log's single load. */
fun setLoadKg(log: WorkoutLog, i: Int): Double = log.loadsPerSetKg?.getOrNull(i) ?: log.loadKg

/** Best Epley e1RM across the sets of one log, using each set's own load and reps. */
fun bestE1rm(log: WorkoutLog): Double? {
    val reps = log.repsPerSet ?: emptyList()
    if (reps.isEmpty()) return epley1Rm(log.loadKg, log.reps / log.sets.coerceAtLeast(1))
    return reps.indices.mapNotNull { epley1Rm(setLoadKg(log, it), reps[it]) }.maxOrNull()
}

data class DaySummary(
    val epochDay: Long,
    val intake: Int?,
    val foodEntries: Int,
    val exerciseGross: CalorieRange,
    val exerciseNet: CalorieRange,
    val minutes: Double,
    val sessions: Int,
    val distanceKm: Double,
    val volumeKg: Double,
    val sets: Int,
    val reps: Int
)

fun summarizeDays(
    profile: FitnessProfile,
    logs: List<WorkoutLog>,
    foods: List<FoodEntry>,
    custom: List<ExerciseInfo> = emptyList()
): Map<Long, DaySummary> {
    val mine = logs.filter { it.profileId == profile.id }
    val myFood = foods.filter { it.profileId == profile.id }
    val logDays = mine.groupBy { epochDayOf(it.date) }
    val foodDays = myFood.groupBy { it.epochDay }
    return (logDays.keys + foodDays.keys).associateWith { day ->
        val dl = logDays[day].orEmpty()
        val cardio = dl.mapNotNull { estimateCardioLog(it, profile, custom) }
        val res = estimateResistanceDay(dl, profile, custom)
        val gross = CalorieRange.sum(cardio.map { it.gross }) + (res?.estimate?.gross ?: CalorieRange.ZERO)
        val net = CalorieRange.sum(cardio.map { it.net }) + (res?.estimate?.net ?: CalorieRange.ZERO)
        val f = foodDays[day]
        DaySummary(
            day,
            f?.sumOf { it.totalCalories },
            f?.size ?: 0,
            gross, net,
            dl.filter { it.sets == 0 }.sumOf { it.minutes }.toDouble() + (res?.minutes ?: 0.0),
            (if (dl.any { it.sets == 0 && it.minutes > 0 }) dl.count { it.sets == 0 && it.minutes > 0 } else 0) + (if (res != null) 1 else 0),
            dl.sumOf { it.distanceKm },
            dl.sumOf { volumeKg(it) },
            dl.sumOf { it.sets },
            dl.sumOf { it.reps }
        )
    }
}

// --------------------------------------------------------------------------------------------
// Progress feedback — conditional, never random, never guilt-based.
// --------------------------------------------------------------------------------------------

enum class ProgressStatus(val label: String) {
    ON_TRACK("On track"),
    SLOWER("Making progress, slower than planned"),
    INSUFFICIENT("Not enough information yet"),
    NEEDS_ATTENTION("Needs attention")
}

data class Feedback(val status: ProgressStatus, val headline: String, val details: List<String>, val celebrate: Boolean)

data class FeedbackInputs(
    val today: Long,                       // epoch day
    val goalIsLoss: Boolean,
    val plannedDailyDeficit: Int,
    val dailyTarget: Int,
    val intakeFloor: Int,
    val currentWeightKg: Double,
    val days: Map<Long, DaySummary>,
    val maintenance: Int,
    val method: EnergyMethod,
    val weights: List<Pair<Long, Double>>,    // epochDay → kg
    val waists: List<Pair<Long, Double>>,     // epochDay → cm
    val strengthTrendUp: Int,                // exercises with rising e1RM
    val strengthTrendTracked: Int,
    /** Display unit for messages only; every input above is in kg. */
    val unit: WeightUnit = WeightUnit.KG
)

/** Least-squares slope in kg/week over the given points (needs ≥3 points spanning ≥10 days). */
fun weeklySlope(points: List<Pair<Long, Double>>): Double? {
    if (points.size < 3) return null
    val span = points.maxOf { it.first } - points.minOf { it.first }
    if (span < 10) return null
    val xs = points.map { it.first.toDouble() }
    val ys = points.map { it.second }
    val mx = xs.average(); val my = ys.average()
    val num = xs.indices.sumOf { (xs[it] - mx) * (ys[it] - my) }
    val den = xs.sumOf { (it - mx) * (it - mx) }
    if (den == 0.0) return null
    return num / den * 7.0
}

/** Counts exercises whose best e1RM in the later half of the window beats the earlier half. */
fun strengthTrend(logs: List<WorkoutLog>, today: Long, windowDays: Int = 42): Pair<Int, Int> {
    val recent = logs.filter { it.sets > 0 && it.loadKg > 0 && today - epochDayOf(it.date) in 0..windowDays.toLong() }
    var up = 0; var tracked = 0
    recent.groupBy { it.activity }.forEach { (_, ls) ->
        if (ls.size < 2) return@forEach
        val sorted = ls.sortedBy { it.date }
        val half = sorted.size / 2
        fun best(l: List<WorkoutLog>) = l.mapNotNull { bestE1rm(it) }.maxOrNull()
        val a = best(sorted.take(half)); val b = best(sorted.drop(half))
        if (a != null && b != null) { tracked++; if (b > a * 1.01) up++ }
    }
    return up to tracked
}

private val onTrackMessages = listOf(
    "Excellent work! You're staying within your calorie target and maintaining consistency.",
    "You're building momentum. Your weekly calorie balance is moving in the right direction.",
    "Your consistency is paying off. Keep following your plan.",
    "You're getting closer to your target. Your training and nutrition habits are working together."
)

fun evaluateProgress(i: FeedbackInputs): Feedback {
    val week = (i.today - 6..i.today).mapNotNull { i.days[it] }
    val foodDays = week.filter { it.intake != null && it.foodEntries > 0 }
    val trainingDays = week.count { it.sessions > 0 }
    val recentWeights = i.weights.filter { i.today - it.first in 0..35 }
    val slope = weeklySlope(recentWeights)
    val waistDrop = i.waists.filter { i.today - it.first in 0..56 }.sortedBy { it.first }.let {
        if (it.size >= 2) it.first().second - it.last().second else null
    }
    val details = mutableListOf<String>()
    val avgIntake = if (foodDays.isEmpty()) null else foodDays.sumOf { it.intake!! } / foodDays.size
    val avgDeficit = if (foodDays.isEmpty()) null else foodDays.map { d ->
        dayBalance(d.intake!!, i.maintenance, i.method, d.exerciseNet).deficit.mid
    }.average().roundToInt()
    val weeklyDeficit = if (foodDays.size >= 5 && avgDeficit != null) avgDeficit * 7 else null

    // ---- Needs attention: unsafe or clearly off-plan patterns (described without blame) ----
    val maxSafeLoss = maxWeeklyLossKg(i.currentWeightKg)
    val attention = mutableListOf<String>()
    if (avgIntake != null && foodDays.size >= 3 && avgIntake < i.intakeFloor)
        attention += "Your logged intake has averaged about $avgIntake kcal, below the ${i.intakeFloor} kcal minimum this app uses. Eating a little more is likely to be more sustainable — and please check in with a health professional if eating enough feels difficult."
    if (avgDeficit != null && foodDays.size >= 3 && avgDeficit > 1000)
        attention += "Your estimated deficit (~$avgDeficit kcal/day) is larger than this app recommends. A smaller, steadier deficit is easier to maintain."
    if (slope != null && i.goalIsLoss && -slope > maxSafeLoss * 1.25)
        attention += "Weight is trending down faster than about 1% of body weight per week. Some early loss is often water, but a slower pace is generally recommended."
    if (attention.isNotEmpty()) return Feedback(ProgressStatus.NEEDS_ATTENTION, "Let's adjust the pace", attention, false)

    if (foodDays.size < 3 && recentWeights.size < 2) {
        return Feedback(ProgressStatus.INSUFFICIENT, "Keep logging to unlock feedback",
            listOf("Log food on at least 3 days this week and weigh in a few times so trends can be estimated. One day's numbers say very little on their own."), false)
    }

    if (i.goalIsLoss && avgDeficit != null && foodDays.size >= 4 && avgDeficit < -250 && (slope == null || slope > 0.05)) {
        details += "Your logged days averaged an estimated surplus of about ${-avgDeficit} kcal. That's useful information — small adjustments to portions or snacks are usually easier than big changes."
        details += "Weight is only one measurement of progress; keep logging so the trend is clearer."
        return Feedback(ProgressStatus.NEEDS_ATTENTION, "This week's balance is above plan", details, false)
    }

    val celebrate = mutableListOf<String>()
    val withinTarget = avgIntake != null && foodDays.size >= 4 && avgIntake <= i.dailyTarget + 100 && avgIntake >= i.intakeFloor
    if (withinTarget) celebrate += onTrackMessages[(i.today % onTrackMessages.size).toInt()]
    if (weeklyDeficit != null && i.plannedDailyDeficit > 0 && weeklyDeficit >= i.plannedDailyDeficit * 7 * 0.9 && avgDeficit!! <= 1000)
        celebrate += "You've achieved your planned weekly calorie deficit (≈${weeklyDeficit} kcal estimated). Keep the same sustainable approach."
    if (i.strengthTrendTracked > 0 && i.strengthTrendUp * 2 >= i.strengthTrendTracked && i.strengthTrendUp > 0)
        celebrate += "Great progress! Your strength is improving on ${i.strengthTrendUp} of ${i.strengthTrendTracked} tracked exercises while you work toward your weight goal."
    if (trainingDays >= 3) details += "You trained on $trainingDays of the last 7 days."

    val scaleSlow = i.goalIsLoss && slope != null && slope > -0.1
    val otherSigns = (waistDrop != null && waistDrop >= 1.0) || (i.strengthTrendUp > 0)
    if (scaleSlow) {
        val d = mutableListOf("Your weight is only one measurement of progress. Changes in body composition, muscle development and fat loss may not always be reflected immediately on the scale.")
        if (waistDrop != null && waistDrop >= 1.0 && i.strengthTrendUp > 0)
            d += "Your strength is improving and your waist measurement is down about ${"%.1f".format(waistDrop)} cm. These can be positive signs even when scale weight changes slowly."
        else if (waistDrop != null && waistDrop >= 1.0)
            d += "Your waist measurement is down about ${"%.1f".format(waistDrop)} cm, which may suggest progress the scale isn't showing yet."
        else if (i.strengthTrendUp > 0)
            d += "Your strength is improving. That's real progress, although without body-composition measurements the app can't tell whether you've gained muscle."
        else d += "Water, salt intake and training can mask changes for a week or two. Waist measurements every 1–2 weeks help show the bigger picture."
        if (otherSigns) d += "The scale may not tell the whole story. Your improving measurements and training performance deserve recognition."
        return Feedback(ProgressStatus.SLOWER, "Progress may be slower on the scale", d + details, otherSigns)
    }

    val trendingWell = !i.goalIsLoss || (slope != null && slope <= -0.1) || withinTarget
    return if (trendingWell && (celebrate.isNotEmpty() || (slope != null && slope <= -0.1))) {
        if (slope != null && slope <= -0.1 && i.goalIsLoss) details.add(0, "Your weight trend is about ${weightNumber(abs(slope), i.unit, 2)} ${i.unit.symbol} per week downward over recent weigh-ins.")
        Feedback(ProgressStatus.ON_TRACK, "On track", celebrate + details, celebrate.isNotEmpty())
    } else {
        Feedback(ProgressStatus.INSUFFICIENT, "Keep going — the picture is still forming",
            listOf("A few more days of food logs and weigh-ins will make the trend clearer.") + details, false)
    }
}
