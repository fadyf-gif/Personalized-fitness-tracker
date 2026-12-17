package com.fady.fitness.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalorieEstimationTest {
    @Test fun metFormulaMatchesStandardEquation() {
        // 4.8 MET × 3.5 × 85 / 200 × 30 = 214.2 kcal central estimate
        val e = estimateFromMet(4.8, 85.0, 30.0)
        assertEquals(182, e.gross.low)
        assertEquals(246, e.gross.high)
        assertTrue(e.gross.low < 214 && 214 < e.gross.high)
    }

    @Test fun estimateIsAlwaysARange() {
        val e = estimateFromMet(7.0, 70.0, 45.0)
        assertTrue(e.gross.high > e.gross.low)
        assertTrue(e.gross.label().contains("–"))
    }

    @Test fun netExcludesRestingCalories() {
        val e = estimateFromMet(4.0, 80.0, 60.0)
        // Net subtracts 1 MET for the same duration: 1 MET × 80 kg × 1 h × 1.05 = 84 kcal
        assertEquals(84.0, (e.gross.low - e.net.low).toDouble(), 1.0)
        assertTrue(e.net.high < e.gross.high)
    }

    @Test fun heavierBodyWeightRaisesEstimate() {
        assertTrue(estimateFromMet(6.0, 100.0, 30.0).gross.mid > estimateFromMet(6.0, 60.0, 30.0).gross.mid)
    }

    @Test fun higherIntensityRaisesEstimate() {
        assertTrue(estimateFromMet(9.3, 70.0, 30.0).gross.mid > estimateFromMet(6.5, 70.0, 30.0).gross.mid)
    }

    @Test fun invalidInputsGiveZero() {
        assertEquals(CalorieRange.ZERO, estimateFromMet(5.0, 0.0, 30.0).gross)
        assertEquals(CalorieRange.ZERO, estimateFromMet(5.0, 70.0, 0.0).gross)
    }

    @Test fun acsmEquations() {
        // 5 km/h level walking: VO2 = 3.5 + 0.1 × 83.33 = 11.83 → 3.38 MET
        assertEquals(3.38, acsmWalkingMet(5.0, 0.0), 0.01)
        // 10 km/h running at 0%: VO2 = 3.5 + 0.2 × 166.7 = 36.83 → 10.52 MET
        assertEquals(10.52, acsmRunningMet(10.0, 0.0), 0.01)
        assertTrue(acsmWalkingMet(5.0, 10.0) > acsmWalkingMet(5.0, 0.0))
    }

    @Test fun treadmillUsesSpeedAndIncline() {
        val flat = resolveMet(ActivityInputs("Treadmill Walking", 30.0, 80.0, 3.8, speedKph = 5.5, inclinePercent = 0.0))!!
        val hill = resolveMet(ActivityInputs("Treadmill Walking", 30.0, 80.0, 3.8, speedKph = 5.5, inclinePercent = 8.0))!!
        assertEquals("ACSM walking equation", flat.second)
        assertTrue(hill.first > flat.first)
    }

    @Test fun outdoorRunningUsesPaceFromDistance() {
        val r = resolveMet(ActivityInputs("Outdoor Running", 60.0, 70.0, 8.5, distanceKm = 10.0))!!
        assertEquals(9.3, r.first, 0.2) // 10 km/h ≈ Compendium 12050 (9.3 MET)
    }

    @Test fun fallsBackToSelectedIntensity() {
        val r = resolveMet(ActivityInputs("Tennis", 60.0, 70.0, 8.0))!!
        assertEquals(8.0, r.first, 0.0001)
    }

    @Test fun resistanceSessionsDifferByStyleRestAndMix() {
        fun blocks(compound: Boolean, rest: Int, style: String) =
            List(5) { ResistanceBlock(compound, 3, null, rest, ResistanceEffort.MODERATE, style) }
        val isolationLongRest = estimateResistanceSession(blocks(false, 180, TrainingStyle.TRADITIONAL), 80.0)!!
        val compoundShortRest = estimateResistanceSession(blocks(true, 60, TrainingStyle.TRADITIONAL), 80.0)!!
        val circuit = estimateResistanceSession(blocks(true, 60, TrainingStyle.CIRCUIT), 80.0)!!
        val perMin = { s: ResistanceSessionEstimate -> s.estimate.gross.mid / s.minutes }
        assertTrue(perMin(compoundShortRest) > perMin(isolationLongRest))
        assertTrue(perMin(circuit) > perMin(compoundShortRest))
    }

    @Test fun resistanceDurationEstimatedFromSetsAndRest() {
        val b = ResistanceBlock(true, 4, null, 90, null, null)
        assertEquals(4 * (40 + 90) / 60.0, estimatedBlockMinutes(b), 0.001)
        assertEquals(12.0, estimatedBlockMinutes(b.copy(minutes = 12.0)), 0.001)
    }

    @Test fun resistanceRangeIsWide() {
        val s = estimateResistanceSession(listOf(ResistanceBlock(true, 4, 45.0, 120, ResistanceEffort.MODERATE, null)), 80.0)!!
        assertTrue(s.estimate.gross.high >= s.estimate.gross.low * 1.4)
    }

    @Test fun estimatesRecalculateWhenWeightChanges() {
        val day = 20_000L * 86_400_000L
        val profile = FitnessProfile(name = "T", weightKg = 90.0,
            weightHistory = listOf(WeightEntry(day - 30 * 86_400_000L, 90.0), WeightEntry(day - 86_400_000L, 80.0)))
        val log = WorkoutLog(profileId = profile.id, activity = "Tennis", category = "x", date = day, minutes = 60, calories = 0, met = 8.0)
        assertEquals(80.0, logBodyWeight(log, profile), 0.0)
        val atLogging = log.copy(bodyWeightKg = 90.0)
        assertTrue(estimateCardioLog(atLogging, profile)!!.gross.mid > estimateCardioLog(log, profile)!!.gross.mid)
    }

    @Test fun epley() {
        assertEquals(100.0, epley1Rm(100.0, 1)!!, 0.0)
        assertEquals(133.33, epley1Rm(100.0, 10)!!, 0.01)
        assertNull(epley1Rm(0.0, 5))
    }
}

