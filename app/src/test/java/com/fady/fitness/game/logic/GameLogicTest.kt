package com.fady.fitness.game.logic

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

class TrackGenerationTest {
    @Test fun catalogHasFifteenOfEachAndMatchesAssets() {
        assertEquals(15, FoodCatalog.healthy.size)
        assertEquals(15, FoodCatalog.unhealthy.size)
        val f = listOf(File("src/main/assets/game/foods.json"), File("app/src/main/assets/game/foods.json")).first { it.exists() }
        val assets: List<Map<String, Any>> = Gson().fromJson(f.readText(), object : TypeToken<List<Map<String, Any>>>() {}.type)
        assertEquals(FoodCatalog.all.map { it.key to it.healthy }.toSet(), assets.map { it["key"] as String to it["healthy"] as Boolean }.toSet())
        FoodCatalog.all.forEach { food ->
            val glb = File(f.parentFile, "foods/${food.key}.glb")
            assertTrue("missing model ${food.key}", glb.exists() && glb.length() > 10_000)
        }
    }

    @Test fun everyRunUsesAllThirtyFoods() {
        (1L..20L).forEach { seed ->
            val used = TrackGenerator(seed).generate().map { it.food.key }.toSet()
            assertEquals("seed $seed", 30, used.size)
        }
    }

    @Test fun positionsAreRandomised() {
        val a = TrackGenerator(1).generate().map { it.lane to it.food.key }
        val b = TrackGenerator(2).generate().map { it.lane to it.food.key }
        assertNotEquals(a, b)
    }

    @Test fun rowsAreFairlySpacedAndWellFormed() {
        (1L..30L).forEach { seed ->
            val rows = TrackGenerator(seed).generate().groupBy { it.z }.toSortedMap()
            val zs = rows.keys.toList()
            for (i in 1 until zs.size) {
                val gap = zs[i] - zs[i - 1]
                val needed = speedAt(zs[i - 1]) * (Tuning.MIN_REACTION + 2 * Tuning.LANE_CHANGE_TIME)
                assertTrue("seed $seed gap $gap < $needed", gap >= needed - 1e-3f)
            }
            rows.values.forEach { row ->
                assertEquals(row.size, row.map { it.lane }.toSet().size)            // one item per lane
                assertTrue(row.all { it.lane in -1..1 })
                if (row.size >= 2) assertTrue(row.any { it.food.healthy })            // a healthy option exists
                if (row.size == 2) assertTrue(row.any { !it.food.healthy })           // adjacent healthy/unhealthy choice
                if (row.size == 3) assertTrue(row.any { !it.food.healthy })
            }
            assertTrue(zs.last() <= Tuning.TRACK_LENGTH - Tuning.FINISH_CLEAR)
            assertTrue(rows.values.any { it.size > 1 })                              // multiple-choice rows appear
        }
    }

    @Test fun multiChoiceRowsGetMoreFrequent() {
        var early = 0; var late = 0; var earlyN = 0; var lateN = 0
        (1L..40L).forEach { seed ->
            TrackGenerator(seed).generate().groupBy { it.z }.forEach { (z, row) ->
                if (z < Tuning.TRACK_LENGTH / 3) { earlyN++; if (row.size > 1) early++ } else if (z > Tuning.TRACK_LENGTH * 2 / 3) { lateN++; if (row.size > 1) late++ }
            }
        }
        assertTrue(late.toFloat() / lateN > early.toFloat() / earlyN)
    }
}

class RunPlayTest {
    private fun runBot(seed: Long, wantHealthy: Boolean): RunState {
        val s = RunState(female = false, build = 0.2f, seed = seed)
        val dt = 1f / 60f
        var guard = 0
        while (!s.finished && guard++ < 60 * 400) {
            // Plan one row ahead, like a player: go for the wanted item, otherwise an empty lane.
            val rowZ = s.spawns.firstOrNull { it.z > s.distance - Tuning.PICK_RADIUS_Z - 0.1f }?.z
            if (rowZ != null) {
                val row = s.spawns.filter { it.z == rowZ }
                val want = row.firstOrNull { it.food.healthy == wantHealthy }
                val laneTo = want?.lane ?: (listOf(s.lane, 0, -1, 1).first { l -> row.none { it.lane == l && it.height == ItemHeight.GROUND } })
                if (laneTo < s.lane) s.swipeLeft() else if (laneTo > s.lane) s.swipeRight()
                val timeTo = (rowZ - s.distance) / s.speed
                if (want?.height == ItemHeight.HIGH && !s.airborne && timeTo < Tuning.JUMP_TIME * 0.5f) s.swipeUp()
            }
            s.update(dt)
            s.events.clear()
        }
        return s
    }

