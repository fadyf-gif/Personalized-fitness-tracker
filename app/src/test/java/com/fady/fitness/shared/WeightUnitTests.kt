package com.fady.fitness.shared

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** kg / lbs support: kilograms are the only stored and calculated unit. */
class WeightUnitTests {
    private val gson = Gson()

    // 1. kg → lbs
    @Test fun kgToLbs() {
        assertEquals("154.32", weightNumber(70.0, WeightUnit.LB, 2))
        assertEquals("220.46", weightNumber(100.0, WeightUnit.LB, 2))
        assertEquals(2.2046226218, fromKg(1.0, WeightUnit.LB), 0.0)
        assertEquals("154.3 lbs", formatWeight(70.0, WeightUnit.LB))
        assertEquals("70 kg", formatWeight(70.0, WeightUnit.KG))
    }

    // 2. lbs → kg
    @Test fun lbsToKg() {
        assertEquals(0.45359237, toKg(1.0, WeightUnit.LB), 0.0)
        assertEquals(20.41165665, toKg(45.0, WeightUnit.LB), 1e-12)
        assertEquals("20.41", weightNumber(toKg(45.0, WeightUnit.LB), WeightUnit.KG, 2))
        assertEquals(45.0, toKg(45.0, WeightUnit.KG), 0.0)
    }

    // 3. Round trip
    @Test fun roundTripAccuracy() {
        listOf(0.5, 2.5, 20.0, 45.0, 61.234, 100.0, 142.857, 300.0).forEach { v ->
            assertEquals(v, fromKg(toKg(v, WeightUnit.LB), WeightUnit.LB), 1e-6)
            assertEquals(v, toKg(fromKg(v, WeightUnit.LB), WeightUnit.LB), 1e-6)
        }
        // Display text → reopen → kg returns the same stored value
        listOf(20.41165665, 102.0582, 70.0).forEach { kg ->
            WeightUnit.entries.forEach { u -> assertEquals(kg, WeightInput.reopen(kg, u).toKgOrNull()!!, 0.0) }
        }
    }

    private fun benchLog(loadKg: Double) = WorkoutLog(
        profileId = "p", activity = "Barbell Bench Press", category = "Chest", minutes = 0, calories = 0,
        loadKg = loadKg, sets = 3, reps = 24, repsPerSet = listOf(8, 8, 8)
    )

    // 4–6. Save in lbs, reopen in kg, reopen in lbs
    @Test fun workoutEnteredInLbsReopensInEitherUnit() {
        val entered = WeightInput("225", WeightUnit.LB)
        val log = benchLog(entered.toKgOrNull()!!)
        assertEquals(102.05828325, log.loadKg, 1e-9)               // stored in kg

        val inKg = WeightInput.reopen(log.loadKg, WeightUnit.KG)
        assertEquals("102.06", inKg.text)
        assertEquals(log.loadKg, inKg.toKgOrNull()!!, 0.0)          // untouched → exact original kept

        val inLb = WeightInput.reopen(log.loadKg, WeightUnit.LB)
        assertEquals("225", inLb.text)
        assertEquals(log.loadKg, inLb.toKgOrNull()!!, 0.0)

        // Editing the reopened value is converted from the unit shown
        assertEquals(toKg(230.0, WeightUnit.LB), inLb.copy(text = "230").toKgOrNull()!!, 1e-12)
        // Changing the selector re-labels the typed number rather than converting it
        assertEquals(100.0, WeightInput("100", WeightUnit.LB).withUnit(WeightUnit.KG).toKgOrNull()!!, 0.0)
    }

    @Test fun invalidInputRejected() {
        assertNull(WeightInput("", WeightUnit.LB).toKgOrNull())
        assertNull(WeightInput("abc", WeightUnit.KG).toKgOrNull())
        assertNull(WeightInput("-5", WeightUnit.KG).toKgOrNull())
        assertEquals("11–772 lbs", weightRangeMessage(5.0, 350.0, WeightUnit.LB))
    }

    // 7. Switching the display preference changes no stored value
    @Test fun switchingPreferenceDoesNotChangeStoredValues() {
        val profile = FitnessProfile(name = "A", age = 40, sex = "Male", heightCm = 180.0, weightKg = 88.4,
            goalWeightKg = 80.0, weightHistory = listOf(WeightEntry(1L, 90.0), WeightEntry(2L, 88.4)))
        val log = benchLog(toKg(185.0, WeightUnit.LB))
        val before = gson.toJson(profile) + gson.toJson(log)
        WeightUnit.entries.forEach { u ->
            formatWeight(profile.weightKg, u); formatWeight(profile.goalWeightKg!!, u); formatWeight(log.loadKg, u)
            profile.weightHistory.forEach { formatWeight(it.weightKg, u) }
            WeightInput.reopen(log.loadKg, u)
        }
        assertEquals(before, gson.toJson(profile) + gson.toJson(log))
    }

