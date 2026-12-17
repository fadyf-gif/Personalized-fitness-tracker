package com.fady.fitness.shared

import com.fady.fitness.shared.Difficulty.ADVANCED as A
import com.fady.fitness.shared.Difficulty.BEGINNER as B
import com.fady.fitness.shared.Difficulty.INTERMEDIATE as I
import com.fady.fitness.shared.Equipment as E

private const val COMPOUND = "Compound"
private const val ISOLATION = "Isolation"

internal fun MutableList<ExerciseInfo>.addQuads() {
    family(
        "Quadriceps", listOf("Quadriceps", "Glutes"), listOf("Adductors", "Hamstrings", "Spinal erectors", "Core"), "Squat", COMPOUND,
        "Stand with feet about shoulder-width, brace the trunk, sit down between the hips until the thighs are at least parallel, then drive up through the whole foot.",
        "Keep the knees tracking over the toes and the spine neutral; use safety pins or a spotter for heavy barbell squats.",
        alsoIn = listOf("Glutes")
    ) {
        v("Barbell Back Squat", E.BARBELL, I, listOf("Back squat", "Squat"))
        v("Barbell Front Squat", E.BARBELL, A, listOf("Front squat"), "The bar rests on the front of the shoulders with elbows high.")
        v("Zercher Squat", E.BARBELL, A, listOf("Zercher squats"), "Hold the bar in the crook of the elbows.")
        v("Box Squat", E.BARBELL, I)
        v("Pause Squat", E.BARBELL, A)
        v("Safety-Bar Squat", E.BARBELL, I, listOf("SSB squat"))
        v("Goblet Squat", E.DUMBBELL, B, listOf("Dumbbell goblet squat"))
        v("Kettlebell Goblet Squat", E.KETTLEBELL, B)
        v("Dumbbell Squat", E.DUMBBELL, B)
        v("Heels-Elevated Squat", E.DUMBBELL, I, listOf("Heels-elevated squats", "Cyclist squat"), "Raise the heels on a wedge or plate to bias the quads.")
        v("Hack Squat", E.MACHINE, I, listOf("Hack squat machine"))
        v("Smith Machine Squat", E.SMITH, B, listOf("Smith squat"))
        v("Machine Squat", E.MACHINE, B, listOf("Pendulum squat", "V-squat machine"))
        v("Belt Squat", E.MACHINE, I)
        v("Landmine Squat", E.LANDMINE, B)
        v("Sandbag Squat", E.SANDBAG, I, listOf("Sandbag front squat"))
        v("Resistance-Band Squat", E.BAND, B, listOf("Resistance-band squats", "Banded squat"))
        v("Bodyweight Squat", E.BODYWEIGHT, B, listOf("Air squat", "Bodyweight squats"), groups = listOf("Calisthenics"))
        v("Weighted-Vest Squat", E.VEST, I)
        v("Jump Squat", E.BODYWEIGHT, I, listOf("Squat jump"), groups = listOf("Calisthenics"))
        v("Overhead Squat", E.BARBELL, A, groups = listOf("Full body"))
        v("Sumo Squat", E.DUMBBELL, B, listOf("Sumo squats", "Wide-stance squat", "Plié squat"), "Use a wide stance with toes turned out to bias the adductors and glutes.")
    }
    family(
        "Quadriceps", listOf("Quadriceps", "Glutes"), listOf("Adductors", "Hamstrings"), "Leg press", COMPOUND,
        "Sit with feet hip-width on the platform, lower it until the knees reach about 90° or deeper if comfortable, then press without locking the knees.",
        "Keep the lower back on the pad and do not let the pelvis curl off the seat."
    ) {
        v("Leg Press", E.MACHINE, B, listOf("45-degree leg press"))
        v("Single-Leg Leg Press", E.MACHINE, B, listOf("Single-leg press"))
        v("Horizontal Leg Press", E.MACHINE, B, listOf("Seated leg press"))
        v("Narrow-Stance Leg Press", E.MACHINE, B)
    }
    family(
        "Quadriceps", listOf("Quadriceps", "Glutes"), listOf("Adductors", "Hamstrings", "Core"), "Single-leg squat / lunge", COMPOUND,
        "Take a split stance, lower the back knee toward the floor with the torso tall, then drive up through the front foot.",
        "Keep the front knee in line with the toes and use support for balance if needed.",
        alsoIn = listOf("Glutes")
    ) {
        v("Dumbbell Bulgarian Split Squat", E.DUMBBELL, I, listOf("Bulgarian split squat", "Bulgarian split squats", "Rear-foot-elevated split squat"))
        v("Barbell Bulgarian Split Squat", E.BARBELL, A)
        v("Bodyweight Bulgarian Split Squat", E.BODYWEIGHT, B, groups = listOf("Calisthenics"))
        v("Smith Machine Split Squat", E.SMITH, B)
        v("Dumbbell Split Squat", E.DUMBBELL, B, listOf("Static lunge", "Split squat"))
        v("Walking Lunge", E.DUMBBELL, I, listOf("Walking lunges", "Dumbbell walking lunge"))
        v("Barbell Walking Lunge", E.BARBELL, A)
        v("Bodyweight Walking Lunge", E.BODYWEIGHT, B, listOf("Lunges"), groups = listOf("Calisthenics"))
        v("Reverse Lunge", E.DUMBBELL, B, listOf("Reverse lunges", "Step-back lunge"))
        v("Forward Lunge", E.DUMBBELL, B, listOf("Forward lunges", "Front lunge"))
        v("Lateral Lunge", E.DUMBBELL, B, listOf("Side lunge", "Cossack lunge"), groups = listOf("Calisthenics"))
        v("Curtsy Lunge", E.DUMBBELL, B)
        v("Deficit Reverse Lunge", E.DUMBBELL, I)
        v("Sandbag Lunge", E.SANDBAG, I)
        v("Jumping Lunge", E.BODYWEIGHT, I, listOf("Lunge jump"), groups = listOf("Calisthenics"))
        v("Dumbbell Step-Up", E.DUMBBELL, B, listOf("Weighted step-ups", "Step-up", "Step-ups"))
        v("Barbell Step-Up", E.BARBELL, I)
        v("Bodyweight Step-Up", E.BODYWEIGHT, B, listOf("Bodyweight step-ups", "Box step-up"), groups = listOf("Calisthenics"))
        v("Lateral Step-Up", E.DUMBBELL, B)
    }
    family(
        "Quadriceps", listOf("Quadriceps"), listOf("Glutes", "Core"), "Single-leg squat", COMPOUND,
        "Balance on one leg and squat down as far as you can control, then stand back up.",
        "Use a box or support to limit depth while building strength.",
        alsoIn = listOf("Calisthenics")
    ) {
        v("Pistol Squat", E.BODYWEIGHT, A, listOf("Pistol squats", "Single-leg squat"))
        v("Assisted Pistol Squat", E.SUSPENSION, I, listOf("Assisted pistol squats", "TRX pistol squat"), weighted = false)
        v("Box Pistol Squat", E.BODYWEIGHT, I, listOf("Single-leg box squat"))
        v("Shrimp Squat", E.BODYWEIGHT, A)
        v("Skater Squat", E.BODYWEIGHT, I)
        v("Sissy Squat", E.BODYWEIGHT, I, listOf("Sissy squats"), "Lean back and let the knees travel forward while rising onto the toes.", mechanics = ISOLATION)
        v("Spanish Squat", E.BAND, I, listOf("Spanish squats"), "Loop a heavy band behind the knees and sit back to keep the shins vertical.")
        v("Wall Sit", E.BODYWEIGHT, B, listOf("Wall sits", "Wall squat hold"), measure = "seconds", mechanics = ISOLATION)
        v("Weighted Wall Sit", E.PLATE, I, measure = "seconds", mechanics = ISOLATION)
    }
    family(
        "Quadriceps", listOf("Quadriceps"), emptyList(), "Knee extension", ISOLATION,
        "Sit with the pad on the lower shins, straighten the knees fully, pause, then lower slowly.",
        "Adjust the pivot to line up with the knee joint and avoid fast, jerky reps."
    ) {
        v("Leg Extension", E.MACHINE, B, listOf("Leg extensions", "Knee extension"))
        v("Single-Leg Extension", E.MACHINE, B)
        v("Band Leg Extension", E.BAND, B)
        v("Reverse Nordic", E.BODYWEIGHT, A, listOf("Reverse Nordic curl"), groups = listOf("Calisthenics"))
    }
}

