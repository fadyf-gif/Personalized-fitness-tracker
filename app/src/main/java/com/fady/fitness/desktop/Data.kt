package com.fady.fitness.desktop
import android.content.Context
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.fady.fitness.shared.*
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
private val gson=Gson();private lateinit var appDirectory:File
internal fun initStorage(c:Context){appDirectory=File(c.filesDir,"fitness-tracker").apply{mkdirs()}}
private val workoutFile get()=File(appDirectory,"workouts.json");private val profileFile get()=File(appDirectory,"profile.json");private val customExerciseFile get()=File(appDirectory,"custom-exercises.json")
internal fun loadLogs():List<WorkoutLog> = runCatching{if(!workoutFile.exists())emptyList()else(gson.fromJson<List<WorkoutLog>>(workoutFile.readText(),object:TypeToken<List<WorkoutLog>>(){}.type)?:emptyList()).map{it.copy(repsPerSet=it.repsPerSet?:emptyList())}}.getOrDefault(emptyList())
internal fun saveLogs(v:List<WorkoutLog>){workoutFile.writeText(gson.toJson(v))}
private fun emptyProfile()=FitnessProfile(name="My profile",age=0,heightCm=0.0,weightKg=0.0)
internal fun loadProfile():FitnessProfile=runCatching{if(!profileFile.exists())emptyProfile()else gson.fromJson(profileFile.readText(),FitnessProfile::class.java)?:emptyProfile()}.getOrDefault(emptyProfile())
internal fun saveProfile(v:FitnessProfile){profileFile.writeText(gson.toJson(v))}
private val profilesFile get()=File(appDirectory,"profiles.json")
internal fun loadProfiles():List<FitnessProfile>{
 val saved=runCatching{if(profilesFile.exists())gson.fromJson<List<FitnessProfile>>(profilesFile.readText(),object:TypeToken<List<FitnessProfile>>(){}.type)?:emptyList()else emptyList()}.getOrDefault(emptyList())
 if(saved.isNotEmpty())return saved
 val legacy=loadProfile()
 return if(profileFile.exists()) listOf(legacy) else emptyList()
}
internal fun saveProfiles(v:List<FitnessProfile>){profilesFile.writeText(gson.toJson(v))}
internal fun loadCustomExercises():List<TrainingTemplate> = runCatching{if(!customExerciseFile.exists())emptyList()else gson.fromJson<List<TrainingTemplate>>(customExerciseFile.readText(),object:TypeToken<List<TrainingTemplate>>(){}.type)?:emptyList()}.getOrDefault(emptyList())
internal fun saveCustomExercises(v:List<TrainingTemplate>){customExerciseFile.writeText(gson.toJson(v))}
// ---- Food logging storage (offline JSON files next to the existing data) ----
private val foodFile get()=File(appDirectory,"food-log.json")
private val savedFoodsFile get()=File(appDirectory,"saved-foods.json")
private val savedMealsFile get()=File(appDirectory,"saved-meals.json")
private inline fun <reified T> readList(f:File):List<T> = runCatching{if(!f.exists())emptyList()else gson.fromJson<List<T>>(f.readText(),object:TypeToken<List<T>>(){}.type)?:emptyList()}.getOrDefault(emptyList())
internal fun loadFoods():List<FoodEntry> = readList<FoodEntry>(foodFile).filter{it.name!=null&&it.profileId!=null}.map{it.copy(basis=it.basis?:CalorieBasis.PER_SERVING,meal=it.meal?:Meal.SNACKS)}
internal fun saveFoods(v:List<FoodEntry>){foodFile.writeText(gson.toJson(v))}
internal fun loadSavedFoods():List<SavedFood> = readList<SavedFood>(savedFoodsFile).filter{it.name!=null}
internal fun saveSavedFoods(v:List<SavedFood>){savedFoodsFile.writeText(gson.toJson(v))}
internal fun loadSavedMeals():List<SavedMeal> = readList<SavedMeal>(savedMealsFile).filter{it.name!=null}.map{it.copy(items=it.items?:emptyList())}
internal fun saveSavedMeals(v:List<SavedMeal>){savedMealsFile.writeText(gson.toJson(v))}
// ---- Global display unit (settings.json). Display only: stored data stays in kg. ----
internal object UnitPrefs { var unit by mutableStateOf(WeightUnit.KG) }
internal data class AppSettings(val weightUnit: String? = null)
private val settingsFile get()=File(appDirectory,"settings.json")
internal fun loadSettings():AppSettings = runCatching{if(!settingsFile.exists())AppSettings() else gson.fromJson(settingsFile.readText(),AppSettings::class.java)?:AppSettings()}.getOrDefault(AppSettings())
/** Reads the saved preference; with none saved, honours an "lb" choice made on a profile in an earlier build. */
internal fun initUnitPreference(profiles:List<FitnessProfile>){
 val saved=loadSettings().weightUnit
 UnitPrefs.unit = if(saved!=null) WeightUnit.of(saved) else if(profiles.any{WeightUnit.of(it.weightUnit)==WeightUnit.LB}) WeightUnit.LB else WeightUnit.KG
}
internal fun setWeightUnit(u:WeightUnit){UnitPrefs.unit=u;runCatching{settingsFile.writeText(gson.toJson(AppSettings(u.name)))}}
// ---- Routines and the in-progress session (survives the app being closed mid-workout) ----
private val routinesFile get()=File(appDirectory,"routines.json")
private val sessionFile get()=File(appDirectory,"active-session.json")
/** First run writes the starter templates; afterwards the user's own list (even if emptied) is kept. */
internal fun loadRoutines():List<Routine>{
 if(!routinesFile.exists()){saveRoutines(starterRoutines);return starterRoutines}
 return readList<Routine>(routinesFile).filter{it.name!=null&&it.id!=null}.map{r->r.copy(items=(r.items?:emptyList()).filter{it.name!=null})}
}
internal fun saveRoutines(v:List<Routine>){routinesFile.writeText(gson.toJson(v))}
internal fun loadSessionDraft():SessionDraft? = runCatching{if(!sessionFile.exists())null else gson.fromJson(sessionFile.readText(),SessionDraft::class.java)}.getOrNull()
 ?.takeIf{it.profileId!=null}?.let{d->d.copy(exercises=(d.exercises?:emptyList()).filter{it.name!=null}.map{e->e.copy(unit=e.unit?:"kg",sets=(e.sets?:emptyList()).map{st->st.copy(weight=st.weight?:"",reps=st.reps?:"")},effort=e.effort?:ResistanceEffort.MODERATE)},style=d.style?:TrainingStyle.TRADITIONAL)}