    // 8 & 10. Existing records written by earlier versions load unchanged
    @Test fun legacyRecordsRemainCompatible() {
        val legacyLogs = """[{"id":"x1","profileId":"p","activity":"Barbell Bench Press","category":"Chest","date":1700000000000,
            "minutes":0,"calories":0,"loadKg":60.0,"sets":3,"reps":30,"distanceKm":0.0,"skips":0,"notes":"","repsPerSet":[10,10,10]}]"""
        val logs: List<WorkoutLog> = gson.fromJson(legacyLogs, object : TypeToken<List<WorkoutLog>>() {}.type)
        assertEquals(60.0, logs[0].loadKg, 0.0)
        assertEquals("60 kg", formatWeight(logs[0].loadKg, WeightUnit.KG))
        assertEquals("132.3 lbs", formatWeight(logs[0].loadKg, WeightUnit.LB))
        assertEquals(gson.toJson(logs), gson.toJson(gson.fromJson<List<WorkoutLog>>(gson.toJson(logs), object : TypeToken<List<WorkoutLog>>() {}.type)))

        val legacyProfile = """{"id":"p","name":"Old","age":35,"sex":"Female","heightCm":165.0,"weightKg":70.5,
            "bodyType":"Not specified","photos":[],"weightHistory":[{"date":1,"weightKg":72.0}],"avatarId":"female_runner"}"""
        val p = gson.fromJson(legacyProfile, FitnessProfile::class.java)
        assertEquals(70.5, p.weightKg, 0.0)
        assertEquals(72.0, p.weightHistory[0].weightKg, 0.0)
        assertNull(p.goalWeightKg)
        assertEquals(WeightUnit.KG, WeightUnit.of(p.weightUnit))          // no preference saved → kg
        assertEquals(WeightUnit.LB, WeightUnit.of("lb"))                   // earlier "lb" profile setting honoured
        assertEquals(WeightUnit.LB, WeightUnit.of("lbs"))
    }

    // 9. Calculations identical whatever the display unit
    @Test fun calculationsIgnoreDisplayUnit() {
        val bmr = mifflinStJeor(40, "Male", 90.0, 180.0)!!
        val kgPlan = buildGoalPlan(2600, bmr, "Male", 90.0, 80.0, 0.5, WeightUnit.KG)
        val lbPlan = buildGoalPlan(2600, bmr, "Male", 90.0, 80.0, 0.5, WeightUnit.LB)
        assertEquals(kgPlan.copy(notes = emptyList()), lbPlan.copy(notes = emptyList()))

        // A lift entered as 225 lbs gives the same analytics as the same kg value entered in kg
        val fromLb = benchLog(WeightInput("225", WeightUnit.LB).toKgOrNull()!!)
        val fromKgEntry = benchLog(WeightInput("102.05828325", WeightUnit.KG).toKgOrNull()!!)
        assertEquals(volumeKg(fromLb), volumeKg(fromKgEntry), 1e-9)
        assertEquals(epley1Rm(fromLb.loadKg, 8)!!, epley1Rm(fromKgEntry.loadKg, 8)!!, 1e-9)

        // Body weight entered in lbs drives calorie estimates exactly as its kg equivalent
        val kgFromLb = WeightInput("198.4", WeightUnit.LB).toKgOrNull()!!
        assertEquals(estimateFromMet(6.0, kgFromLb, 30.0), estimateFromMet(6.0, 198.4 * KG_PER_LB, 30.0))

        val days = (94L..100L).associateWith { DaySummary(it, 1900, 3, CalorieRange.ZERO, CalorieRange.ZERO, 0.0, 1, 0.0, 0.0, 0, 0) }
        fun fb(u: WeightUnit) = evaluateProgress(FeedbackInputs(100, true, 500, 1900, 1500, 90.0, days, 2400,
            EnergyMethod.BASELINE_PLUS_EXERCISE, listOf(80L to 91.5, 90L to 90.8, 100L to 90.0), emptyList(), 0, 0, u))
        assertEquals(fb(WeightUnit.KG).status, fb(WeightUnit.LB).status)
        assertTrue(fb(WeightUnit.LB).details.any { it.contains("lbs per week") })
        assertTrue(fb(WeightUnit.KG).details.any { it.contains("kg per week") })
    }
}