internal fun MutableList<ExerciseInfo>.addHamstrings() {
    family(
        "Hamstrings", listOf("Hamstrings", "Glutes"), listOf("Spinal erectors", "Adductors", "Forearms"), "Hip hinge", COMPOUND,
        "Push the hips back with a neutral spine and soft knees, lower the load along the legs until a strong hamstring stretch, then drive the hips forward to stand tall.",
        "Never round the lower back under load; keep the bar close to the legs and reduce weight if form changes.",
        alsoIn = listOf("Glutes", "Back")
    ) {
        v("Romanian Deadlift", E.BARBELL, I, listOf("RDL", "Barbell Romanian deadlift"))
        v("Stiff-Leg Deadlift", E.BARBELL, I, listOf("Barbell stiff-leg deadlift", "Stiff-legged deadlift"))
        v("Dumbbell Romanian Deadlift", E.DUMBBELL, B, listOf("Dumbbell RDL"))
        v("Kettlebell Romanian Deadlift", E.KETTLEBELL, B)
        v("Single-Leg Romanian Deadlift", E.DUMBBELL, I, listOf("Single-leg RDL", "One-leg Romanian deadlift"))
        v("Smith Machine Romanian Deadlift", E.SMITH, B)
        v("Good Morning", E.BARBELL, I, listOf("Good mornings", "Barbell good morning"))
        v("Band Good Morning", E.BAND, B)
        v("Cable Pull-Through", E.CABLE, B, listOf("Cable pull-throughs"))
        v("Band Pull-Through", E.BAND, B)
        v("Kettlebell Deadlift", E.KETTLEBELL, B, groups = listOf("Full body"))
    }
    family(
        "Hamstrings", listOf("Hamstrings"), listOf("Calves"), "Knee flexion", ISOLATION,
        "Curl the heels toward the glutes against the resistance, squeeze, and return slowly to straight legs.",
        "Keep the hips pressed into the pad and avoid snapping the knees straight."
    ) {
        v("Lying Leg Curl", E.MACHINE, B, listOf("Lying leg curls", "Prone leg curl"))
        v("Seated Leg Curl", E.MACHINE, B, listOf("Seated leg curls"))
        v("Standing Leg Curl", E.MACHINE, B, listOf("Standing leg curls", "Single-leg standing curl"))
        v("Cable Leg Curl", E.CABLE, B)
        v("Resistance-Band Leg Curl", E.BAND, B, listOf("Resistance-band leg curls", "Band hamstring curl"))
        v("Dumbbell Leg Curl", E.DUMBBELL, B)
        v("Stability-Ball Leg Curl", E.STABILITY_BALL, I, listOf("Swiss ball hamstring curl"), mechanics = COMPOUND)
        v("Slider Leg Curl", E.BODYWEIGHT, I, listOf("Sliding leg curl"), mechanics = COMPOUND)
        v("Nordic Hamstring Curl", E.BODYWEIGHT, A, listOf("Nordic hamstring curls", "Nordic curl", "Nordic curls"), "Anchor the ankles and lower the torso forward as slowly as possible.", groups = listOf("Calisthenics"))
        v("Glute-Ham Raise", E.MACHINE, A, listOf("Glute-ham raises", "GHR"), weighted = false, mechanics = COMPOUND)
        v("Suspension Trainer Hamstring Curl", E.SUSPENSION, I, listOf("TRX hamstring curl"))
    }
}

