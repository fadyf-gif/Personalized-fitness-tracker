package com.fady.fitness.shared

import com.fady.fitness.shared.Difficulty.ADVANCED as A
import com.fady.fitness.shared.Difficulty.BEGINNER as B
import com.fady.fitness.shared.Difficulty.INTERMEDIATE as I
import com.fady.fitness.shared.Equipment as E

private const val COMPOUND = "Compound"
private const val ISOLATION = "Isolation"

internal fun MutableList<ExerciseInfo>.addChest() {
    family(
        "Chest", listOf("Pectoralis major"), listOf("Anterior deltoids", "Triceps"), "Horizontal push", COMPOUND,
        "Lie on a flat bench with feet planted and shoulder blades pulled back. Lower the load under control to the mid-chest, then press back up to straight arms.",
        "Use a spotter or safety arms for heavy sets, keep the wrists stacked over the elbows and avoid bouncing the load off the chest."
    ) {
        v("Barbell Bench Press", E.BARBELL, I, listOf("Flat bench press", "Bench press"))
        v("Barbell Incline Bench Press", E.BARBELL, I, listOf("Incline barbell bench press", "Incline bench press"), "Set the bench to 30–45° to bias the upper chest.")
        v("Barbell Decline Bench Press", E.BARBELL, I, listOf("Decline barbell bench press", "Decline bench press"), "Secure the legs on a decline bench and lower the bar to the lower chest.")
        v("Dumbbell Bench Press", E.DUMBBELL, B, listOf("DB bench press", "Flat dumbbell press"), "Dumbbells allow a slightly deeper range and independent arms.")
        v("Dumbbell Incline Bench Press", E.DUMBBELL, B, listOf("Incline dumbbell press", "Incline DB press"), "Use a 30–45° incline.")
        v("Dumbbell Decline Press", E.DUMBBELL, I, listOf("Decline dumbbell press"))
        v("Smith Machine Bench Press", E.SMITH, B, listOf("Smith bench press"), "The fixed bar path removes balance demands.")
        v("Smith Machine Incline Press", E.SMITH, B, listOf("Smith incline bench press"))
        v("Machine Chest Press", E.MACHINE, B, listOf("Seated chest press", "Chest press machine"), "Adjust the seat so the handles line up with mid-chest.")
        v("Incline Machine Chest Press", E.MACHINE, B, listOf("Incline chest press machine"))
        v("Floor Press", E.BARBELL, I, listOf("Barbell floor press"), "Lie on the floor; the shortened range stops when the upper arms touch the ground.")
        v("Dumbbell Floor Press", E.DUMBBELL, B)
        v("Kettlebell Floor Press", E.KETTLEBELL, B)
        v("Landmine Press", E.LANDMINE, B, listOf("Standing landmine chest press"), "Press the end of a landmine bar up and forward from the chest.")
        v("Resistance-Band Chest Press", E.BAND, B, listOf("Band chest press"), "Anchor the band behind you at chest height and press forward.")
        v("Cable Chest Press", E.CABLE, B, listOf("Standing cable press"))
        v("Svend Press", E.PLATE, B, listOf("Plate squeeze press"), "Squeeze two plates together and press them straight out from the chest.", mechanics = ISOLATION)
    }
    family(
        "Chest", listOf("Pectoralis major"), listOf("Anterior deltoids", "Biceps (stabiliser)"), "Horizontal adduction", ISOLATION,
        "With a slight, fixed bend in the elbows, open the arms wide until a stretch is felt across the chest, then bring the hands together in an arc.",
        "Keep the elbow angle constant, stay in a pain-free shoulder range and avoid overstretching at the bottom."
    ) {
        v("Dumbbell Fly", E.DUMBBELL, B, listOf("Flat dumbbell fly", "Dumbbell flye"))
        v("Incline Dumbbell Fly", E.DUMBBELL, B, listOf("Incline dumbbell flye"))
        v("Decline Dumbbell Fly", E.DUMBBELL, I)
        v("Cable Chest Fly", E.CABLE, B, listOf("Cable crossover", "Cable fly"))
        v("High-to-Low Cable Fly", E.CABLE, B, listOf("High cable crossover"), "Set pulleys high and sweep down toward the hips to bias the lower chest.")
        v("Low-to-High Cable Fly", E.CABLE, B, listOf("Low cable crossover"), "Set pulleys low and sweep up to eye level to bias the upper chest.")
        v("Pec Deck Fly", E.MACHINE, B, listOf("Pec deck", "Machine fly", "Butterfly machine"))
        v("Resistance-Band Chest Fly", E.BAND, B, listOf("Band fly"))
        v("Ring Fly", E.RINGS, A, listOf("Gymnastic ring fly"), "Lean into rings from a push-up position and let the arms open under control.")
        v("Suspension Trainer Chest Fly", E.SUSPENSION, I, listOf("TRX chest fly"))
    }
    family(
        "Chest", listOf("Pectoralis major", "Triceps"), listOf("Anterior deltoids", "Core"), "Horizontal push", COMPOUND,
        "Start in a high plank with hands under the shoulders and body in a straight line. Lower the chest toward the floor, then press back up.",
        "Brace the abdominals so the hips do not sag, and regress to an incline if you cannot keep a straight body line.",
        alsoIn = listOf("Calisthenics")
    ) {
        v("Push-Up", E.BODYWEIGHT, B, listOf("Push-ups", "Press-up"))
        v("Knee Push-Up", E.BODYWEIGHT, B, listOf("Kneeling push-up"), "Regression: pivot from the knees.")
        v("Incline Push-Up", E.BODYWEIGHT, B, listOf("Incline push-ups", "Elevated-hands push-up"), "Regression: hands on a bench or box.")
        v("Decline Push-Up", E.BODYWEIGHT, I, listOf("Decline push-ups", "Feet-elevated push-up"), "Progression: feet on a bench.")
        v("Wide-Grip Push-Up", E.BODYWEIGHT, B, listOf("Wide-grip push-ups", "Wide push-up"))
        v("Close-Grip Push-Up", E.BODYWEIGHT, I, listOf("Close-grip push-ups", "Narrow push-up"))
        v("Archer Push-Up", E.BODYWEIGHT, A, listOf("Archer push-ups"), "Shift your weight to one arm while the other stays straight.")
        v("One-Arm Push-Up", E.BODYWEIGHT, A, listOf("Single-arm push-up"))
        v("Clapping Push-Up", E.BODYWEIGHT, A, listOf("Plyometric push-up", "Plyo push-up"))
        v("Weighted Push-Up", E.PLATE, I, listOf("Weighted push-ups", "Plate-loaded push-up"), "Place a plate on the upper back or wear a vest.")
        v("Weighted-Vest Push-Up", E.VEST, I, listOf("Vest push-up"))
        v("Band-Resisted Push-Up", E.BAND, I, listOf("Banded push-up"))
        v("Ring Push-Up", E.RINGS, I, listOf("Ring push-ups"), "The unstable rings increase stabiliser demand.")
        v("Suspension Trainer Push-Up", E.SUSPENSION, I, listOf("TRX push-up"))
        v("Stability-Ball Push-Up", E.STABILITY_BALL, I, listOf("Swiss ball push-up"))
        v("Medicine-Ball Push-Up", E.MED_BALL, I, listOf("Med ball push-up"))
        v("Deficit Push-Up", E.BODYWEIGHT, I, listOf("Push-up on handles"))
    }
    family(
        "Chest", listOf("Pectoralis major (lower)", "Triceps"), listOf("Anterior deltoids"), "Vertical push", COMPOUND,
        "Support yourself on parallel bars with straight arms, lean the torso forward, lower until the shoulders are slightly below the elbows, then press up.",
        "Stop above any range that pinches the front of the shoulder; use an assisted machine or band until you can control the descent.",
        alsoIn = listOf("Triceps", "Calisthenics")
    ) {
        v("Chest Dip", E.BODYWEIGHT, I, listOf("Chest dips", "Forward-lean dip"))
        v("Weighted Dip", E.BODYWEIGHT, A, listOf("Weighted dips", "Weighted chest dip"), "Add load with a dip belt or vest.", weighted = true)
        v("Assisted Dip Machine", E.MACHINE, B, listOf("Assisted dip"))
        v("Band-Assisted Dip", E.BAND, B, weighted = false)
        v("Ring Dip", E.RINGS, A, listOf("Ring dips"))
        v("Parallel-Bar Dip", E.BODYWEIGHT, I, listOf("Parallel-bar dips", "Triceps dip", "Upright dip"), "Keep the torso upright to bias the triceps.")
        v("Machine Dip", E.MACHINE, B, listOf("Seated dip machine"))
    }
}