class FoodCalculationTest {
    @Test fun perServing() = assertEquals(375, foodCalories(CalorieBasis.PER_SERVING, 250.0, 1.5))
    @Test fun per100g() = assertEquals(270, foodCalories(CalorieBasis.PER_100G, 180.0, 150.0))
    @Test fun total() = assertEquals(420, foodCalories(CalorieBasis.TOTAL, 420.0, 3.0))

    @Test fun dailyIntakeByMealAndMacrosOnlyWhenSupplied() {
        val p = "p"
        val entries = listOf(
            FoodEntry(profileId = p, epochDay = 10, meal = Meal.BREAKFAST, name = "Oats", calorieValue = 150.0, quantity = 2.0, proteinG = 5.0),
            FoodEntry(profileId = p, epochDay = 10, meal = Meal.DINNER, name = "Rice", basis = CalorieBasis.PER_100G, calorieValue = 130.0, quantity = 200.0),
            FoodEntry(profileId = p, epochDay = 11, meal = Meal.LUNCH, name = "Other day", calorieValue = 999.0)
        )
        val d = intakeForDay(entries, 10)
        assertEquals(560, d.calories)
        assertEquals(300, d.byMeal[Meal.BREAKFAST])
        assertEquals(260, d.byMeal[Meal.DINNER])
        assertEquals(10.0, d.proteinG!!, 0.0)
        assertNull("carbs were never entered, so none are invented", d.carbsG)
    }

    @Test fun validation() {
        assertFalse(validateFood("", CalorieBasis.PER_SERVING, 100.0, 1.0, emptyList()).ok)
        assertFalse(validateFood("Apple", CalorieBasis.PER_SERVING, -5.0, 1.0, emptyList()).ok)
        assertFalse(validateFood("Apple", CalorieBasis.PER_100G, 52.0, 0.0, emptyList()).ok)
        assertFalse(validateFood("Apple", CalorieBasis.PER_SERVING, 95.0, 1.0, listOf(-1.0)).ok)
        assertTrue(validateFood("Apple", CalorieBasis.PER_SERVING, 95.0, 1.0, listOf(0.5, 25.0, null)).ok)
        assertTrue(validateFood("Water", CalorieBasis.TOTAL, 0.0, null, emptyList()).ok)
    }
}

class DeficitAndDoubleCountingTest {
    private val exercise = CalorieRange(150, 200)

    @Test fun baselineMethodCreditsNetExercise() {
        val b = dayBalance(intake = 1800, maintenance = 2000, method = EnergyMethod.BASELINE_PLUS_EXERCISE, exerciseNet = exercise)
        assertEquals(exercise, b.exerciseCredited)
        assertEquals(CalorieRange(350, 400), b.deficit)
    }

