package com.fady.fitness.shared

import java.util.UUID
import kotlin.math.roundToInt

object Meal {
    const val BREAKFAST = "Breakfast"
    const val LUNCH = "Lunch"
    const val DINNER = "Dinner"
    const val SNACKS = "Snacks"
    val all = listOf(BREAKFAST, LUNCH, DINNER, SNACKS)
}

/**
 * How the calories for an entry were supplied.
 *  PER_SERVING: calories per serving × number of servings.
 *  PER_100G:    calories per 100 g × grams eaten / 100.
 *  TOTAL:       the user typed the total for the entry directly.
 */
object CalorieBasis {
    const val PER_SERVING = "PER_SERVING"
    const val PER_100G = "PER_100G"
    const val TOTAL = "TOTAL"
}

/**
 * One food or drink eaten. Macros are optional and are never filled in by the app; when a user marks
 * values as estimated, [estimated] is true and the UI labels them.
 */
data class FoodEntry(
    val id: String = UUID.randomUUID().toString(),
    val profileId: String,
    /** Local date as epoch day (LocalDate.toEpochDay()). */
    val epochDay: Long,
    val meal: String,
    val name: String,
    val basis: String = CalorieBasis.PER_SERVING,
    /** kcal per serving (PER_SERVING), per 100 g (PER_100G) or total (TOTAL). */
    val calorieValue: Double,
    /** Servings for PER_SERVING; grams for PER_100G; ignored for TOTAL. */
    val quantity: Double = 1.0,
    val servingDescription: String? = null,
    val proteinG: Double? = null,
    val carbsG: Double? = null,
    val fatG: Double? = null,
    val estimated: Boolean? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    val totalCalories: Int get() = foodCalories(basis, calorieValue, quantity)
}

/** Total kcal for an entry. Macros entered "per serving / per 100 g" are scaled the same way. */
fun foodCalories(basis: String, value: Double, quantity: Double): Int {
    if (value < 0 || quantity < 0) return 0
    return when (basis) {
        CalorieBasis.PER_100G -> (value * quantity / 100.0).roundToInt()
        CalorieBasis.TOTAL -> value.roundToInt()
        else -> (value * quantity).roundToInt()
    }
}

fun scaleNutrient(basis: String, perUnit: Double?, quantity: Double): Double? = perUnit?.let {
    when (basis) {
        CalorieBasis.PER_100G -> it * quantity / 100.0
        CalorieBasis.TOTAL -> it
        else -> it * quantity
    }
}

/** A food the user saves for quick re-use. Values are exactly what the user entered. */
data class SavedFood(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val basis: String = CalorieBasis.PER_SERVING,
    val calorieValue: Double,
    val defaultQuantity: Double = 1.0,
    val servingDescription: String? = null,
    val proteinG: Double? = null,
    val carbsG: Double? = null,
    val fatG: Double? = null,
    val estimated: Boolean? = null
)

/** A saved meal: a named group of items (each item stores totals for the amount eaten). */
data class SavedMeal(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val items: List<SavedFood> = emptyList()
)

data class FoodValidation(val ok: Boolean, val message: String)

fun validateFood(name: String, basis: String, calorieValue: Double?, quantity: Double?, macros: List<Double?>): FoodValidation {
    if (name.isBlank()) return FoodValidation(false, "Enter a food or drink name.")
    if (calorieValue == null || calorieValue < 0) return FoodValidation(false, "Enter calories as a number of 0 or more.")
    if (calorieValue > 10000) return FoodValidation(false, "That calorie value looks too large. Check the number.")
    if (basis != CalorieBasis.TOTAL) {
        if (quantity == null || quantity <= 0) return FoodValidation(false, if (basis == CalorieBasis.PER_100G) "Enter grams eaten." else "Enter number of servings.")
        if (basis == CalorieBasis.PER_100G && quantity > 5000) return FoodValidation(false, "Grams eaten looks too large.")
        if (basis == CalorieBasis.PER_SERVING && quantity > 50) return FoodValidation(false, "Servings looks too large.")
    }
    if (macros.any { it != null && (it < 0 || it > 1000) }) return FoodValidation(false, "Protein, carbs and fat must be between 0 and 1000 g.")
    val total = foodCalories(basis, calorieValue, quantity ?: 1.0)
    if (total > 15000) return FoodValidation(false, "This entry totals $total kcal. Check the amounts.")
    return FoodValidation(true, "")
}

data class DayIntake(
    val epochDay: Long,
    val calories: Int,
    val byMeal: Map<String, Int>,
    val proteinG: Double?,
    val carbsG: Double?,
    val fatG: Double?,
    val entries: Int
)

fun intakeForDay(entries: List<FoodEntry>, epochDay: Long): DayIntake {
    val day = entries.filter { it.epochDay == epochDay }
    fun macro(sel: (FoodEntry) -> Double?): Double? {
        val vals = day.mapNotNull { e -> scaleNutrient(e.basis, sel(e), e.quantity) }
        return if (vals.isEmpty()) null else vals.sum()
    }
    return DayIntake(
        epochDay,
        day.sumOf { it.totalCalories },
        Meal.all.associateWith { m -> day.filter { it.meal == m }.sumOf { it.totalCalories } },
        macro { it.proteinG }, macro { it.carbsG }, macro { it.fatG },
        day.size
    )
}