internal fun MutableList<ExerciseInfo>.addGlutes() {
    family(
        "Glutes", listOf("Gluteus maximus"), listOf("Hamstrings", "Quadriceps", "Core"), "Hip extension (bridge)", COMPOUND,
        "With the upper back (thrust) or shoulders (bridge) supported, drive the hips up until the body is straight from knees to shoulders, squeeze the glutes, then lower.",
        "Keep the ribs down and finish with the glutes, not by arching the lower back; pad the bar across the hips."
    ) {
        v("Hip Thrust", E.BARBELL, I, listOf("Barbell hip thrust"))
        v("Dumbbell Hip Thrust", E.DUMBBELL, B)
        v("Smith Machine Hip Thrust", E.SMITH, B)
        v("Machine Hip Thrust", E.MACHINE, B, listOf("Glute drive machine"))
        v("Single-Leg Hip Thrust", E.BODYWEIGHT, I)
        v("Banded Hip Thrust", E.BAND, B)
        v("Glute Bridge", E.BODYWEIGHT, B, listOf("Bridge", "Floor glute bridge"))
        v("Weighted Glute Bridge", E.BARBELL, B, listOf("Barbell glute bridge"))
        v("Single-Leg Glute Bridge", E.BODYWEIGHT, B, listOf("One-leg glute bridge"))
        v("Frog Pump", E.BODYWEIGHT, B, listOf("Frog pumps"), "Press the soles of the feet together with knees out and bridge.")
        v("Stability-Ball Bridge", E.STABILITY_BALL, I)
    }
    family(
        "Glutes", listOf("Gluteus maximus", "Gluteus medius"), listOf("Hamstrings"), "Hip extension / abduction", ISOLATION,
        "Brace the trunk and move only at the hip against the resistance, pausing at the end range, then return slowly.",
        "Do not swing the leg or arch the lower back to gain range."
    ) {
        v("Cable Glute Kickback", E.CABLE, B, listOf("Cable kickbacks", "Cable kickback"))
        v("Machine Glute Kickback", E.MACHINE, B, listOf("Machine glute kickbacks", "Glute kickback machine"))
        v("Band Glute Kickback", E.BAND, B)
        v("Donkey Kick", E.BODYWEIGHT, B, listOf("Donkey kicks", "Quadruped kickback"))
        v("Fire Hydrant", E.BODYWEIGHT, B, listOf("Fire hydrants"))
        v("Clamshell", E.BAND, B, listOf("Clamshells", "Banded clamshell"))
        v("Banded Lateral Walk", E.BAND, B, listOf("Banded lateral walks", "Monster walk", "Band side steps"))
        v("Side-Lying Hip Abduction", E.BODYWEIGHT, B, listOf("Hip abductions", "Side leg raise"))
        v("Hip Abduction Machine", E.MACHINE, B, listOf("Machine hip abduction", "Seated abduction"))
        v("Cable Hip Abduction", E.CABLE, B, listOf("Standing cable abduction"))
        v("Hip Adduction Machine", E.MACHINE, B, listOf("Machine hip adduction", "Seated adduction"), groups = listOf("Quadriceps"))
        v("Copenhagen Adduction", E.BODYWEIGHT, A, listOf("Copenhagen plank"), measure = "seconds", groups = listOf("Core"))
        v("Cable Hip Adduction", E.CABLE, B)
        v("Reverse Hyper Glute Raise", E.BODYWEIGHT, B, listOf("Prone hip extension"))
    }
}