internal fun MutableList<ExerciseInfo>.addBack() {
    family(
        "Back", listOf("Latissimus dorsi", "Rhomboids", "Middle trapezius"), listOf("Rear deltoids", "Biceps", "Spinal erectors"), "Horizontal pull", COMPOUND,
        "Hinge or brace in position, keep a neutral spine and pull the handle(s) toward the lower ribs by driving the elbows back, then return under control.",
        "Keep the back flat and avoid jerking the load with the lower back; reduce the weight if the torso rises during the set."
    ) {
        v("Barbell Bent-Over Row", E.BARBELL, I, listOf("Bent-over row", "Barbell row"))
        v("Pendlay Row", E.BARBELL, A, listOf("Dead-stop row"), "Each rep starts from the floor with the torso near parallel.")
        v("Reverse-Grip Barbell Row", E.BARBELL, I, listOf("Underhand barbell row", "Yates row"))
        v("T-Bar Row", E.LANDMINE, I, listOf("Landmine row"))
        v("Chest-Supported Row", E.DUMBBELL, B, listOf("Incline dumbbell row", "Chest-supported dumbbell row"))
        v("Chest-Supported Machine Row", E.MACHINE, B, listOf("Chest-supported T-bar machine"))
        v("One-Arm Dumbbell Row", E.DUMBBELL, B, listOf("Dumbbell single-arm row", "Single-arm dumbbell row", "One-arm row"))
        v("Dumbbell Bent-Over Row", E.DUMBBELL, B, listOf("Two-arm dumbbell row"))
        v("Kettlebell Row", E.KETTLEBELL, B, listOf("Single-arm kettlebell row"))
        v("Seal Row", E.BARBELL, I, listOf("Bench-supported barbell row"))
        v("Seated Cable Row", E.CABLE, B, listOf("Cable row", "Low row"))
        v("Close-Grip Seated Cable Row", E.CABLE, B, listOf("Close-grip cable row", "V-handle cable row"))
        v("Wide-Grip Seated Cable Row", E.CABLE, B, listOf("Wide-grip cable row"), "A wide bar shifts work toward the upper back and rear delts.")
        v("Single-Arm Cable Row", E.CABLE, B)
        v("Machine Row", E.MACHINE, B, listOf("Seated row machine", "Plate-loaded row"))
        v("Smith Machine Row", E.SMITH, B, listOf("Smith bent-over row"))
        v("Resistance-Band Row", E.BAND, B, listOf("Resistance-band rows", "Band row"))
        v("Sandbag Row", E.SANDBAG, I)
        v("Meadows Row", E.LANDMINE, A, listOf("Landmine single-arm row"))
    }
    family(
        "Back", listOf("Latissimus dorsi"), listOf("Biceps", "Rear deltoids", "Lower trapezius"), "Vertical pull", COMPOUND,
        "Sit or hang with the arms overhead, pull the elbows down toward the ribs until the bar or handles reach the upper chest, then return to a full stretch.",
        "Avoid pulling behind the neck and do not swing the torso to move the load."
    ) {
        v("Lat Pulldown", E.CABLE, B, listOf("Cable pulldown"))
        v("Wide-Grip Lat Pulldown", E.CABLE, B, listOf("Wide pulldown"))
        v("Close-Grip Lat Pulldown", E.CABLE, B, listOf("V-bar pulldown", "Close-grip pulldown"))
        v("Reverse-Grip Lat Pulldown", E.CABLE, B, listOf("Underhand pulldown", "Supinated pulldown"))
        v("Single-Arm Lat Pulldown", E.CABLE, B, listOf("One-arm cable pulldown"))
        v("Machine Lat Pulldown", E.MACHINE, B, listOf("Plate-loaded pulldown"))
        v("Resistance-Band Pulldown", E.BAND, B, listOf("Resistance-band pulldowns", "Band lat pulldown"))
        v("Kneeling Single-Arm Band Pulldown", E.BAND, B)
    }
    family(
        "Back", listOf("Latissimus dorsi"), listOf("Biceps", "Forearms", "Core"), "Vertical pull", COMPOUND,
        "Hang from the bar with straight arms, pull the chest toward the bar until the chin clears it, then lower to a full hang.",
        "Lower under control, avoid kipping unless trained for it, and use assistance until you can complete clean reps.",
        alsoIn = listOf("Calisthenics")
    ) {
        v("Pull-Up", E.BODYWEIGHT, I, listOf("Pull-ups", "Overhand pull-up"))
        v("Chin-Up", E.BODYWEIGHT, I, listOf("Chin-ups", "Underhand pull-up"), "Palms face you, which increases biceps involvement.", groups = listOf("Biceps"))
        v("Neutral-Grip Pull-Up", E.BODYWEIGHT, I, listOf("Neutral-grip pull-ups", "Hammer-grip pull-up"))
        v("Wide-Grip Pull-Up", E.BODYWEIGHT, A, listOf("Wide-grip pull-ups"))
        v("Assisted Pull-Up", E.MACHINE, B, listOf("Assisted pull-ups", "Assisted pull-up machine"), weighted = false)
        v("Band-Assisted Pull-Up", E.BAND, B, listOf("Banded pull-up"), weighted = false)
        v("Negative Pull-Up", E.BODYWEIGHT, B, listOf("Eccentric pull-up"), "Jump to the top and lower slowly for 3–5 seconds.")
        v("Weighted Pull-Up", E.BODYWEIGHT, A, listOf("Weighted pull-ups"), "Add load with a dip belt or vest.", weighted = true)
        v("Weighted Chin-Up", E.BODYWEIGHT, A, weighted = true, groups = listOf("Biceps"))
        v("Ring Pull-Up", E.RINGS, A)
        v("L-Sit Pull-Up", E.BODYWEIGHT, A)
        v("Archer Pull-Up", E.BODYWEIGHT, A)
        v("Towel Pull-Up", E.BODYWEIGHT, A, listOf("Towel pull-ups"), "Hang from towels draped over the bar to challenge grip.", groups = listOf("Forearms"))
        v("Scapular Pull-Up", E.BODYWEIGHT, B, listOf("Scap pull-up"), "Keep arms straight and only depress the shoulder blades.", mechanics = ISOLATION)
    }
    family(
        "Back", listOf("Latissimus dorsi", "Rhomboids"), listOf("Biceps", "Core"), "Horizontal pull", COMPOUND,
        "Hang under a bar, rings or straps with the body straight and heels on the floor, pull the chest to the handles, then lower.",
        "Keep the hips in line with the shoulders; raise the handles or bend the knees to make it easier.",
        alsoIn = listOf("Calisthenics")
    ) {
        v("Inverted Row", E.BODYWEIGHT, B, listOf("Inverted rows", "Australian pull-up", "Australian pull-ups", "Bodyweight row"))
        v("Feet-Elevated Inverted Row", E.BODYWEIGHT, I)
        v("Ring Row", E.RINGS, B, listOf("Ring rows"))
        v("Suspension Trainer Row", E.SUSPENSION, B, listOf("TRX row"))
    }
    family(
        "Back", listOf("Latissimus dorsi"), listOf("Triceps (long head)", "Rear deltoids"), "Shoulder extension", ISOLATION,
        "With straight arms, pull the handle from eye level down to the thighs in an arc, squeezing the lats, then return.",
        "Keep a slight bend at the elbows and avoid rounding the lower back."
    ) {
        v("Straight-Arm Cable Pulldown", E.CABLE, B, listOf("Straight-arm pulldown", "Lat prayer"))
        v("Dumbbell Pullover", E.DUMBBELL, I, listOf("Bench pullover"), "Lie across a bench and lower one dumbbell behind the head.")
        v("Band Straight-Arm Pulldown", E.BAND, B)
        v("Machine Pullover", E.MACHINE, B)
    }
    family(
        "Back", listOf("Spinal erectors"), listOf("Glutes", "Hamstrings"), "Hip hinge / spinal extension", COMPOUND,
        "Set the hips against the pad, hinge forward with a neutral spine, then extend until the body forms a straight line.",
        "Do not hyperextend at the top; move slowly and keep the movement pain-free.",
        alsoIn = listOf("Core")
    ) {
        v("Back Extension", E.BODYWEIGHT, B, listOf("Back extensions", "Hyperextension", "45-degree back extension"))
        v("Weighted Back Extension", E.PLATE, I, listOf("Weighted back extensions"))
        v("Reverse Hyperextension", E.MACHINE, I, listOf("Reverse hyper"))
        v("Superman Hold", E.BODYWEIGHT, B, listOf("Prone superman"), measure = "seconds")
    }
    family(
        "Back", listOf("Upper trapezius"), listOf("Levator scapulae", "Forearms"), "Scapular elevation", ISOLATION,
        "Hold the load at arm's length and shrug the shoulders straight up toward the ears, pause, then lower.",
        "Avoid rolling the shoulders and keep the neck neutral.",
        alsoIn = listOf("Shoulders")
    ) {
        v("Barbell Shrug", E.BARBELL, B, listOf("Barbell shrugs"))
        v("Dumbbell Shrug", E.DUMBBELL, B, listOf("Dumbbell shrugs"))
        v("Cable Shrug", E.CABLE, B, listOf("Cable shrugs"))
        v("Trap-Bar Shrug", E.TRAP_BAR, B)
        v("Smith Machine Shrug", E.SMITH, B)
        v("Machine Shrug", E.MACHINE, B)
        v("Kettlebell Shrug", E.KETTLEBELL, B)
    }
}

