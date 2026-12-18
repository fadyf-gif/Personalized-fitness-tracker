package com.fady.fitness.game.logic

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/*
 * Journey to Fitness — pure game rules (no Android / rendering), unit tested on the JVM.
 * The renderer reads RunState every frame and drains RunState.events for effects and sounds.
 * Nothing here touches the fitness tracker's real data.
 */

data class FoodDef(val key: String, val label: String, val healthy: Boolean)

/** Mirrors assets/game/foods.json (a unit test checks they match). */
object FoodCatalog {
    val healthy = listOf(
        "apple" to "Apple", "banana" to "Banana", "orange" to "Orange", "avocado" to "Avocado", "broccoli" to "Broccoli",
        "carrots" to "Carrots", "strawberries" to "Strawberries", "blueberries" to "Blueberries", "watermelon" to "Watermelon",
        "eggs" to "Eggs", "chicken_breast" to "Grilled chicken", "salmon" to "Salmon", "almonds" to "Almonds",
        "greek_yogurt" to "Greek yogurt", "sweet_potato" to "Sweet potato"
    ).map { FoodDef(it.first, it.second, true) }
    val unhealthy = listOf(
        "hamburger" to "Hamburger", "cheeseburger" to "Cheeseburger", "pizza" to "Pizza slice", "fries" to "French fries",
        "donut" to "Donut", "chocolate_bar" to "Chocolate bar", "ice_cream" to "Ice cream", "cupcake" to "Cupcake",
        "hot_dog" to "Hot dog", "fried_chicken" to "Fried chicken", "potato_chips" to "Potato chips", "candy" to "Candy",
        "milkshake" to "Milkshake", "cookies" to "Cookies", "soda" to "Sugary soda"
    ).map { FoodDef(it.first, it.second, false) }
    val all = healthy + unhealthy
}

object Tuning {
    const val LANE_WIDTH = 2.2f
    const val TRACK_LENGTH = 258f      // ~45 seconds at the speeds below
    const val START_SPEED = 4.8f         // m/s — matched to the stride of the foot-planted run cycle
    const val END_SPEED = 6.8f
    const val LANE_CHANGE_TIME = 0.18f   // s to move one lane
    const val JUMP_TIME = 0.7f
    const val JUMP_HEIGHT = 1.7f
    const val SLIDE_TIME = 0.8f
    const val MIN_REACTION = 0.85f       // s between choice rows at least
    const val HIGH_ITEM_Y = 2.0f
    const val GROUND_ITEM_Y = 0.9f
    const val PICK_RADIUS_Z = 0.9f
    const val PICK_RADIUS_X = 1.0f
    const val FIRST_ITEM_Z = 20f
    const val FINISH_CLEAR = 24f         // no food in the last metres before the finish line

    // Scoring
    const val HEALTHY_POINTS = 100
    const val STREAK_BONUS_STEP = 25
    const val STREAK_BONUS_CAP = 200
    const val COMBO_EVERY = 5
    const val COMBO_BONUS = 250
    const val UNHEALTHY_PENALTY = 40
    const val CLEAN_RUN_BONUS = 1000
    const val CLEAN_RUN_MIN_HEALTHY = 8

    // Physique
    const val ATHLETIC_PER_HEALTHY = 0.17f
    const val ATHLETIC_LOSS_PER_UNHEALTHY = 0.07f
    const val FAT_PER_UNHEALTHY = 0.19f
    const val FAT_LOSS_PER_HEALTHY = 0.05f
    const val MORPH_RATE = 2.4f          // blend units per second (smooth, visible within ~0.5 s)
    const val FUNNY_DANCE_THRESHOLD = 0.5f
}

enum class ItemHeight { GROUND, HIGH }

data class Spawn(val id: Int, val food: FoodDef, val lane: Int, val z: Float, val height: ItemHeight)

fun speedAt(distance: Float, length: Float = Tuning.TRACK_LENGTH): Float =
    Tuning.START_SPEED + (Tuning.END_SPEED - Tuning.START_SPEED) * (distance / length).coerceIn(0f, 1f)

/**
 * Fair, seeded track generation.
 * - Every food is used: items are drawn from a shuffled bag of all 30, refilled when empty.
 * - Rows are spaced by at least MIN_REACTION seconds at the speed the player will have there, plus
 *   extra time for lane changes the row could demand, so every item is reachable.
 * - Later in the run, multi-lane choices become more frequent.
 */