internal fun MutableList<ExerciseInfo>.addCalves() {
    family(
        "Calves", listOf("Gastrocnemius", "Soleus"), emptyList(), "Ankle plantar flexion", ISOLATION,
        "With the balls of the feet on an edge, lower the heels into a full stretch, pause, then rise as high as possible onto the toes.",
        "Use a full, controlled range with a brief pause at the bottom; avoid bouncing."
    ) {
        v("Standing Calf Raise", E.MACHINE, B, listOf("Standing calf raises", "Machine standing calf raise"))
        v("Seated Calf Raise", E.MACHINE, B, listOf("Seated calf raises"), "The bent knee biases the soleus.")
        v("Leg Press Calf Raise", E.MACHINE, B, listOf("Leg press calf raises", "Calf press"))
        v("Single-Leg Calf Raise", E.DUMBBELL, B, listOf("Single-leg calf raises"))
        v("Donkey Calf Raise", E.MACHINE, I, listOf("Donkey calf raises"))
        v("Smith Machine Calf Raise", E.SMITH, B, listOf("Smith machine calf raises"))
        v("Barbell Calf Raise", E.BARBELL, I)
        v("Dumbbell Calf Raise", E.DUMBBELL, B, listOf("Weighted calf raises", "Weighted calf raise"))
        v("Bodyweight Calf Raise", E.BODYWEIGHT, B, listOf("Bodyweight calf raises"), groups = listOf("Calisthenics"))
        v("Band Calf Raise", E.BAND, B)
    }
    family(
        "Calves", listOf("Tibialis anterior"), emptyList(), "Ankle dorsiflexion", ISOLATION,
        "Lean against a wall with heels forward and lift the toes as high as possible, then lower slowly.",
        "Start with bodyweight; progress range before adding load."
    ) {
        v("Tibialis Raise", E.BODYWEIGHT, B, listOf("Tibialis raises", "Tib raise"))
        v("Seated Tibialis Raise", E.PLATE, B, listOf("Seated tibialis raises"))
        v("Band Tibialis Raise", E.BAND, B)
    }
}