internal fun saveSessionDraft(d:SessionDraft?){runCatching{if(d==null)sessionFile.delete() else sessionFile.writeText(gson.toJson(d))}}

// ---- Backup files ----
internal fun backupJson(b:BackupBundle):String = gson.toJson(b)
internal fun parseBackup(text:String):BackupBundle? = runCatching{gson.fromJson(text,BackupBundle::class.java)}.getOrNull()
/** Before any restore, the current data is written to the app folder (last 3 kept) so a mistake can be undone. */
internal fun writeSafetySnapshot(b:BackupBundle){
 runCatching{
  File(appDirectory,"pre-restore-${System.currentTimeMillis()}.json").writeText(gson.toJson(b))
  appDirectory.listFiles{f->f.name.startsWith("pre-restore-")}?.sortedByDescending{it.name}?.drop(3)?.forEach{it.delete()}
 }
}
internal fun latestSafetySnapshot():BackupBundle? = appDirectory.listFiles{f->f.name.startsWith("pre-restore-")}?.maxByOrNull{it.name}?.let{parseBackup(it.readText())}
internal fun chooseProfilePhoto():String?=null
internal fun captureWebcamPhoto():String?=null
// ---------------------------------------------------------------------------------------------
// Calculations — unchanged logic.
// ---------------------------------------------------------------------------------------------
internal fun bmiValue(weightKg: Double, heightCm: Double): Double? {
    if (weightKg <= 0.0 || heightCm <= 0.0) return null
    val heightM = heightCm / 100.0
    return weightKg / (heightM * heightM)
}

internal fun bmiLabel(bmi: Double): String = when {
    bmi < 18.5 -> "Below healthy range"
    bmi < 25.0 -> "Healthy range"
    bmi < 30.0 -> "Above healthy range"
    else -> "Obesity range"
}

internal fun basalMetabolicRate(age: Int, sex: String, weightKg: Double, heightCm: Double): Int? =
    mifflinStJeor(age, sex, weightKg, heightCm)