class TrackGenerator(private val seed: Long, private val length: Float = Tuning.TRACK_LENGTH) {
    fun generate(): List<Spawn> {
        val rnd = Random(seed)
        val bag = ArrayDeque<FoodDef>()
        fun draw(healthy: Boolean? = null): FoodDef {
            if (bag.isEmpty()) bag.addAll(FoodCatalog.all.shuffled(rnd))
            if (healthy == null) return bag.removeFirst()
            val i = bag.indexOfFirst { it.healthy == healthy }
            if (i < 0) { bag.addAll(FoodCatalog.all.filter { it.healthy == healthy }.shuffled(rnd)); return draw(healthy) }
            return bag.removeAt(i)
        }
        val out = mutableListOf<Spawn>()
        var z = Tuning.FIRST_ITEM_Z
        var id = 0
        var prevLanes = listOf(0)
        while (z < length - Tuning.FINISH_CLEAR) {
            val progress = z / length
            val pMulti = 0.52f + 0.34f * progress   // denser rows: a 45 s run still shows all 30 foods
            val r = rnd.nextFloat()
            val lanes: List<Pair<Int, FoodDef>>
            var height = ItemHeight.GROUND
            when {
                r < pMulti * 0.45f -> { // three lanes: one healthy, one unhealthy, third random
                    val order = listOf(-1, 0, 1).shuffled(rnd)
                    lanes = listOf(order[0] to draw(true), order[1] to draw(false), order[2] to draw(rnd.nextFloat() < 0.35f)).sortedBy { it.first }
                }
                r < pMulti -> { // adjacent healthy / unhealthy pair
                    val a = rnd.nextInt(2) - 1 // -1 or 0
                    val healthyLeft = rnd.nextBoolean()
                    lanes = listOf(a to draw(healthyLeft), (a + 1) to draw(!healthyLeft))
                }
                else -> {
                    val f = draw()
                    lanes = listOf((rnd.nextInt(3) - 1) to f)
                    if (progress > 0.15f && rnd.nextFloat() < 0.18f) height = ItemHeight.HIGH
                }
            }
            lanes.forEach { (l, f) -> out += Spawn(id++, f, l, z, height) }
            // spacing for the NEXT row: reaction + worst-case lane change from any lane of this row
            val v = speedAt(z, length)
            val laneTravel = 2 * Tuning.LANE_CHANGE_TIME
            val extra = 0.12f + rnd.nextFloat() * (0.85f - 0.35f * progress)
            val airborne = if (height == ItemHeight.HIGH) Tuning.JUMP_TIME * 0.6f else 0f
            z += v * (Tuning.MIN_REACTION + laneTravel + extra + airborne)
            prevLanes = lanes.map { it.first }
        }
        return out
    }
}

sealed class GameEvent {
    data class Collected(val food: FoodDef, val lane: Int, val streak: Int, val points: Int) : GameEvent()
    data class Combo(val streak: Int, val bonus: Int) : GameEvent()
    data class StageChanged(val athleticStage: Int, val fatStage: Int) : GameEvent()
    object Jump : GameEvent()
    object Slide : GameEvent()
    data class LaneChange(val lane: Int) : GameEvent()
    object Finished : GameEvent()
}

/** Five visible stages for each direction of change: 1 = initial … 5 = maximum. */
fun stageOf(v: Float): Int = (1 + (v.coerceAtLeast(0f) * 5f).toInt()).coerceAtLeast(1)

enum class Celebration { FIT_MALE, FIT_FEMALE, FUNNY_MALE, FUNNY_FEMALE }

/** Chosen from the final physique (morph level), not from a count of foods. */
fun celebrationFor(female: Boolean, fat: Float, athletic: Float): Celebration {
    val funny = fat >= Tuning.FUNNY_DANCE_THRESHOLD && fat >= athletic * 0.75f
    return when {
        funny && female -> Celebration.FUNNY_FEMALE
        funny -> Celebration.FUNNY_MALE
        female -> Celebration.FIT_FEMALE
        else -> Celebration.FIT_MALE
    }
}