internal fun MutableList<ExerciseInfo>.addCore() {
    family(
        "Core", listOf("Rectus abdominis"), listOf("Obliques"), "Trunk flexion", ISOLATION,
        "Curl the ribs toward the pelvis by flexing the spine, pause, then lower under control.",
        "Move from the trunk, not the neck; exhale on the way up."
    ) {
        v("Crunch", E.BODYWEIGHT, B, listOf("Crunches"))
        v("Weighted Crunch", E.PLATE, B, listOf("Weighted crunches"))
        v("Cable Crunch", E.CABLE, B, listOf("Kneeling cable crunch"))
        v("Machine Crunch", E.MACHINE, B, listOf("Ab crunch machine"))
        v("Reverse Crunch", E.BODYWEIGHT, B, listOf("Reverse crunches"))
        v("Bicycle Crunch", E.BODYWEIGHT, B, listOf("Bicycle crunches"))
        v("Decline Sit-Up", E.BODYWEIGHT, I, listOf("Decline sit-ups"))
        v("Weighted Sit-Up", E.PLATE, I, listOf("Weighted sit-ups"))
        v("Sit-Up", E.BODYWEIGHT, B, listOf("Sit-ups"))
        v("Stability-Ball Crunch", E.STABILITY_BALL, B, listOf("Swiss ball crunch"))
        v("V-Up", E.BODYWEIGHT, I, listOf("V-ups"))
        v("Band Crunch", E.BAND, B)
        v("Medicine-Ball Sit-Up Throw", E.MED_BALL, I)
    }
    family(
        "Core", listOf("Rectus abdominis", "Hip flexors"), listOf("Obliques", "Forearms"), "Hip flexion", ISOLATION,
        "From a hang or support, raise the knees or straight legs by curling the pelvis up, then lower without swinging.",
        "Control the descent and avoid using momentum."
    ) {
        v("Hanging Knee Raise", E.BODYWEIGHT, I, listOf("Hanging knee raises"))
        v("Hanging Leg Raise", E.BODYWEIGHT, A, listOf("Hanging leg raises"))
        v("Captain's Chair Leg Raise", E.MACHINE, B, listOf("Captain's chair leg raises", "Captain's chair knee raise"), weighted = false)
        v("Toes-to-Bar", E.BODYWEIGHT, A, listOf("Toes to bar", "T2B"), groups = listOf("Calisthenics"))
        v("Lying Leg Raise", E.BODYWEIGHT, B, listOf("Leg raises"))
        v("Flutter Kick", E.BODYWEIGHT, B, listOf("Flutter kicks"), measure = "seconds")
        v("Scissor Kick", E.BODYWEIGHT, B, listOf("Scissor kicks"), measure = "seconds")
        v("Weighted Hanging Knee Raise", E.DUMBBELL, A)
        v("Mountain Climber", E.BODYWEIGHT, B, listOf("Mountain climbers"), measure = "seconds", mechanics = COMPOUND, groups = listOf("Calisthenics"))
    }
    family(
        "Core", listOf("Obliques", "Transverse abdominis"), listOf("Rectus abdominis", "Hip flexors"), "Rotation / anti-rotation", COMPOUND,
        "Brace the trunk and either rotate against resistance or resist being rotated, moving slowly and with control.",
        "Rotate through the upper back and hips together; do not force end-range twisting of the lower back."
    ) {
        v("Russian Twist", E.BODYWEIGHT, B, listOf("Russian twists"))
        v("Weighted Russian Twist", E.MED_BALL, I, listOf("Weighted Russian twists"))
        v("Cable Woodchopper", E.CABLE, B, listOf("Cable woodchoppers", "Woodchop"))
        v("Band Woodchopper", E.BAND, B)
        v("Medicine-Ball Woodchop", E.MED_BALL, B)
        v("Pallof Press", E.CABLE, B, listOf("Pallof presses", "Anti-rotation press"))
        v("Band Pallof Press", E.BAND, B)
        v("Landmine Rotation", E.LANDMINE, I, listOf("Landmine twist"))
        v("Medicine-Ball Rotational Throw", E.MED_BALL, I, listOf("Med ball side throw"))
        v("Side Bend", E.DUMBBELL, B, listOf("Dumbbell side bend"), mechanics = ISOLATION)
    }
    family(
        "Core", listOf("Transverse abdominis", "Rectus abdominis"), listOf("Obliques", "Glutes", "Shoulders"), "Anti-extension / bracing", ISOLATION,
        "Hold a rigid, straight body position with the abdominals and glutes braced, breathing steadily.",
        "Stop the set when the lower back starts to sag or arch.",
        alsoIn = listOf("Calisthenics")
    ) {
        v("Plank", E.BODYWEIGHT, B, listOf("Planks", "Forearm plank"), measure = "seconds")
        v("Weighted Plank", E.PLATE, I, listOf("Weighted planks"), measure = "seconds")
        v("Side Plank", E.BODYWEIGHT, B, listOf("Side planks"), measure = "seconds")
        v("RKC Plank", E.BODYWEIGHT, I, measure = "seconds")
        v("Plank Shoulder Tap", E.BODYWEIGHT, B)
        v("Body Saw", E.BODYWEIGHT, I, listOf("Plank saw"))
        v("Ab Wheel Rollout", E.AB_WHEEL, I, listOf("Ab-wheel rollout", "Ab-wheel rollouts", "Ab rollout"))
        v("Kneeling Ab-Wheel Rollout", E.AB_WHEEL, B)
        v("Barbell Rollout", E.BARBELL, I)
        v("Stability-Ball Rollout", E.STABILITY_BALL, B, listOf("Stability-ball rollouts", "Swiss ball rollout"))
        v("Stir the Pot", E.STABILITY_BALL, I)
        v("Dead Bug", E.BODYWEIGHT, B, listOf("Dead bugs"))
        v("Bird Dog", E.BODYWEIGHT, B, listOf("Bird dogs"))
        v("Hollow-Body Hold", E.BODYWEIGHT, I, listOf("Hollow-body holds", "Hollow hold"), measure = "seconds")
        v("Hollow-Body Rock", E.BODYWEIGHT, I)
        v("Suspension Trainer Pike", E.SUSPENSION, A, listOf("TRX pike"))
        v("Suspension Trainer Knee Tuck", E.SUSPENSION, I, listOf("TRX knee tuck"))
    }
}

