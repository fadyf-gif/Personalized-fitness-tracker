package com.fady.fitness.shared

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class SessionTests {
    private val utc = ZoneId.of("UTC")
    private val start = 1_750_000_000_000L

    @Test fun starterRoutinesUseLibraryExercises() {
        starterRoutines.forEach { r ->
            assertNull(validateRoutine(r))
            r.items.forEach { assertNotNull(it.name, ExerciseLibrary.find(it.name)) }
        }
    }

    @Test fun finishedSessionStoresPerSetKgAndRealTime() {
        val draft = SessionDraft("p", start, "Test", exercises = listOf(
            ExerciseDraft(name = "Barbell Bench Press", unit = "lbs", sets = listOf(
                SetDraft("135", "10"), SetDraft("155", "8"), SetDraft("175", "5", done = true), SetDraft("", "")  // empty set ignored
            )),
            ExerciseDraft(name = "Plank", sets = listOf(SetDraft("", "45"), SetDraft("", "45")))
        ))
        val r = finishSession(draft, start + 40 * 60_000L, 80.0, zone = utc)
        assertTrue(r.errors.toString(), r.errors.isEmpty())
        assertEquals(2, r.logs.size)
        val bench = r.logs[0]
        assertEquals(3, bench.sets)
        assertEquals(listOf(10, 8, 5), bench.repsPerSet)
        assertEquals(listOf(135.0, 155.0, 175.0).map { it * KG_PER_LB }, bench.loadsPerSetKg)
        assertEquals(175.0 * KG_PER_LB, bench.loadKg, 1e-12)
        assertEquals(24, bench.minutes)            // 40 min × 3 of 5 sets
        assertEquals(16, r.logs[1].minutes)
        assertEquals(0.0, r.logs[1].loadKg, 0.0)   // bodyweight hold
        assertNull(r.logs[1].loadsPerSetKg)
        assertNotNull(bench.caloriesLow)
    }

    @Test fun weightedExerciseNeedsWeights() {
        val draft = SessionDraft("p", start, exercises = listOf(ExerciseDraft(name = "Barbell Bench Press", sets = listOf(SetDraft("", "8")))))
        val r = finishSession(draft, start + 600_000, 80.0, zone = utc)
        assertTrue(r.logs.isEmpty())
        assertTrue(r.errors.single().contains("weight"))
    }

    @Test fun emptySessionIsRejected() {
        val r = finishSession(SessionDraft("p", start), start + 60_000, 80.0, zone = utc)
        assertTrue(r.logs.isEmpty() && r.errors.isNotEmpty())
    }

    @Test fun shortSessionFallsBackToSetBasedTime() {
        val draft = SessionDraft("p", start, exercises = listOf(ExerciseDraft(name = "Goblet Squat", sets = listOf(SetDraft("20", "10")))))
        assertEquals(0, finishSession(draft, start + 20_000, 80.0, zone = utc).logs.single().minutes)
    }

    @Test fun perSetVolumeAndE1rm() {
        val log = WorkoutLog(profileId = "p", activity = "Barbell Back Squat", category = "Quadriceps", minutes = 0, calories = 0,
            loadKg = 100.0, sets = 3, reps = 23, repsPerSet = listOf(10, 8, 5), loadsPerSetKg = listOf(80.0, 90.0, 100.0))
        assertEquals(80.0 * 10 + 90.0 * 8 + 100.0 * 5, volumeKg(log), 1e-9)
        assertEquals(maxOf(epley1Rm(80.0, 10)!!, epley1Rm(90.0, 8)!!, epley1Rm(100.0, 5)!!), bestE1rm(log)!!, 1e-9)
        // Older single-load logs are unchanged
        val legacy = log.copy(loadsPerSetKg = null, loadKg = 60.0)
        assertEquals(60.0 * 23, volumeKg(legacy), 1e-9)
        assertEquals(epley1Rm(60.0, 10)!!, bestE1rm(legacy)!!, 1e-9)
    }

    @Test fun routinePrefillsFromHistoryInDisplayUnit() {
        val history = listOf(WorkoutLog(profileId = "p", activity = "Barbell Bench Press", category = "Chest", date = start, minutes = 0,
            calories = 0, loadKg = 100.0, sets = 2, reps = 16, repsPerSet = listOf(8, 8), loadsPerSetKg = listOf(95.0, 100.0)))
        val routine = Routine(name = "R", items = listOf(RoutineItem("Bench press", 3, 6, weightKg = 50.0), RoutineItem("Goblet Squat", 2, 12, weightKg = 20.0)))
        val s = sessionFromRoutine(routine, "p", history, WeightUnit.LB, now = start)
        val bench = s.exercises[0]
        assertEquals("Barbell Bench Press", bench.name)                // alias resolved
        assertEquals(listOf(95.0, 100.0, 100.0), bench.sets.map { setKg(it, WeightUnit.LB) })  // exact kg kept
        assertEquals(weightEditText(95.0, WeightUnit.LB), bench.sets[0].weight)
        assertEquals("6", bench.sets[0].reps)
        assertEquals(20.0, setKg(s.exercises[1].sets[0], WeightUnit.LB)!!, 1e-12)  // no history → routine weight
    }

    @Test fun routineFromSessionRoundTrip() {
        val draft = SessionDraft("p", start, exercises = listOf(ExerciseDraft(name = "Lat Pulldown", unit = "lbs", restSeconds = 75,
            sets = listOf(SetDraft("100", "10"), SetDraft("100", "10"), SetDraft("110", "8")))))
        val r = routineFromSession("Pull day", draft)
        assertNull(validateRoutine(r))
        assertEquals(RoutineItem("Lat Pulldown", 3, 10, 100 * KG_PER_LB, 75), r.items.single())
    }
}