internal fun MutableList<ExerciseInfo>.addShoulders() {
    family(
        "Shoulders", listOf("Anterior deltoids", "Lateral deltoids"), listOf("Triceps", "Upper trapezius", "Core"), "Vertical push", COMPOUND,
        "Start with the load at shoulder height, brace the trunk and press straight overhead until the arms lock out, then lower to the start.",
        "Avoid excessive lower-back arching; keep the ribs down and the press path close to the face."
    ) {
        v("Barbell Overhead Press", E.BARBELL, I, listOf("Overhead press", "Military press", "Standing barbell press", "OHP"))
        v("Seated Barbell Shoulder Press", E.BARBELL, I, listOf("Seated military press"))
        v("Push Press", E.BARBELL, A, listOf("Barbell push press"), "A short leg dip drives the bar overhead.", groups = listOf("Full body"))
        v("Dumbbell Shoulder Press", E.DUMBBELL, B, listOf("Standing dumbbell press"))
        v("Seated Dumbbell Shoulder Press", E.DUMBBELL, B, listOf("Seated dumbbell press"))
        v("Arnold Press", E.DUMBBELL, I, listOf("Arnold dumbbell press"), "Start palms facing you and rotate to palms forward while pressing.")
        v("Single-Arm Dumbbell Press", E.DUMBBELL, I)
        v("Machine Shoulder Press", E.MACHINE, B, listOf("Shoulder press machine"))
        v("Smith Machine Shoulder Press", E.SMITH, B, listOf("Smith overhead press"))
        v("Kettlebell Overhead Press", E.KETTLEBELL, I, listOf("Kettlebell press"))
        v("Bottoms-Up Kettlebell Press", E.KETTLEBELL, A)
        v("Landmine Shoulder Press", E.LANDMINE, B, listOf("Half-kneeling landmine press"))
        v("Resistance-Band Shoulder Press", E.BAND, B, listOf("Band overhead press", "Resistance-band shoulder exercises"))
        v("Cable Overhead Press", E.CABLE, B)
        v("Sandbag Overhead Press", E.SANDBAG, I)
        v("Z Press", E.BARBELL, A, listOf("Seated floor overhead press"))
    }
    family(
        "Shoulders", listOf("Anterior deltoids", "Triceps"), listOf("Upper trapezius", "Core"), "Vertical push", COMPOUND,
        "From an inverted position, lower the head toward the floor between the hands and press back up.",
        "Progress slowly, keep the elbows at about 45° and avoid loading the neck.",
        alsoIn = listOf("Calisthenics")
    ) {
        v("Pike Push-Up", E.BODYWEIGHT, I, listOf("Pike push-ups"))
        v("Feet-Elevated Pike Push-Up", E.BODYWEIGHT, I, listOf("Box pike push-up"))
        v("Wall Handstand Push-Up", E.BODYWEIGHT, A, listOf("Handstand push-up", "Handstand push-ups", "HSPU"))
        v("Freestanding Handstand Push-Up", E.BODYWEIGHT, A)
        v("Wall Walk", E.BODYWEIGHT, I, listOf("Wall walks"))
        v("Handstand Hold", E.BODYWEIGHT, A, listOf("Wall handstand hold"), measure = "seconds", mechanics = ISOLATION)
    }
    family(
        "Shoulders", listOf("Lateral deltoids"), listOf("Upper trapezius", "Supraspinatus"), "Shoulder abduction", ISOLATION,
        "With a slight bend at the elbows, raise the arms out to the side to shoulder height, pause, then lower slowly.",
        "Lead with the elbows, avoid shrugging, and use a light load you can control."
    ) {
        v("Dumbbell Lateral Raise", E.DUMBBELL, B, listOf("Dumbbell lateral raises", "Side raise", "Lateral raise"))
        v("Seated Dumbbell Lateral Raise", E.DUMBBELL, B)
        v("Leaning Lateral Raise", E.DUMBBELL, I, listOf("Leaning lateral raises", "Leaning single-arm lateral raise"))
        v("Cable Lateral Raise", E.CABLE, B, listOf("Cable lateral raises"))
        v("Behind-the-Back Cable Lateral Raise", E.CABLE, I)
        v("Machine Lateral Raise", E.MACHINE, B, listOf("Machine lateral raises"))
        v("Resistance-Band Lateral Raise", E.BAND, B, listOf("Band lateral raise"))
        v("Plate Lateral Raise", E.PLATE, B)
        v("Kettlebell Lateral Raise", E.KETTLEBELL, B)
        v("Lu Raise", E.PLATE, I, listOf("Lu raises"), "Raise light plates out to the side and all the way overhead.")
    }
    family(
        "Shoulders", listOf("Anterior deltoids"), listOf("Upper pectoralis", "Serratus anterior"), "Shoulder flexion", ISOLATION,
        "With straight arms, raise the load in front of the body to eye level, then lower under control.",
        "Avoid swinging the torso; keep the core braced."
    ) {
        v("Front Raise", E.DUMBBELL, B, listOf("Front raises"))
        v("Dumbbell Front Raise", E.DUMBBELL, B, listOf("Dumbbell front raises", "Alternating front raise"))
        v("Barbell Front Raise", E.BARBELL, B)
        v("Cable Front Raise", E.CABLE, B, listOf("Cable front raises"))
        v("Plate Front Raise", E.PLATE, B, listOf("Plate front raises", "Steering-wheel plate raise"))
        v("Resistance-Band Front Raise", E.BAND, B)
        v("Incline Y Raise", E.DUMBBELL, B, listOf("Y raise", "Prone Y raise"), "Lie face down on an incline and raise the arms into a Y shape.")
    }
    family(
        "Shoulders", listOf("Posterior deltoids"), listOf("Rhomboids", "Middle trapezius", "Infraspinatus"), "Horizontal abduction", ISOLATION,
        "With a slight bend in the elbows, open the arms out to the sides behind the line of the body, squeeze, then return.",
        "Use light loads and avoid using momentum or shrugging.",
        alsoIn = listOf("Back")
    ) {
        v("Rear Delt Fly", E.DUMBBELL, B, listOf("Rear deltoid fly", "Reverse fly"))
        v("Bent-Over Dumbbell Raise", E.DUMBBELL, B, listOf("Bent-over dumbbell raises", "Bent-over rear delt raise"))
        v("Reverse Pec Deck", E.MACHINE, B, listOf("Reverse machine fly", "Rear delt machine"))
        v("Cable Rear Delt Fly", E.CABLE, B, listOf("Cable reverse fly", "Cable rear delt raise"))
        v("Resistance-Band Pull-Apart", E.BAND, B, listOf("Band pull-apart"))
        v("Face Pull", E.CABLE, B, listOf("Face pulls", "Cable face pull"), "Pull a rope toward the face with elbows high and rotate the hands back.", mechanics = COMPOUND)
        v("Band Face Pull", E.BAND, B)
        v("Prone Rear Delt Raise", E.DUMBBELL, B, listOf("Chest-supported rear delt raise"))
    }
    family(
        "Shoulders", listOf("Lateral deltoids", "Upper trapezius"), listOf("Biceps"), "Vertical pull", COMPOUND,
        "Hold the load in front of the thighs and pull it up close to the body, leading with the elbows, to lower-chest height.",
        "Stop at about chest height and use a wider grip if you feel shoulder pinching."
    ) {
        v("Upright Row", E.BARBELL, I, listOf("Upright rows", "Barbell upright row"))
        v("Dumbbell Upright Row", E.DUMBBELL, B)
        v("Cable Upright Row", E.CABLE, B)
        v("Kettlebell Upright Row", E.KETTLEBELL, B)
    }
    family(
        "Shoulders", listOf("Rotator cuff"), listOf("Posterior deltoids"), "Shoulder rotation", ISOLATION,
        "Keep the elbow tucked at 90° and rotate the forearm outward (or inward) against resistance, then return slowly.",
        "Use very light resistance and slow tempo; this is a stability exercise, not a strength test."
    ) {
        v("Cable External Rotation", E.CABLE, B, listOf("Cable shoulder external rotation"))
        v("Band External Rotation", E.BAND, B, listOf("Resistance-band external rotation"))
        v("Side-Lying Dumbbell External Rotation", E.DUMBBELL, B)
        v("Cable Internal Rotation", E.CABLE, B)
        v("Cuban Press", E.DUMBBELL, I)
    }
}