internal fun formatNumber(value: Double): String = if (value % 1.0 == 0.0) value.toInt().toString() else String.format("%.1f", value)

internal fun formatDate(timestamp: Long): String = runCatching {
    java.time.Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
        .format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
}.getOrDefault("—")

internal fun formatShortDate(timestamp: Long, includeYear: Boolean): String = runCatching {
    java.time.Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
        .format(DateTimeFormatter.ofPattern(if (includeYear) "MMM d yy" else "MMM d"))
}.getOrDefault("—")

internal fun formatIsoDate(timestamp: Long): String = runCatching {
    java.time.Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate().toString()
}.getOrDefault("—")

/** Pace in minutes per km, e.g. 5.5 -> "5:30 /km". */
internal fun formatPace(minutesPerKm: Double): String {
    val total = (minutesPerKm * 60.0).toInt()
    return "%d:%02d /km".format(total / 60, total % 60)
}

internal fun paceOf(minutes: Int, distanceKm: Double): Double? =
    if (minutes > 0 && distanceKm > 0.0) minutes / distanceKm else null

internal fun formatInput(value: Double): String = if (value <= 0.0) "" else formatNumber(value)

// ---------------------------------------------------------------------------------------------
// Which monitoring variables belong to which cardio exercise.
// ---------------------------------------------------------------------------------------------
internal data class CardioFields(
    val speed: Boolean = false,
    val incline: Boolean = false,
    val resistance: Boolean = false,
    val cadence: Boolean = false,
    val distance: Boolean = false,
    /** Pace is derived from duration and distance, not typed in. */
    val pace: Boolean = false
)

internal fun cardioFieldsFor(exerciseName: String): CardioFields {
    val n = exerciseName.lowercase()
    return when {
        n.contains("treadmill") -> CardioFields(speed = true, incline = true)
        n.contains("stationary") -> CardioFields(resistance = true, distance = true)
        n.contains("elliptical") || n.contains("stair climber") -> CardioFields(resistance = true)
        n.contains("outdoor cycling") -> CardioFields(speed = true, distance = true)
        n.contains("cycling") -> CardioFields(speed = true, distance = true)
        n.contains("rowing") -> CardioFields(cadence = true, distance = true)
        n.contains("jump rope") || n.contains("battle ropes") -> CardioFields(cadence = true)
        listOf("walking", "running", "hiking", "rucking").any { n.contains(it) } -> CardioFields(distance = true, pace = true)
        listOf("swimming", "skating", "skiing").any { n.contains(it) } -> CardioFields(distance = true)
        else -> CardioFields()
    }
}

// ---------------------------------------------------------------------------------------------
// Form state held above the layout so it survives orientation switches and tab changes.
// ---------------------------------------------------------------------------------------------
internal class ProfileForm(p: FitnessProfile) {
    var name by mutableStateOf(p.name)
    var age by mutableStateOf(if (p.age > 0) p.age.toString() else "")
    var sex by mutableStateOf(p.sex)
    var height by mutableStateOf(formatInput(p.heightCm))
    var weightUnit by mutableStateOf(UnitPrefs.unit)
    var weightOriginalKg by mutableStateOf(p.weightKg.takeIf { it > 0 })
    var weight by mutableStateOf(weightEditText(p.weightKg, UnitPrefs.unit))
    /** Body weight typed in the form, converted to kg (null if blank/invalid). */
    val weightKg: Double? get() = WeightInput(weight, weightUnit, weightOriginalKg).toKgOrNull()
    var activeCalories by mutableStateOf(p.averageDailyActiveCalories?.toString().orEmpty())
    var message by mutableStateOf("Profile information is stored on this PC.")
}