class BackupTests {
    private val gson = Gson()
    private fun data() = AppData(
        listOf(FitnessProfile(id = "p1", name = "Me", weightKg = 80.0)),
        listOf(WorkoutLog(id = "w1", profileId = "p1", activity = "Plank", category = "Core", minutes = 0, calories = 0, sets = 3, reps = 90)),
        listOf(TrainingTemplate("Garage Drag", "Full body", 6.0, "cardio")),
        listOf(FoodEntry(id = "f1", profileId = "p1", epochDay = 1, meal = Meal.LUNCH, name = "Soup", calorieValue = 200.0)),
        listOf(SavedFood(name = "Oats", calorieValue = 150.0)),
        listOf(SavedMeal(name = "Breakfast A")),
        starterRoutines
    )

    @Test fun jsonRoundTripIsLossless() {
        val b = data().toBackup(5L, WeightUnit.LB, "1.2.0")
        val back = gson.fromJson(gson.toJson(b), BackupBundle::class.java)
        assertNull(validateBackup(back))
        assertEquals(gson.toJson(b), gson.toJson(back))
        assertEquals("LB", back.weightUnit)
        assertEquals(1, back.summary().workouts)
    }

    @Test fun rejectsForeignOrNewerFiles() {
        assertNotNull(validateBackup(gson.fromJson("""{"hello":"world"}""", BackupBundle::class.java)))
        assertNotNull(validateBackup(data().toBackup(1, WeightUnit.KG, "x").copy(version = 99)))
        assertNotNull(validateBackup(null))
    }

    @Test fun mergeKeepsDeviceRecordsAndAddsNewOnes() {
        val device = data()
        val incoming = data().copy(
            workouts = listOf(device.workouts[0].copy(reps = 999), WorkoutLog(id = "w2", profileId = "p1", activity = "Yoga", category = "Mobility", minutes = 30, calories = 0)),
            foods = emptyList()
        ).toBackup(9, WeightUnit.KG, "x")
        val merged = device.mergedWith(incoming)
        assertEquals(2, merged.workouts.size)
        assertEquals(90, merged.workouts.first { it.id == "w1" }.reps)   // device copy kept
        assertEquals(1, merged.foods.size)
        assertEquals(starterRoutines.size, merged.routines.size)          // same ids not duplicated
    }

    @Test fun replaceUsesBackupContents() {
        val b = data().copy(foods = emptyList()).toBackup(1, WeightUnit.KG, "x")
        assertTrue(b.toAppData().foods.isEmpty())
    }
}