internal fun MutableList<ExerciseInfo>.addBiceps() {
    family(
        "Biceps", listOf("Biceps brachii"), listOf("Brachialis", "Brachioradialis"), "Elbow flexion", ISOLATION,
        "Keep the upper arms still at your sides and curl the load toward the shoulders, squeeze, then lower to straight arms.",
        "Avoid swinging the torso; lower slowly and keep the wrists neutral."
    ) {
        v("Barbell Biceps Curl", E.BARBELL, B, listOf("Barbell curl", "Barbell curls"))
        v("EZ-Bar Curl", E.EZ_BAR, B, listOf("EZ-bar curls", "EZ curl"))
        v("Dumbbell Biceps Curl", E.DUMBBELL, B, listOf("Dumbbell curl", "Dumbbell curls"))
        v("Alternating Dumbbell Curl", E.DUMBBELL, B, listOf("Alternating dumbbell curls"))
        v("Incline Dumbbell Curl", E.DUMBBELL, I, listOf("Incline dumbbell curls"), "Sit back on an incline bench to lengthen the biceps.")
        v("Preacher Curl", E.EZ_BAR, B, listOf("Preacher curls", "EZ-bar preacher curl"))
        v("Dumbbell Preacher Curl", E.DUMBBELL, B)
        v("Machine Preacher Curl", E.MACHINE, B, listOf("Machine biceps curl", "Machine biceps curls"))
        v("Concentration Curl", E.DUMBBELL, B, listOf("Concentration curls"))
        v("Spider Curl", E.DUMBBELL, I, listOf("Spider curls"), "Lie chest-down on an incline bench and curl with arms hanging vertically.")
        v("Cable Biceps Curl", E.CABLE, B, listOf("Cable curl", "Cable curls"))
        v("High Cable Curl", E.CABLE, I, listOf("High cable curls", "Overhead cable curl"))
        v("Bayesian Curl", E.CABLE, I, listOf("Bayesian curls", "Behind-the-body cable curl"))
        v("Drag Curl", E.BARBELL, I)
        v("Resistance-Band Curl", E.BAND, B, listOf("Resistance-band curls", "Band curl"))
        v("Kettlebell Curl", E.KETTLEBELL, B)
        v("Suspension Trainer Biceps Curl", E.SUSPENSION, B, listOf("TRX biceps curl"))
        v("Ring Biceps Curl", E.RINGS, I)
        v("Sandbag Curl", E.SANDBAG, I)
    }
    family(
        "Biceps", listOf("Brachialis", "Brachioradialis"), listOf("Biceps brachii"), "Elbow flexion (neutral grip)", ISOLATION,
        "Hold the load with palms facing each other and curl toward the shoulder without rotating the wrist.",
        "Keep the elbows pinned and avoid swinging.",
        alsoIn = listOf("Forearms")
    ) {
        v("Hammer Curl", E.DUMBBELL, B, listOf("Hammer curls", "Dumbbell hammer curl"))
        v("Cross-Body Hammer Curl", E.DUMBBELL, B, listOf("Cross-body hammer curls"))
        v("Rope Hammer Curl", E.CABLE, B, listOf("Cable hammer curl"))
        v("Reverse Curl", E.EZ_BAR, B, listOf("Reverse curls", "Reverse-grip curl", "Reverse barbell curl"), "Palms face down.")
        v("Zottman Curl", E.DUMBBELL, I, listOf("Zottman curls"), "Curl up with palms up, rotate and lower with palms down.")
    }
}