internal class TrainingForm {
    var selectedName by mutableStateOf(trainingTemplates.first().name)
    var search by mutableStateOf("")
    var dropdown by mutableStateOf(false)
    var dateText by mutableStateOf(LocalDate.now().toString())
    var weight by mutableStateOf("20")
    /** Unit chosen beside the weight-lifted box; defaults to the global display unit. */
    var weightUnit by mutableStateOf(UnitPrefs.unit)
    /** Exact kg of a reopened workout, kept if its weight text is left unchanged. */
    var weightOriginalKg by mutableStateOf<Double?>(null)
    /** Id of the workout being edited, or null when logging a new one. */
    var editingId by mutableStateOf<String?>(null)
    var perSetNote by mutableStateOf(false)
    val weightInput: WeightInput get() = WeightInput(weight, weightUnit, weightOriginalKg)
    var setsText by mutableStateOf("3")
    var repsPerSet by mutableStateOf(listOf("10", "10", "10"))
    var duration by mutableStateOf("30")
    var distance by mutableStateOf("")
    var speed by mutableStateOf("")
    var incline by mutableStateOf("")
    var resistance by mutableStateOf("")
    var cadence by mutableStateOf("")
    var avgHeartRate by mutableStateOf("")
    var status by mutableStateOf("Choose an exercise and record the session.")
    var customName by mutableStateOf("")
    var customKind by mutableStateOf("strength")
    var customGroup by mutableStateOf("Full body")
    var customEquipment by mutableStateOf(com.fady.fitness.shared.Equipment.BODYWEIGHT)
    var customMet by mutableStateOf("4")
    // Calorie-estimate inputs
    var intensityIndex by mutableStateOf(0)
    var effort by mutableStateOf(ResistanceEffort.MODERATE)
    var style by mutableStateOf(TrainingStyle.TRADITIONAL)
    var restSeconds by mutableStateOf("90")
    var strengthMinutes by mutableStateOf("")
    var libraryOpen by mutableStateOf(false)

    fun select(name: String) {
        selectedName = name
        duration = "30"; distance = ""; speed = ""; incline = ""
        resistance = ""; cadence = ""; avgHeartRate = ""
        intensityIndex = 0; strengthMinutes = ""
        val info = ExerciseLibrary.find(name)
        weightOriginalKg = null
        if (info != null && info.isResistance && !info.weighted) weight = "0"
    }

    /** Reopens a saved workout for editing; its load is shown in the current display unit. */
    fun loadForEdit(log: WorkoutLog, canonical: String) {
        select(canonical)
        search = canonical
        editingId = log.id
        dateText = java.time.Instant.ofEpochMilli(log.date).atZone(ZoneId.systemDefault()).toLocalDate().toString()
        if (log.sets > 0) {
            perSetNote = log.loadsPerSetKg != null
            val opened = WeightInput.reopen(log.loadKg, UnitPrefs.unit)
            weight = if (log.loadKg <= 0.0) "0" else opened.text
            weightUnit = UnitPrefs.unit
            weightOriginalKg = log.loadKg
            setsText = log.sets.toString()
            repsPerSet = log.repsPerSet.map { it.toString() }.ifEmpty { List(log.sets) { (log.reps / log.sets.coerceAtLeast(1)).toString() } }
            restSeconds = (log.restSeconds ?: 90).toString()
            strengthMinutes = log.minutes.takeIf { it > 0 }?.toString().orEmpty()
            effort = log.intensityLabel ?: ResistanceEffort.MODERATE
            style = log.trainingStyle ?: TrainingStyle.TRADITIONAL
        } else {
            duration = log.minutes.toString()
            distance = log.distanceKm.takeIf { it > 0 }?.let { formatNumber(it) }.orEmpty()
            speed = log.speedKph?.let { formatNumber(it) }.orEmpty()
            incline = log.inclinePercent?.let { formatNumber(it) }.orEmpty()
            resistance = log.resistanceLevel?.let { formatNumber(it) }.orEmpty()
            cadence = log.cadencePerMin?.let { formatNumber(it) }.orEmpty()
            avgHeartRate = log.averageHeartRateBpm?.toString().orEmpty()
            val info = ExerciseLibrary.find(canonical)
            intensityIndex = info?.intensities?.indexOfFirst { it.label == log.intensityLabel }?.takeIf { it >= 0 } ?: 0
        }
        status = "Editing ${log.activity} from ${dateText}. Save to update it, or Cancel." +
            if (log.sets > 0 && log.loadsPerSetKg != null) " This entry used different weights per set; changing the weight or set count applies one weight to every set." else ""
    }

    fun cancelEdit() { editingId = null; weightOriginalKg = null; dateText = LocalDate.now().toString(); status = "Edit cancelled." }
}