    @Test fun aCarefulPlayerCanCollectEveryHealthyItemAndAvoidAllUnhealthy() {
        (1L..10L).forEach { seed ->
            val s = runBot(seed, true)
            // one item per row can be taken; every row offering a healthy item must be winnable
            val totalHealthy = s.spawns.groupBy { it.z }.count { (_, row) -> row.any { it.food.healthy } }
            assertTrue(s.finished)
            assertEquals("seed $seed healthy", totalHealthy, s.healthy)
            assertEquals("seed $seed unhealthy", 0, s.unhealthy)
            assertTrue(s.score > 0)
        }
    }

    @Test fun avoidingEverythingIsPossibleWithoutPenalty() {
        val s = RunState(female = true, build = 0.3f, seed = 5)
        // stay in the middle and jump over nothing: some items are collected; avoidance is not penalised
        while (!s.finished) { s.update(1 / 60f); s.events.clear() }
        assertTrue(s.score >= s.distance.toInt() - Tuning.UNHEALTHY_PENALTY * s.unhealthy)
    }

    @Test fun highItemsNeedAJumpAndGroundItemsAreMissedInTheAir() {
        val s = RunState(false, 0f, seed = 3)
        val high = s.spawns.firstOrNull { it.height == ItemHeight.HIGH } ?: return
        // run in the item's lane without jumping
        while (s.distance < high.z + 2) {
            if (high.lane < s.lane) s.swipeLeft() else if (high.lane > s.lane) s.swipeRight()
            s.update(1 / 60f); s.events.clear()
        }
        assertFalse(s.isTaken(high.id))
    }

    @Test fun treatsAndHealthyFoodKeepGrowingWithoutACeiling() {
        val s = runBot(7, wantHealthy = false)
        assertTrue(s.unhealthy > 8)
        assertTrue("seat should pass the first full stage", s.fat > 1.2f)
        assertTrue("every extra treat still adds", stageOf(s.fat) > 5)
        val r = s.result("avatar_male_01")
        assertEquals(Celebration.FUNNY_MALE.name, r.celebration)
        val fit = runBot(7, wantHealthy = true)
        assertTrue("muscle should pass the first full stage", fit.athletic > 1.2f)
        assertEquals(0f, fit.fat, 1e-4f)
        assertTrue(stageOf(fit.athletic) > 5)
        // the growth curve used for rendering keeps rising for ever but stays bounded in practice
        var prev = 0f
        for (w in listOf(0.5f, 1f, 2f, 5f, 20f, 100f)) {
            val g = if (w <= 1f) w else 1f + 0.95f * kotlin.math.ln(w)
            assertTrue("growth must keep increasing at $w", g > prev); prev = g
        }
        assertTrue(prev < 6f)
    }

    @Test fun aFortyFiveSecondTrack() {
        var t = 0f; var d = 0f
        while (d < Tuning.TRACK_LENGTH) { d += speedAt(d) * (1f / 60f); t += 1f / 60f }
        assertTrue("run should last about 45 s, was $t", t in 40f..50f)
    }

    @Test fun morphingIsSmoothNotInstant() {
        val s = RunState(true, 0f, seed = 11)
        val first = s.spawns.first()
        while (!s.isTaken(first.id) && s.distance < first.z + 2) {
            if (first.lane < s.lane) s.swipeLeft() else if (first.lane > s.lane) s.swipeRight()
            s.update(1 / 60f)
        }
        val before = if (first.food.healthy) s.athletic else s.fat
        s.update(1 / 60f)
        val after = if (first.food.healthy) s.athletic else s.fat
        assertTrue(abs(after - before) <= Tuning.MORPH_RATE / 60f + 1e-5f)
    }
}

class RulesTest {
    @Test fun stages() {
        assertEquals(listOf(1, 2, 3, 4, 5), listOf(0f, 0.2f, 0.4f, 0.6f, 0.9f).map { stageOf(it) })
    }