internal fun MutableList<ExerciseInfo>.addTriceps() {
    family(
        "Triceps", listOf("Triceps brachii"), listOf("Anconeus"), "Elbow extension", ISOLATION,
        "Keep the upper arms fixed and extend the elbows fully against the resistance, then return slowly.",
        "Keep the elbows still and use a load you can lower with control; stop if the elbow joint hurts."
    ) {
        v("Cable Triceps Pushdown", E.CABLE, B, listOf("Cable pushdown", "Cable pushdowns", "Triceps pushdown"))
        v("Rope Triceps Pushdown", E.CABLE, B, listOf("Rope pushdown", "Rope pushdowns"))
        v("Straight-Bar Pushdown", E.CABLE, B, listOf("Straight-bar pushdowns"))
        v("Reverse-Grip Pushdown", E.CABLE, B, listOf("Reverse-grip pushdowns", "Underhand pushdown"))
        v("Single-Arm Cable Pushdown", E.CABLE, B)
        v("Overhead Cable Triceps Extension", E.CABLE, B, listOf("Overhead cable extensions", "Cable overhead extension"))
        v("Overhead Triceps Extension", E.DUMBBELL, B, listOf("Dumbbell overhead extensions", "Dumbbell overhead triceps extension"))
        v("Single-Arm Overhead Extension", E.DUMBBELL, B, listOf("Single-arm overhead extensions"))
        v("Skull Crusher", E.BARBELL, I, listOf("Lying triceps extension", "Skull crushers"))
        v("EZ-Bar Skull Crusher", E.EZ_BAR, I, listOf("EZ-bar skull crushers"))
        v("Dumbbell Skull Crusher", E.DUMBBELL, I, listOf("Dumbbell skull crushers"))
        v("Dumbbell Kickback", E.DUMBBELL, B, listOf("Triceps kickback", "Triceps kickbacks"))
        v("Cable Kickback (Triceps)", E.CABLE, B, listOf("Cable triceps kickback"))
        v("Machine Triceps Extension", E.MACHINE, B, listOf("Machine triceps extensions"))
        v("Resistance-Band Triceps Extension", E.BAND, B, listOf("Resistance-band triceps extensions", "Band pushdown"))
        v("Tate Press", E.DUMBBELL, I)
        v("Suspension Trainer Triceps Extension", E.SUSPENSION, I, listOf("TRX triceps extension"))
        v("Bodyweight Triceps Extension", E.BODYWEIGHT, I, listOf("Bar triceps extension"))
    }
    family(
        "Triceps", listOf("Triceps brachii"), listOf("Pectoralis major", "Anterior deltoids"), "Horizontal push", COMPOUND,
        "Use a narrower grip than a normal press and keep the elbows close to the body as you lower and press the load.",
        "Grip about shoulder-width; very narrow grips stress the wrists.",
        alsoIn = listOf("Chest")
    ) {
        v("Close-Grip Bench Press", E.BARBELL, I, listOf("Close-grip barbell bench press"))
        v("JM Press", E.BARBELL, A, listOf("JM presses"))
        v("Close-Grip Smith Press", E.SMITH, B)
        v("Diamond Push-Up", E.BODYWEIGHT, I, listOf("Diamond push-ups", "Triangle push-up"), groups = listOf("Calisthenics"))
        v("Bench Dip", E.BODYWEIGHT, B, listOf("Bench dips", "Chair dip"), "Hands on a bench behind you; bend the knees to make it easier.")
        v("Weighted Bench Dip", E.PLATE, I)
        v("Close-Grip Dumbbell Press", E.DUMBBELL, B, listOf("Crush press"))
    }
}