    @Test fun activityTdeeNeverAddsExerciseAgain() {
        val b = dayBalance(intake = 1800, maintenance = 2400, method = EnergyMethod.ACTIVITY_TDEE, exerciseNet = exercise)
        assertEquals(CalorieRange.ZERO, b.exerciseCredited)
        assertEquals(exercise, b.exerciseLogged) // still shown for information
        assertEquals(CalorieRange(600, 600), b.deficit)
    }

    @Test fun surplusIsNegativeDeficit() {
        val b = dayBalance(2600, 2200, EnergyMethod.BASELINE_PLUS_EXERCISE, CalorieRange.ZERO)
        assertEquals(-400, b.deficit.mid)
    }

    @Test fun maintenanceMethods() {
        val bmr = 1700
        assertEquals(2040, maintenanceFor(bmr, EnergyMethod.BASELINE_PLUS_EXERCISE, ActivityLevel.VERY).maintenance)
        assertEquals(2635, maintenanceFor(bmr, EnergyMethod.ACTIVITY_TDEE, ActivityLevel.MODERATE).maintenance)
        assertEquals(2200, maintenanceFor(bmr, EnergyMethod.ACTIVITY_TDEE, ActivityLevel.MODERATE, 500).maintenance)
    }

    @Test fun mifflin() {
        assertEquals(1780, mifflinStJeor(30, "Male", 80.0, 180.0))
        assertEquals(1320, mifflinStJeor(40, "Female", 65.0, 165.0))
        assertNull(mifflinStJeor(30, "Not specified", 80.0, 180.0))
    }

    @Test fun goalPlanUsesSevenSevenHundredRule() {
        val p = buildGoalPlan(maintenance = 2500, bmr = 1800, sex = "Male", weightKg = 90.0, goalWeightKg = 85.0, weeklyGoalKg = 0.5)
        assertEquals(550, p.plannedDailyDeficit)  // 0.5 × 7700 / 7
        assertEquals(1950, p.dailyTarget)
        assertEquals(70, p.daysToGoal)            // 5 kg × 7700 / 550
        assertFalse(p.restrictive)
    }

    @Test fun goalPlanCapsRateAndRespectsFloor() {
        val p = buildGoalPlan(maintenance = 1700, bmr = 1300, sex = "Female", weightKg = 60.0, goalWeightKg = 50.0, weeklyGoalKg = 1.5)
        assertTrue(p.cappedForSafety)
        assertEquals(0.6, p.weeklyLossKg, 1e-9)
        assertEquals(1200, p.dailyTarget)
        assertTrue(p.restrictive)
    }

    @Test fun noGoalMeansMaintenance() {
        val p = buildGoalPlan(2200, 1600, "Male", 75.0, null, null)
        assertEquals(2200, p.dailyTarget)
        assertNull(p.daysToGoal)
    }
}

class ConversionTest {
    @Test fun weight() {
        assertEquals(220.46, kgToLb(100.0), 0.01)
        assertEquals(100.0, lbToKg(kgToLb(100.0)), 1e-9)
    }
    @Test fun lengthAndDistance() {
        assertEquals(39.37, cmToIn(100.0), 0.01)
        assertEquals(6.214, kmToMiles(10.0), 0.001)
        assertEquals(10.0, milesToKm(kmToMiles(10.0)), 1e-9)
    }
    @Test fun energyApproximation() {
        assertEquals(7700.0, deficitForKg(1.0), 0.0)
        assertEquals(38500.0, deficitForKg(5.0), 0.0)
        assertEquals(7000.0, deficitForLb(2.0), 0.0)
        assertEquals(1.0, kgFromDeficit(7700.0), 0.0)
    }
}

class FeedbackTest {
    private fun day(d: Long, intake: Int?, sessions: Int = 0) =
        DaySummary(d, intake, if (intake != null) 3 else 0, CalorieRange.ZERO, CalorieRange.ZERO, 0.0, sessions, 0.0, 0.0, 0, 0)

    private fun inputs(days: Map<Long, DaySummary>, weights: List<Pair<Long, Double>> = emptyList(), waists: List<Pair<Long, Double>> = emptyList(), strengthUp: Int = 0, tracked: Int = 0) =
        FeedbackInputs(100, true, 500, 1900, 1500, 90.0, days, 2400, EnergyMethod.BASELINE_PLUS_EXERCISE, weights, waists, strengthUp, tracked)

    @Test fun insufficientDataNeverCelebrates() {
        val f = evaluateProgress(inputs(mapOf(100L to day(100, 1800))))
        assertEquals(ProgressStatus.INSUFFICIENT, f.status)
        assertFalse(f.celebrate)
    }

