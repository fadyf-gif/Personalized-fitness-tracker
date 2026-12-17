package com.fady.fitness.shared

/**
 * Offline exercise and activity library.
 *
 * The library is plain Kotlin data so it works without a network connection, can be unit tested on
 * the JVM, and is easy to extend: add a `family { v(...) }` block in one of the ResistanceLibrary*.kt
 * files, or an `activity(...)` line in ActivityLibrary.kt.
 *
 * Every activity MET value records the Compendium of Physical Activities code it came from
 * (Herrmann et al., 2024 Adult Compendium, pacompendium.com). See docs/CALORIE_METHODOLOGY.md.
 */

object Difficulty {
    const val BEGINNER = "Beginner"
    const val INTERMEDIATE = "Intermediate"
    const val ADVANCED = "Advanced"
}

object Equipment {
    const val BARBELL = "Barbell"
    const val EZ_BAR = "EZ bar"
    const val TRAP_BAR = "Trap bar"
    const val DUMBBELL = "Dumbbell"
    const val KETTLEBELL = "Kettlebell"
    const val CABLE = "Cable"
    const val BAND = "Resistance band"
    const val MACHINE = "Machine"
    const val SMITH = "Smith machine"
    const val BODYWEIGHT = "Bodyweight"
    const val RINGS = "Gymnastic rings"
    const val SUSPENSION = "Suspension trainer"
    const val MED_BALL = "Medicine ball"
    const val SANDBAG = "Sandbag"
    const val VEST = "Weighted vest"
    const val PLATE = "Weight plate"
    const val LANDMINE = "Landmine"
    const val SLED = "Sled"
    const val GRIPPER = "Grip trainer"
    const val STABILITY_BALL = "Stability ball"
    const val AB_WHEEL = "Ab wheel"
    const val NONE = "None"

    /** Equipment that does not add external load by itself. */
    val unloaded = setOf(BODYWEIGHT, RINGS, SUSPENSION, STABILITY_BALL, AB_WHEEL, NONE)
}

/** One selectable intensity for a duration-based activity. MET values come from the Compendium. */
data class IntensityLevel(
    val label: String,
    val met: Double,
    /** Compendium code, or "estimate" when the Compendium marks the value as estimated / no code applies. */
    val source: String
)

data class ExerciseInfo(
    val name: String,
    val aliases: List<String> = emptyList(),
    /** "strength" (sets × reps) or "cardio" (duration based) — the same values the app already stores. */
    val kind: String,
    /** Main group shown in lists (muscle group for resistance, activity group otherwise). */
    val category: String,
    /** Every muscle group / category this entry is filed under (includes [category]). */
    val groups: List<String> = listOf(category),
    val primaryMuscles: List<String> = emptyList(),
    val secondaryMuscles: List<String> = emptyList(),
    val equipment: String = Equipment.NONE,
    val movementPattern: String = "",
    /** "Compound", "Isolation" or "" for non-resistance activities. */
    val mechanics: String = "",
    val difficulty: String = Difficulty.BEGINNER,
    /** True when the exercise uses external load (weights, machine stack, band, vest...). */
    val weighted: Boolean = false,
    val variations: List<String> = emptyList(),
    val instructions: String = "",
    val safety: String = "",
    /** "reps" or "seconds" for resistance holds such as planks and hangs. */
    val measure: String = "reps",
    /** Duration-based activities: available intensities (first = default). */
    val intensities: List<IntensityLevel> = emptyList(),
    val custom: Boolean = false
) {
    val isResistance: Boolean get() = kind == "strength"
    /** Representative MET kept for backwards compatibility with [TrainingTemplate]. */
    val representativeMet: Double
        get() = intensities.firstOrNull()?.met ?: if (mechanics == "Compound") 5.0 else 3.5

    fun matches(query: String): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return true
        val terms = q.lowercase().split(' ', ',', '-', '/').filter { it.isNotBlank() }
        val haystack = buildString {
            append(name); append(' ')
            aliases.forEach { append(it); append(' ') }
            groups.forEach { append(it); append(' ') }
            primaryMuscles.forEach { append(it); append(' ') }
            secondaryMuscles.forEach { append(it); append(' ') }
            append(equipment); append(' '); append(movementPattern)
        }.lowercase().replace('-', ' ')
        return terms.all { haystack.contains(it) }
    }

    fun toTemplate(): TrainingTemplate = TrainingTemplate(name, category, representativeMet, kind)
}