internal fun MutableList<ExerciseInfo>.addFullBody() {
    family(
        "Full body", listOf("Glutes", "Hamstrings", "Spinal erectors"), listOf("Quadriceps", "Latissimus dorsi", "Trapezius", "Forearms"), "Hip hinge (from floor)", COMPOUND,
        "Set up with the bar over mid-foot, grip it, flatten the back and push the floor away until standing tall, then lower the bar along the legs.",
        "Brace before every rep, keep the bar close and never round the lower back; learn the lift with light loads first.",
        alsoIn = listOf("Back", "Hamstrings", "Glutes")
    ) {
        v("Conventional Deadlift", E.BARBELL, I, listOf("Deadlift", "Barbell deadlift"))
        v("Sumo Deadlift", E.BARBELL, I, listOf("Sumo deadlifts"), "Use a wide stance with hands inside the knees.")
        v("Trap-Bar Deadlift", E.TRAP_BAR, B, listOf("Hex-bar deadlift"))
        v("Deficit Deadlift", E.BARBELL, A)
        v("Rack Pull", E.BARBELL, I, listOf("Block pull"))
        v("Dumbbell Deadlift", E.DUMBBELL, B)
        v("Snatch-Grip Deadlift", E.BARBELL, A)
        v("Sandbag Deadlift", E.SANDBAG, I)
    }
    family(
        "Full body", listOf("Quadriceps", "Glutes", "Hamstrings", "Trapezius"), listOf("Shoulders", "Calves", "Core"), "Olympic lift / triple extension", COMPOUND,
        "Pull the bar from the floor or hang with an explosive extension of the hips, knees and ankles, then receive it in the rack, overhead or catch position.",
        "These are technical lifts: learn them with an empty bar or a coach and use bumper plates where possible.",
        alsoIn = listOf("Shoulders")
    ) {
        v("Clean and Jerk", E.BARBELL, A, listOf("Clean & jerk"))
        v("Power Clean", E.BARBELL, A, listOf("Barbell power clean"))
        v("Hang Clean", E.BARBELL, A, listOf("Hang power clean"))
        v("Squat Clean", E.BARBELL, A)
        v("Snatch", E.BARBELL, A, listOf("Barbell snatch", "Squat snatch"))
        v("Power Snatch", E.BARBELL, A)
        v("Hang Snatch", E.BARBELL, A)
        v("Clean Pull", E.BARBELL, I, listOf("Clean pulls"))
        v("Snatch Pull", E.BARBELL, I)
        v("High Pull", E.BARBELL, I, listOf("Barbell high pull"))
        v("Push Jerk", E.BARBELL, A)
        v("Split Jerk", E.BARBELL, A)
        v("Dumbbell Snatch", E.DUMBBELL, I, listOf("Single-arm dumbbell snatch"))
        v("Dumbbell Clean", E.DUMBBELL, I)
        v("Sandbag Clean", E.SANDBAG, I)
    }
    family(
        "Full body", listOf("Glutes", "Quadriceps", "Shoulders"), listOf("Triceps", "Core", "Hamstrings"), "Squat to press / complex", COMPOUND,
        "Link the lower-body and upper-body phases in one fluid movement, keeping the trunk braced throughout.",
        "These combinations raise heart rate quickly; choose loads that keep technique crisp."
    ) {
        v("Barbell Thruster", E.BARBELL, I, listOf("Thrusters", "Thruster"))
        v("Dumbbell Thruster", E.DUMBBELL, I)
        v("Kettlebell Thruster", E.KETTLEBELL, I)
        v("Wall Ball", E.MED_BALL, I, listOf("Wall balls", "Wall-ball shot"))
        v("Man Maker", E.DUMBBELL, A, listOf("Man makers"), "Push-up, renegade rows, clean and press with dumbbells in one rep.")
        v("Devil Press", E.DUMBBELL, A)
        v("Turkish Get-Up", E.KETTLEBELL, A, listOf("Turkish get-ups", "TGU"))
        v("Sandbag Shouldering", E.SANDBAG, I, listOf("Sandbag to shoulder"))
        v("Medicine-Ball Slam", E.MED_BALL, B, listOf("Med ball slam", "Ball slams"))
        v("Medicine-Ball Chest Pass", E.MED_BALL, B)
        v("Renegade Row", E.DUMBBELL, I, groups = listOf("Back", "Core"))
        v("Bear Crawl", E.BODYWEIGHT, B, listOf("Bear crawls"), measure = "seconds", groups = listOf("Calisthenics"))
        v("Inchworm", E.BODYWEIGHT, B, listOf("Inchworms", "Walkout"), groups = listOf("Calisthenics"))
        v("Weighted Burpee", E.VEST, A, listOf("Weighted burpees", "Dumbbell burpee"))
    }
    family(
        "Full body", listOf("Glutes", "Hamstrings"), listOf("Shoulders", "Core", "Forearms"), "Ballistic hip hinge", COMPOUND,
        "Hike the kettlebell back between the legs, then snap the hips forward to float it to chest height (or overhead for snatches/presses).",
        "Hinge, do not squat; keep the spine neutral and let the hips, not the arms, drive the bell."
    ) {
        v("Kettlebell Swing", E.KETTLEBELL, B, listOf("Kettlebell swings", "Russian swing"))
        v("Single-Arm Kettlebell Swing", E.KETTLEBELL, I)
        v("American Kettlebell Swing", E.KETTLEBELL, I, listOf("Overhead kettlebell swing"))
        v("Kettlebell Clean", E.KETTLEBELL, I)
        v("Kettlebell Clean and Press", E.KETTLEBELL, I, listOf("Kettlebell clean & press"))
        v("Kettlebell Snatch", E.KETTLEBELL, A, listOf("Kettlebell snatches"))
        v("Double Kettlebell Front Squat", E.KETTLEBELL, I)
        v("Kettlebell Windmill", E.KETTLEBELL, A, groups = listOf("Core"))
        v("Kettlebell Halo", E.KETTLEBELL, B, groups = listOf("Shoulders"), mechanics = ISOLATION)
    }
}