fun physiqueLabel(athletic: Float, fat: Float, female: Boolean): String = when {
    fat >= 2.2f -> if (female) "Unstoppable cartoon curves!" else "Legendary cartoon belly!"
    fat >= 1.4f -> if (female) "Enormous cartoon curves" else "Enormous cartoon belly"
    fat >= 0.8f -> if (female) "Maximum curves (cartoon!)" else "Maximum belly (cartoon!)"
    fat >= Tuning.FUNNY_DANCE_THRESHOLD -> if (female) "Big cartoon hips" else "Big cartoon belly"
    athletic >= 2.2f -> "Superhero physique!"
    athletic >= 1.4f -> "Ripped beyond belief"
    athletic >= 0.8f -> "Peak athlete"
    athletic >= 0.55f -> "Very athletic"
    athletic >= 0.35f -> "Athletic"
    fat >= 0.15f -> "Slightly softer"
    else -> "Balanced"
}


class RunState(
    val female: Boolean,
    build: Float,
    seed: Long = System.nanoTime(),
    val length: Float = Tuning.TRACK_LENGTH
) {
    val spawns: List<Spawn> = TrackGenerator(seed, length).generate()
    private val taken = BooleanArray(spawns.size)
    private var nextIndex = 0

    var distance = 0f; private set
    var speed = Tuning.START_SPEED; private set
    var lane = 0; private set
    var laneX = 0f; private set
    var y = 0f; private set
    var jumpT = -1f; private set
    var slideT = -1f; private set
    var healthy = 0; private set
    var unhealthy = 0; private set
    var streak = 0; private set
    var bestStreak = 0; private set
    var score = 0; private set
    var finished = false; private set
    val baseBuild = build.coerceIn(0f, 1f)
    var athleticTarget = baseBuild; private set
    var fatTarget = 0f; private set
    var athletic = baseBuild; private set
    var fat = 0f; private set
    private var lastStages = stageOf(athletic) to stageOf(fat)
    val events = ArrayDeque<GameEvent>()

    val progress get() = (distance / length).coerceIn(0f, 1f)
    val airborne get() = jumpT >= 0f
    val sliding get() = slideT >= 0f
    fun isTaken(id: Int) = taken[id]

    fun swipeLeft() = moveLane(-1)
    fun swipeRight() = moveLane(1)
    private fun moveLane(d: Int) {
        if (finished) return
        val n = (lane + d).coerceIn(-1, 1)
        if (n != lane) { lane = n; events += GameEvent.LaneChange(n) }
    }
    fun swipeUp() {
        if (finished || airborne) return
        slideT = -1f; jumpT = 0f; events += GameEvent.Jump
    }
    fun swipeDown() {
        if (finished) return
        if (airborne) { jumpT = max(jumpT, Tuning.JUMP_TIME * 0.75f); return } // fast drop
        if (!sliding) { slideT = 0f; events += GameEvent.Slide }
    }

    fun update(dtIn: Float) {
        val dt = dtIn.coerceIn(0f, 0.05f)
        // body shape eases toward its target so the change is smooth but immediately noticeable
        athletic = approach(athletic, athleticTarget, Tuning.MORPH_RATE * dt)
        fat = approach(fat, fatTarget, Tuning.MORPH_RATE * dt)
        if (finished) return
        speed = speedAt(distance, length)
        distance = min(length, distance + speed * dt)
        val targetX = lane * Tuning.LANE_WIDTH
        val k = 1f - exp(-dt / (Tuning.LANE_CHANGE_TIME / 3f))
        laneX += (targetX - laneX) * k
        if (airborne) {
            jumpT += dt
            val u = jumpT / Tuning.JUMP_TIME
            y = if (u >= 1f) { jumpT = -1f; 0f } else 4f * Tuning.JUMP_HEIGHT * u * (1 - u)
        }
        if (sliding) { slideT += dt; if (slideT >= Tuning.SLIDE_TIME) slideT = -1f }
        collide()
        score = max(0, score) // never negative
        if (distance >= length) finish()
    }

    private fun collide() {
        while (nextIndex < spawns.size && spawns[nextIndex].z < distance - Tuning.PICK_RADIUS_Z) nextIndex++
        var i = nextIndex
        while (i < spawns.size && spawns[i].z <= distance + Tuning.PICK_RADIUS_Z) {
            val s = spawns[i]
            if (!taken[i] && abs(s.lane * Tuning.LANE_WIDTH - laneX) < Tuning.PICK_RADIUS_X && reachable(s)) {
                taken[i] = true
                collect(s)
            }
            i++
        }
    }

    private fun reachable(s: Spawn) = when (s.height) {
        ItemHeight.GROUND -> y < 1.2f
        ItemHeight.HIGH -> y > 1.0f
    }

    private fun collect(s: Spawn) {
        val pts: Int
        if (s.food.healthy) {
            healthy++; streak++; bestStreak = max(bestStreak, streak)
            pts = Tuning.HEALTHY_POINTS + min(Tuning.STREAK_BONUS_CAP, Tuning.STREAK_BONUS_STEP * (streak - 1))
            score += pts
            athleticTarget += Tuning.ATHLETIC_PER_HEALTHY          // muscle keeps growing with every healthy pickup
            fatTarget = max(0f, fatTarget - Tuning.FAT_LOSS_PER_HEALTHY)
            events += GameEvent.Collected(s.food, s.lane, streak, pts)
            if (streak % Tuning.COMBO_EVERY == 0) { score += Tuning.COMBO_BONUS; events += GameEvent.Combo(streak, Tuning.COMBO_BONUS) }
        } else {
            unhealthy++; streak = 0
            pts = -min(Tuning.UNHEALTHY_PENALTY, score)
            score += pts
            fatTarget += Tuning.FAT_PER_UNHEALTHY                  // and the seat/belly keeps growing with every treat
            athleticTarget = max(0f, athleticTarget - Tuning.ATHLETIC_LOSS_PER_UNHEALTHY)
            events += GameEvent.Collected(s.food, s.lane, 0, pts)
        }
        val st = stageOf(athleticTarget) to stageOf(fatTarget)
        if (st != lastStages) { lastStages = st; events += GameEvent.StageChanged(st.first, st.second) }
    }

    private fun finish() {
        if (finished) return
        finished = true
        score += distance.roundToInt()
        if (unhealthy == 0 && healthy >= Tuning.CLEAN_RUN_MIN_HEALTHY) score += Tuning.CLEAN_RUN_BONUS
        athletic = athleticTarget; fat = fatTarget
        events += GameEvent.Finished
    }

    /** Snapshot for the results screen and persistence. */
    fun result(avatar: String, now: Long = System.currentTimeMillis()) = GameResult(
        avatar = avatar, score = score, healthy = healthy, unhealthy = unhealthy, distance = distance.roundToInt(),
        athleticStage = stageOf(athleticTarget), fatStage = stageOf(fatTarget), bestStreak = bestStreak,
        physique = physiqueLabel(athleticTarget, fatTarget, female), celebration = celebrationFor(female, fatTarget, athleticTarget).name, date = now
    )

    /** Live points for distance shown in the HUD (final score adds distance at the finish). */
    val liveScore get() = score + if (finished) 0 else distance.roundToInt()

    companion object {
        fun approach(v: Float, target: Float, step: Float) = if (v < target) min(target, v + step) else max(target, v - step)
    }
}

data class GameResult(
    val avatar: String = "",
    val score: Int = 0,
    val healthy: Int = 0,
    val unhealthy: Int = 0,
    val distance: Int = 0,
    val athleticStage: Int = 1,
    val fatStage: Int = 1,
    val bestStreak: Int = 0,
    val physique: String = "",
    val celebration: String = "",
    val date: Long = 0
)

/** Saved separately from all fitness data (journey-to-fitness.json). */
data class GameSave(
    val bestScore: Int? = 0,
    val lastResult: GameResult? = null,
    val history: List<GameResult>? = emptyList(),
    val selectedAvatar: String? = null,
    val muted: Boolean? = false,
    val musicOn: Boolean? = true,
    val quality: String? = "High",
    val showControls: Boolean? = true,
    val musicVolume: Float? = 0.7f,
    val sfxVolume: Float? = 0.9f
) {
    fun withResult(r: GameResult): GameSave = copy(
        bestScore = max(bestScore ?: 0, r.score), lastResult = r, history = (listOf(r) + (history ?: emptyList())).take(20)
    )
}