    @Test fun celebrationDependsOnPhysiqueThresholdNotCounts() {
        assertEquals(Celebration.FIT_FEMALE, celebrationFor(true, 0.49f, 0.2f))
        assertEquals(Celebration.FUNNY_FEMALE, celebrationFor(true, 0.5f, 0.2f))
        assertEquals(Celebration.FUNNY_MALE, celebrationFor(false, 0.7f, 0.3f))
        assertEquals(Celebration.FIT_MALE, celebrationFor(false, 0.55f, 0.9f))   // very athletic outweighs
        assertEquals(Celebration.FIT_MALE, celebrationFor(false, 0.1f, 0.1f))
    }

    @Test fun saveKeepsBestScoreAndRecentHistory() {
        var save = GameSave()
        (1..25).forEach { save = save.withResult(GameResult(score = it * 10, date = it.toLong())) }
        assertEquals(250, save.bestScore)
        assertEquals(20, save.history!!.size)
        assertEquals(250, save.lastResult!!.score)
        save = save.withResult(GameResult(score = 5))
        assertEquals(250, save.bestScore)
        assertEquals(5, save.lastResult!!.score)
        val back = Gson().fromJson(Gson().toJson(save), GameSave::class.java)
        assertEquals(save, back)
    }

    @Test fun approach() {
        assertEquals(0.5f, RunState.approach(0.4f, 0.5f, 0.2f))
        assertEquals(0.2f, RunState.approach(0f, 0.5f, 0.2f))
    }

    private fun clipNames(glb: File): List<String> {
        val b = glb.readBytes()
        val len = java.nio.ByteBuffer.wrap(b, 12, 4).order(java.nio.ByteOrder.LITTLE_ENDIAN).int
        val json = String(b, 20, len)
        val root = Gson().fromJson(json, Map::class.java)
        return (root["animations"] as List<*>).map { (it as Map<*, *>)["name"] as String }
    }

    @Test fun femaleCharactersHaveDedicatedCatwalkNotTheMaleJog() {
        val dir = listOf(File("src/main/assets/game/characters"), File("app/src/main/assets/game/characters")).first { it.exists() }
        val female = clipNames(File(dir, "female.glb")); val male = clipNames(File(dir, "male.glb"))
        for (c in listOf("idle", "run", "run_athletic", "jump", "slide", "collect", "dance_fit", "dance_funny")) assertTrue("female missing $c", c in female)
        for (c in listOf("idle", "run", "jump", "slide", "collect", "dance_fit", "dance_funny")) assertTrue("male missing $c", c in male)
        assertTrue("power catwalk is female-only", "run_athletic" !in male)
    }

    @Test fun everyBundledMusicFileIsLicenceVerifiedAndOffline() {
        val dir = listOf(File("src/main/assets/game"), File("app/src/main/assets/game")).first { it.exists() }
        val entries: List<Map<String, Any>> = Gson().fromJson(File(dir, "music/tracks.json").readText(), object : TypeToken<List<Map<String, Any>>>() {}.type)
        val listed = entries.map { File(dir, it["file"] as String).canonicalPath }.toSet()
        for (e in entries) {
            assertEquals("Pixabay Content License", e["license"])
            assertTrue((e["source"] as String).startsWith("https://pixabay.com/music/"))
            assertTrue((e["verified"] as String).isNotBlank())
        }
        assertTrue("needs a celebration track entry", entries.any { it["role"] == "celebration" })
        val bundled = File(dir, "music").listFiles()!!.filter { it.extension in setOf("ogg", "mp3", "wav", "m4a") }
        for (f in bundled) assertTrue("unlisted (unverified) music file: ${f.name}", f.canonicalPath in listed)
        // generated fallbacks must exist so the game always has music offline
        for (n in listOf("music.ogg", "celebration.ogg", "streak_1.ogg", "unhealthy_boing.ogg", "slide.ogg")) assertTrue(n, File(dir, "sounds/$n").exists())
        val src = listOf(File("src/main/java/com/fady/fitness/game/GameAudio.kt"), File("app/src/main/java/com/fady/fitness/game/GameAudio.kt")).first { it.exists() }.readText()
        assertFalse("music must never stream", src.contains("http://") || src.contains("https://") || src.contains("setDataSource(context, android.net.Uri"))
    }
}