internal fun MutableList<ExerciseInfo>.addCalisthenics() {
    family(
        "Calisthenics", listOf("Latissimus dorsi", "Chest", "Triceps"), listOf("Core", "Forearms", "Shoulders"), "Advanced bodyweight skill", COMPOUND,
        "Build these skills through their progressions, holding or moving only as far as you can keep a rigid, controlled body line.",
        "High tendon and joint demands: progress gradually, warm up thoroughly and stop with joint pain."
    ) {
        v("Muscle-Up", E.BODYWEIGHT, A, listOf("Muscle-ups", "Bar muscle-up"))
        v("Ring Muscle-Up", E.RINGS, A)
        v("Jumping Muscle-Up", E.BODYWEIGHT, I, listOf("Muscle-up progression"))
        v("Human Flag", E.BODYWEIGHT, A, listOf("Human flags"), measure = "seconds")
        v("Tuck Human Flag", E.BODYWEIGHT, A, measure = "seconds")
        v("Front Lever", E.BODYWEIGHT, A, listOf("Front levers"), measure = "seconds")
        v("Tuck Front Lever", E.BODYWEIGHT, I, listOf("Front lever progression"), measure = "seconds")
        v("Front Lever Row", E.BODYWEIGHT, A)
        v("Back Lever", E.BODYWEIGHT, A, listOf("Back levers"), measure = "seconds")
        v("Tuck Back Lever", E.RINGS, I, measure = "seconds")
        v("Skin the Cat", E.RINGS, I)
        v("Full Planche", E.BODYWEIGHT, A, listOf("Planche"), measure = "seconds")
        v("Tuck Planche", E.BODYWEIGHT, A, listOf("Planche progressions"), measure = "seconds")
        v("Planche Lean", E.BODYWEIGHT, I, listOf("Planche lean hold"), measure = "seconds")
        v("Pseudo-Planche Push-Up", E.BODYWEIGHT, A)
        v("L-Sit", E.BODYWEIGHT, I, listOf("L-sits", "L-sit hold"), measure = "seconds", groups = listOf("Core"))
        v("Tuck L-Sit", E.BODYWEIGHT, B, measure = "seconds", groups = listOf("Core"))
        v("Ring L-Sit", E.RINGS, A, measure = "seconds", groups = listOf("Core"))
        v("V-Sit", E.BODYWEIGHT, A, measure = "seconds", groups = listOf("Core"))
        v("Ring Support Hold", E.RINGS, I, listOf("Ring exercises"), measure = "seconds")
        v("Dragon Flag", E.BODYWEIGHT, A, groups = listOf("Core"))
        v("Crow Pose Hold", E.BODYWEIGHT, I, listOf("Frog stand"), measure = "seconds")
        v("Suspension Trainer Atomic Push-Up", E.SUSPENSION, A, listOf("Suspension trainer exercises"))
        v("Suspension Trainer Y-Fly", E.SUSPENSION, I, groups = listOf("Shoulders"))
        v("Suspension Trainer Lunge", E.SUSPENSION, B, groups = listOf("Quadriceps"))
    }
}