object MuscleGroups {
    val all = listOf(
        "Chest", "Back", "Shoulders", "Biceps", "Triceps", "Forearms", "Quadriceps", "Hamstrings",
        "Glutes", "Calves", "Core", "Full body", "Calisthenics"
    )
}

/** Scope for declaring a family of closely related exercises that share instructions. */
class FamilyScope internal constructor(
    private val group: String,
    private val alsoIn: List<String>,
    private val primary: List<String>,
    private val secondary: List<String>,
    private val pattern: String,
    private val mechanics: String,
    private val instructions: String,
    private val safety: String
) {
    internal val entries = mutableListOf<ExerciseInfo>()

    fun v(
        name: String,
        equipment: String,
        difficulty: String = Difficulty.INTERMEDIATE,
        aliases: List<String> = emptyList(),
        note: String = "",
        weighted: Boolean? = null,
        measure: String = "reps",
        groups: List<String> = emptyList(),
        mechanics: String? = null
    ) {
        entries += ExerciseInfo(
            name = name,
            aliases = aliases,
            kind = "strength",
            category = group,
            groups = (listOf(group) + alsoIn + groups).distinct(),
            primaryMuscles = primary,
            secondaryMuscles = secondary,
            equipment = equipment,
            movementPattern = pattern,
            mechanics = mechanics ?: this.mechanics,
            difficulty = difficulty,
            weighted = weighted ?: (equipment !in Equipment.unloaded || name.contains("Weighted", ignoreCase = true)),
            instructions = if (note.isBlank()) instructions else "$instructions $note",
            safety = safety,
            measure = measure
        )
    }
}

internal fun MutableList<ExerciseInfo>.family(
    group: String,
    primary: List<String>,
    secondary: List<String>,
    pattern: String,
    mechanics: String,
    instructions: String,
    safety: String,
    alsoIn: List<String> = emptyList(),
    block: FamilyScope.() -> Unit
) {
    val scope = FamilyScope(group, alsoIn, primary, secondary, pattern, mechanics, instructions, safety)
    scope.block()
    val names = scope.entries.map { it.name }
    scope.entries.forEach { e -> add(e.copy(variations = names.filter { it != e.name })) }
}

object ExerciseLibrary {
    val resistance: List<ExerciseInfo> by lazy {
        val list = mutableListOf<ExerciseInfo>()
        list.addChest(); list.addBack(); list.addShoulders(); list.addBiceps(); list.addTriceps(); list.addForearms()
        list.addQuads(); list.addHamstrings(); list.addGlutes(); list.addCalves(); list.addCore()
        list.addFullBody(); list.addCalisthenics()
        list
    }
    val activities: List<ExerciseInfo> by lazy { buildActivities() }
    val all: List<ExerciseInfo> by lazy { resistance + activities }

    private val byName: Map<String, ExerciseInfo> by lazy {
        val m = HashMap<String, ExerciseInfo>()
        all.forEach { e -> m.putIfAbsent(e.name.lowercase(), e) }
        all.forEach { e -> e.aliases.forEach { a -> m.putIfAbsent(a.lowercase(), e) } }
        m
    }

    /** Finds an entry by exact name or alias (case-insensitive). */
    fun find(name: String, custom: List<ExerciseInfo> = emptyList()): ExerciseInfo? =
        byName[name.trim().lowercase()] ?: custom.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }

    val activityGroups: List<String> by lazy { activities.map { it.category }.distinct() }
    val equipmentTypes: List<String> by lazy { resistance.map { it.equipment }.distinct().sorted() }

    fun search(
        query: String = "",
        group: String? = null,
        equipment: String? = null,
        kind: String? = null,
        custom: List<ExerciseInfo> = emptyList()
    ): List<ExerciseInfo> = (all + custom).filter { e ->
        (kind == null || e.kind == kind) &&
            (group == null || group in e.groups || e.category == group) &&
            (equipment == null || e.equipment == equipment) &&
            e.matches(query)
    }
}

/** Converts a user's saved custom template (older format) into a library entry. */
fun TrainingTemplate.toExerciseInfo(): ExerciseInfo = ExerciseInfo(
    name = name,
    kind = kind,
    category = category,
    groups = listOf(category, "Custom").distinct(),
    equipment = equipment ?: Equipment.NONE,
    mechanics = if (kind == "strength") "Compound" else "",
    weighted = kind == "strength" && (equipment ?: Equipment.NONE) !in Equipment.unloaded,
    instructions = "Custom entry created by you.",
    intensities = if (kind == "cardio") listOf(IntensityLevel("Your estimate", met, "custom MET")) else emptyList(),
    custom = true
)