internal fun MutableList<ExerciseInfo>.addForearms() {
    family(
        "Forearms", listOf("Wrist flexors", "Wrist extensors"), listOf("Brachioradialis"), "Wrist flexion / extension", ISOLATION,
        "Rest the forearms on a bench or thighs and move only the wrists through a full range, then lower slowly.",
        "Use light loads and slow reps; stop with sharp wrist pain."
    ) {
        v("Wrist Curl", E.BARBELL, B, listOf("Wrist curls", "Barbell wrist curl"))
        v("Dumbbell Wrist Curl", E.DUMBBELL, B)
        v("Reverse Wrist Curl", E.BARBELL, B, listOf("Reverse wrist curls", "Wrist extension"))
        v("Dumbbell Reverse Wrist Curl", E.DUMBBELL, B)
        v("Behind-the-Back Wrist Curl", E.BARBELL, B, listOf("Behind-the-back wrist curls"))
        v("Cable Wrist Curl", E.CABLE, B)
        v("Wrist Roller", E.NONE, B, listOf("Wrist roller exercises", "Forearm roller"), weighted = true)
        v("Band Wrist Extension", E.BAND, B)
    }
    family(
        "Forearms", listOf("Finger flexors", "Grip"), listOf("Upper trapezius", "Core"), "Grip / loaded carry", COMPOUND,
        "Hold the implement with a firm grip, stand tall and either walk or hold for time.",
        "Keep the shoulders packed and the torso upright; put the load down before your grip fails completely.",
        alsoIn = listOf("Full body")
    ) {
        v("Farmer's Carry", E.DUMBBELL, B, listOf("Farmer's carries", "Farmer's walk", "Farmers walk"), measure = "seconds")
        v("Trap-Bar Farmer's Carry", E.TRAP_BAR, I, measure = "seconds")
        v("Kettlebell Farmer's Carry", E.KETTLEBELL, B, measure = "seconds")
        v("Suitcase Carry", E.DUMBBELL, B, listOf("Suitcase carries", "Single-arm carry"), "Carry a load in one hand while resisting side bend.", measure = "seconds", groups = listOf("Core"))
        v("Sandbag Carry", E.SANDBAG, I, listOf("Sandbag carries", "Bear-hug carry"), measure = "seconds")
        v("Overhead Carry", E.KETTLEBELL, I, listOf("Waiter's walk"), measure = "seconds", groups = listOf("Shoulders"))
        v("Dead Hang", E.BODYWEIGHT, B, listOf("Dead hangs", "Bar hang"), measure = "seconds", mechanics = ISOLATION, groups = listOf("Calisthenics"))
        v("Plate Pinch", E.PLATE, B, listOf("Plate pinches", "Pinch grip hold"), measure = "seconds", mechanics = ISOLATION)
        v("Hand Gripper", E.GRIPPER, B, listOf("Hand grippers", "Gripper squeeze"), mechanics = ISOLATION)
        v("Fat-Grip Hold", E.DUMBBELL, I, listOf("Fat-grip holds", "Thick-bar hold"), measure = "seconds", mechanics = ISOLATION)
        v("Barbell Static Hold", E.BARBELL, I, listOf("Barbell hold"), measure = "seconds", mechanics = ISOLATION)
    }
}