internal class UiState(profile: FitnessProfile) {
    val profileForm = ProfileForm(profile)
    val trainingForm = TrainingForm()
    val profileScroll = ScrollState(0)
    val profileSideScroll = ScrollState(0)
    val trainingFormScroll = ScrollState(0)
    val trainingPageScroll = ScrollState(0)
    val historyListState = LazyListState()
    val progressScroll = ScrollState(0)
    var progressSelected by mutableStateOf("")
    var trainingMode by mutableStateOf("Workout")
    val sessionScroll = ScrollState(0)
    var restEndsAt by mutableStateOf<Long?>(null)
    var restTotalSeconds by mutableStateOf(0)
    var restLabel by mutableStateOf("")
    var editingRoutine by mutableStateOf<RoutineEdit?>(null)
    var sessionLibraryOpen by mutableStateOf(false)
    var routineName by mutableStateOf("")
    var sessionStatus by mutableStateOf("")
    var progressRange by mutableStateOf("30D")
    var progressBucket by mutableStateOf("Daily")
    val foodScroll = ScrollState(0)
    val goalScroll = ScrollState(0)
    var foodDay by mutableStateOf(LocalDate.now().toEpochDay())
    val foodForm = FoodForm()
    val goalForm = GoalForm(profile)
}

internal class FoodForm {
    var editingId by mutableStateOf<String?>(null)
    var meal by mutableStateOf(Meal.BREAKFAST)
    var name by mutableStateOf("")
    var basis by mutableStateOf(CalorieBasis.PER_SERVING)
    var calories by mutableStateOf("")
    var quantity by mutableStateOf("1")
    var serving by mutableStateOf("")
    var protein by mutableStateOf("")
    var carbs by mutableStateOf("")
    var fat by mutableStateOf("")
    var estimated by mutableStateOf(false)
    var status by mutableStateOf("")
    var mealName by mutableStateOf("")
    fun clear() { editingId = null; name = ""; calories = ""; quantity = if (basis == CalorieBasis.PER_100G) "100" else "1"; serving = ""; protein = ""; carbs = ""; fat = ""; estimated = false }
}

internal class GoalForm(p: FitnessProfile) {
    var goalUnit by mutableStateOf(UnitPrefs.unit)
    var goalOriginalKg by mutableStateOf(p.goalWeightKg)
    var goalWeight by mutableStateOf(p.goalWeightKg?.let { weightEditText(it, UnitPrefs.unit) }.orEmpty())
    var weighInUnit by mutableStateOf(UnitPrefs.unit)
    var weeklyRate by mutableStateOf(formatNumber(p.weeklyGoalKg ?: 0.5))
    var activity by mutableStateOf(ActivityLevel.of(p.activityLevel).name)
    var method by mutableStateOf(EnergyMethod.of(p.energyMethod).name)
    var weighIn by mutableStateOf("")
    var waist by mutableStateOf("")
    var hip by mutableStateOf("")
    var chest by mutableStateOf("")
    var arm by mutableStateOf("")
    var thigh by mutableStateOf("")
    var status by mutableStateOf("")
}


/** Editable copy of a routine (text fields until saved). */
internal data class RoutineItemEdit(
    val name: String, val sets: String, val target: String, val weight: String, val unit: WeightUnit, val rest: String, val originalKg: Double?
)
internal data class RoutineEdit(val id: String?, val name: String, val items: List<RoutineItemEdit>) {
    companion object {
        fun of(r: Routine?, unit: WeightUnit) = RoutineEdit(r?.id, r?.name.orEmpty(), r?.items.orEmpty().map {
            RoutineItemEdit(it.name, it.sets.toString(), it.target.toString(), it.weightKg?.let { kg -> weightEditText(kg, unit) }.orEmpty(), unit, it.restSeconds.toString(), it.weightKg)
        })
    }
    /** Converts to a stored routine (weights in kg), or returns an error message. */
    fun build(): Pair<Routine?, String?> {
        val items = items.map { e ->
            val kg = if (e.weight.isBlank()) null else WeightInput(e.weight, e.unit, e.originalKg).toKgOrNull() ?: return null to "${e.name}: check the weight."
            RoutineItem(e.name, e.sets.toIntOrNull() ?: 0, e.target.toIntOrNull() ?: 0, kg?.takeIf { it > 0 }, e.rest.toIntOrNull() ?: -1)
        }
        val r = Routine(id ?: java.util.UUID.randomUUID().toString(), name.trim(), items)
        return validateRoutine(r)?.let { null to it } ?: (r to null)
    }
}