    @Test fun veryLowIntakeIsFlaggedNotPraised() {
        val f = evaluateProgress(inputs((94L..100L).associateWith { day(it, 900) }))
        assertEquals(ProgressStatus.NEEDS_ATTENTION, f.status)
        assertFalse(f.celebrate)
    }

    @Test fun onTarget() {
        val weights = listOf(80L to 91.5, 88L to 91.0, 95L to 90.4, 100L to 90.0)
        val f = evaluateProgress(inputs((94L..100L).associateWith { day(it, 1880, 1) }, weights))
        assertEquals(ProgressStatus.ON_TRACK, f.status)
        assertTrue(f.celebrate)
    }

    @Test fun flatScaleWithShrinkingWaistIsNotFailure() {
        val weights = listOf(80L to 90.0, 88L to 90.1, 95L to 90.0, 100L to 90.0)
        val waists = listOf(60L to 98.0, 99L to 95.5)
        val f = evaluateProgress(inputs((94L..100L).associateWith { day(it, 1900) }, weights, waists, 2, 3))
        assertEquals(ProgressStatus.SLOWER, f.status)
        assertTrue(f.details.any { it.contains("waist") })
        assertFalse(f.headline.contains("fail", ignoreCase = true))
    }

    @Test fun slope() {
        assertEquals(-0.7, weeklySlope(listOf(0L to 90.0, 7L to 89.3, 14L to 88.6))!!, 1e-9)
        assertNull(weeklySlope(listOf(0L to 90.0, 2L to 89.0)))
    }
}

class LibraryTest {
    @Test fun hasSeveralHundredResistanceExercises() = assertTrue(ExerciseLibrary.resistance.size >= 300)

    @Test fun coversEveryMuscleGroupAndEquipment() {
        MuscleGroups.all.forEach { g -> assertTrue(g, ExerciseLibrary.resistance.count { g in it.groups } >= 10) }
        listOf(Equipment.BARBELL, Equipment.DUMBBELL, Equipment.CABLE, Equipment.MACHINE, Equipment.KETTLEBELL,
            Equipment.BAND, Equipment.BODYWEIGHT, Equipment.SMITH, Equipment.RINGS, Equipment.SUSPENSION,
            Equipment.MED_BALL, Equipment.SANDBAG, Equipment.VEST).forEach { e ->
            assertTrue(e, ExerciseLibrary.resistance.any { it.equipment == e })
        }
        assertTrue(ExerciseLibrary.resistance.any { it.weighted } && ExerciseLibrary.resistance.any { !it.weighted })
    }

    @Test fun everyResistanceEntryHasRequiredInformation() {
        ExerciseLibrary.resistance.forEach {
            assertTrue(it.name, it.primaryMuscles.isNotEmpty() && it.instructions.isNotBlank() && it.safety.isNotBlank() &&
                it.movementPattern.isNotBlank() && it.mechanics in listOf("Compound", "Isolation"))
        }
    }

    @Test fun everyActivityHasDocumentedMet() {
        ExerciseLibrary.activities.forEach { a ->
            assertTrue(a.name, a.intensities.isNotEmpty())
            a.intensities.forEach { assertTrue(a.name, it.met in 1.0..25.0 && it.source.isNotBlank()) }
        }
    }

    @Test fun namesAreUnique() {
        val names = ExerciseLibrary.all.map { it.name.lowercase() }
        assertEquals(names.size, names.toSet().size)
    }

    @Test fun searchByNameAliasMuscleAndEquipment() {
        assertNotNull(ExerciseLibrary.find("RDL"))
        assertTrue(ExerciseLibrary.search("bench press").any { it.name == "Barbell Bench Press" })
        assertTrue(ExerciseLibrary.search(group = "Calves").all { "Calves" in it.groups })
        assertTrue(ExerciseLibrary.search(equipment = Equipment.KETTLEBELL).isNotEmpty())
        assertTrue(ExerciseLibrary.search("hamstring", kind = "strength").isNotEmpty())
    }

    @Test fun legacyNamesStillResolveExactly() {
        listOf("Barbell Bench Press", "One-Arm Dumbbell Row", "Ab Wheel Rollout", "Staircase Climbing", "Swimming — Freestyle",
            "Stretching / Mobility", "Custom activity", "Dumbbell Incline Bench Press").forEach {
            assertEquals(it, ExerciseLibrary.find(it)?.name)
        }
    }

    @Test fun customExercisesAreSearchable() {
        val c = TrainingTemplate("Garage Sled Drag", "Full body", 6.0, "cardio", null).toExerciseInfo()
        assertTrue(ExerciseLibrary.search("sled drag", custom = listOf(c)).any { it.custom })
    }
}
