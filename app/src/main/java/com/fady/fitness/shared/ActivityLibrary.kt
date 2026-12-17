package com.fady.fitness.shared

/*
 * Duration-based activities. MET values and codes are from the 2024 Adult Compendium of Physical
 * Activities (Herrmann SD et al., J Sport Health Sci 2024; pacompendium.com). Values the Compendium
 * itself marks as estimated carry "(est.)" in the source string. A few legacy entries with no exact
 * Compendium row use the closest documented row, recorded as "closest: <code>".
 */

private fun l(label: String, met: Double, source: String) = IntensityLevel(label, met, source)

private fun MutableList<ExerciseInfo>.act(
    name: String,
    group: String,
    vararg levels: IntensityLevel,
    aliases: List<String> = emptyList(),
    about: String = "",
    alsoIn: List<String> = emptyList()
) {
    add(
        ExerciseInfo(
            name = name, aliases = aliases, kind = "cardio", category = group,
            groups = (listOf(group) + alsoIn).distinct(),
            instructions = about, intensities = levels.toList(),
            safety = "Warm up first, stay hydrated and scale intensity to your current fitness."
        )
    )
}

internal fun buildActivities(): List<ExerciseInfo> {
    val a = mutableListOf<ExerciseInfo>()
    val walk = "Walking & hiking"
    a.act("Outdoor Walking", walk,
        l("Slow, 3.2–3.9 km/h", 2.8, "17152"), l("Moderate, 4.5–5.5 km/h", 3.8, "17190"),
        l("Brisk, 5.6–6.3 km/h", 4.8, "17200"), l("Very brisk, 6.4–7.1 km/h", 5.5, "17220"),
        l("Very very brisk, 7.2–7.9 km/h", 7.0, "17230"),
        aliases = listOf("Walking", "Brisk walking"), about = "Walking on level, firm ground. Enter distance to calculate pace and refine the estimate.")
    a.act("Treadmill Walking", walk,
        l("3.2–3.9 km/h, 0% grade", 3.0, "17349"), l("4.0–4.7 km/h, 0% grade", 3.5, "17352"),
        l("4.8–5.5 km/h, 0% grade", 3.8, "17355"), l("5.6–6.3 km/h, 0% grade", 4.8, "17358"),
        l("6.4–7.1 km/h, 0% grade", 5.8, "17361"), l("7.2–7.9 km/h, 0% grade", 6.8, "17364"),
        about = "Enter speed and incline; the estimate then uses the ACSM walking equation.")
    a.act("Incline Treadmill Walking", walk,
        l("1–5% grade, moderate-brisk", 5.3, "17034"), l("6–10% grade, moderate-brisk", 7.0, "17035"),
        l("11–20% grade, slow-moderate", 8.8, "17036"),
        about = "Walking on an incline. Enter speed and incline for an ACSM-equation estimate.")
    a.act("Walking for Pleasure", walk, l("General", 3.5, "17160"), aliases = listOf("Leisure walk", "Strolling"))
    a.act("Walking the Dog", walk, l("General", 3.0, "17165 (est.)"), aliases = listOf("Dog walk"))
    a.act("Walking with Stroller", walk, l("4.0–5.0 km/h", 3.8, "17100"), aliases = listOf("Pushing a stroller"))
    a.act("Nordic Walking", walk,
        l("4.0–5.6 km/h", 4.3, "17302"), l("5.8–7.1 km/h", 5.3, "17304"), l("7.2–8.0 km/h, fast", 8.5, "17305"),
        l("Uphill, moderate", 8.8, "17310"))
    a.act("Race Walking", walk, l("General", 6.5, "17110 (est.)"))
    a.act("Hiking", walk,
        l("Slow, hills, no load", 3.8, "17081"), l("Normal pace, hills, no load", 5.3, "17082"),
        l("Cross-country", 6.0, "17080"), l("With daypack, organised hike", 7.8, "17012"),
        aliases = listOf("Hill walking", "Trail hiking"))
    a.act("Backpacking", walk, l("General", 7.0, "17010"))
    a.act("Rucking", walk,
        l("Carrying 7–20 kg, moderate pace", 6.5, "17019"), l("Uphill, 10–20 lb load", 6.5, "17045"),
        l("Uphill, 21–40 lb load", 7.5, "17050"),
        aliases = listOf("Weighted walking", "Weighted-vest walking"))
    a.act("Staircase Climbing", walk,
        l("Slow pace", 4.5, "17133"), l("General", 6.8, "17131"), l("Two steps at a time", 7.5, "17136"),
        l("Fast, one step at a time", 9.3, "17134"),
        aliases = listOf("Stair climbing", "Climbing stairs"), alsoIn = listOf("Cardio machines"))

    val run = "Running"
    a.act("Outdoor Running", run,
        l("Jogging, 4.2–6.0 km/h", 3.3, "12026"), l("6.4–6.8 km/h (13 min/mile)", 6.5, "12028"),
        l("6.9–7.7 km/h", 7.8, "12029"), l("8.0–8.4 km/h (12 min/mile)", 8.5, "12030"),
        l("8.9–9.3 km/h", 9.0, "12045"), l("9.7–10.1 km/h (10 min/mile)", 9.3, "12050"),
        l("10.8 km/h (9 min/mile)", 10.5, "12060"), l("11.3 km/h", 11.0, "12070"),
        l("12.1 km/h (8 min/mile)", 11.8, "12080"), l("12.9 km/h", 12.0, "12090"),
        l("13.8 km/h (7 min/mile)", 12.5, "12100"), l("14.5 km/h", 13.0, "12110"),
        l("16.1 km/h (6 min/mile)", 14.8, "12120"), l("17.7 km/h", 16.8, "12130"),
        l("19.3 km/h (5 min/mile)", 18.5, "12132"),
        aliases = listOf("Running", "Jogging", "Road running"),
        about = "Enter distance and duration so the pace (and the matching MET) is calculated for you.")
    a.act("Treadmill Running", run,
        l("8.0 km/h", 8.5, "12030"), l("9.7 km/h", 9.3, "12050"), l("11.3 km/h", 11.0, "12070"),
        l("12.9 km/h", 12.0, "12090"), l("14.5 km/h", 13.0, "12110"), l("16.1 km/h", 14.8, "12120"),
        about = "Enter speed and incline; the estimate then uses the ACSM running equation.")
    a.act("Trail Running", run, l("Cross-country / trail", 9.3, "12140"), l("Hilly terrain", 16.0, "12350"), aliases = listOf("Cross-country running"))
    a.act("Uphill Running", run,
        l("7.2 km/h, 5% incline", 10.3, "12255"), l("9.7 km/h, 5% incline", 13.3, "12260"), l("11.3 km/h, 5% incline", 15.5, "12265"))
    a.act("Sprint Intervals", run,
        l("Track, team practice", 10.0, "12180 (est.)"), l("Competitive 500–1500 m", 18.0, "12184"),
        aliases = listOf("Sprinting", "Track sprints", "Sprints"))
    a.act("Stair Running", run, l("Running up stairs", 15.0, "12170 (est.)"))
    a.act("Marathon Running", run, l("Race", 13.3, "12200"))
    a.act("Jogging in Place", run, l("General", 4.8, "12025"))
    a.act("Running with Stroller", run, l("8.0 km/h outdoors", 10.0, "12593 (est.)"), l("9.7 km/h outdoors", 11.5, "12595"))

    val cyc = "Cycling"
    a.act("Outdoor Cycling", cyc,
        l("Leisure, under 16 km/h", 4.0, "01010"), l("16–19 km/h, light effort", 6.8, "01020"),
        l("19–22 km/h, moderate", 8.0, "01030"), l("22.5–25.6 km/h, vigorous", 10.0, "01040"),
        l("25.7–30.6 km/h, racing", 12.0, "01050 (est.)"), l("Over 32 km/h, racing", 16.8, "01060"),
        aliases = listOf("Road cycling", "Bike ride", "Cycling"), about = "Enter distance and duration for average speed.")
    a.act("Bike Commuting", cyc, l("Self-selected pace", 6.8, "01011"), aliases = listOf("Cycling to work"))
    a.act("Mountain Biking", cyc, l("General", 8.5, "01009 (est.)"), l("Uphill, vigorous", 14.0, "01003"), l("Competitive racing", 16.0, "01004"), aliases = listOf("MTB"))
    a.act("BMX", cyc, l("General", 8.5, "01008 (est.)"))
    a.act("E-Bike Riding", cyc, l("High assist", 4.0, "01088"), l("Light assist", 6.0, "01084"), l("No assist", 6.8, "01080"))
    a.act("Stationary Cycling", cyc,
        l("General", 6.8, "01200"), l("25–30 W, very light", 3.5, "01210"), l("50 W, light", 4.0, "01214"),
        l("60 W", 5.0, "01216"), l("70–80 W", 5.8, "01218"), l("90–100 W", 6.0, "01220"),
        l("101–125 W", 6.8, "01224"), l("126–150 W", 8.0, "01228"), l("151–199 W", 10.3, "01232"),
        l("200–229 W, vigorous", 10.8, "01236"), l("230–250 W", 12.5, "01240"), l("270–305 W", 13.8, "01244"),
        aliases = listOf("Exercise bike", "Stationary bike"), alsoIn = listOf("Cardio machines"))
    a.act("Spin Class", cyc, l("RPM / spin class", 9.0, "01270"), aliases = listOf("Indoor cycling class", "Spinning"), alsoIn = listOf("Aerobics & HIIT"))
    a.act("Bike HIIT", cyc, l("High-intensity intervals", 8.8, "01305"), aliases = listOf("Assault bike intervals"))
    a.act("Virtual Cycling", cyc, l("Interactive indoor trainer", 8.8, "01290"), aliases = listOf("Zwift-style training"))
    a.act("Unicycling", cyc, l("General", 5.0, "01070 (est.)"))

    val swim = "Swimming"
    a.act("Swimming — Freestyle", swim,
        l("Slow, recreational", 5.8, "18240"), l("Medium, ~45 m/min", 8.0, "18290"),
        l("Fast, vigorous", 9.8, "18230"), l("Fast, ~70 m/min", 10.5, "18280"),
        aliases = listOf("Front crawl", "Freestyle swimming"))
    a.act("Swimming — Backstroke", swim, l("Recreational", 4.8, "18255"), l("Training / competition", 9.5, "18250"))
    a.act("Swimming — Breaststroke", swim, l("Recreational", 5.3, "18265"), l("Training / competition", 10.3, "18260"))
    a.act("Swimming — Butterfly", swim, l("General", 13.8, "18270"))
    a.act("Swimming — Sidestroke", swim, l("General", 7.0, "18320"))
    a.act("Lap Swimming", swim, l("Slow, mixed strokes", 5.8, "18292"), l("Medium", 8.0, "18290"), l("Fast", 10.5, "18280"))
    a.act("Treading Water", swim, l("Moderate", 3.5, "18350"), l("Fast, vigorous", 9.8, "18340"))
    a.act("Water Aerobics", swim, l("Resistance focus", 3.8, "18356"), l("General", 5.5, "18355"), l("High intensity", 7.5, "18358"), aliases = listOf("Aqua aerobics"), alsoIn = listOf("Aerobics & HIIT"))
    a.act("Water Jogging", swim, l("Vigorous", 9.8, "18366"), aliases = listOf("Aqua jogging", "Deep-water running"))
    a.act("Water Polo", swim, l("General", 10.0, "18360 (est.)"), alsoIn = listOf("Team sports"))
    a.act("Snorkeling", swim, l("General", 5.0, "18210"))

    val paddle = "Rowing & paddling"
    a.act("Indoor Rowing", paddle,
        l("Under 100 W, moderate", 5.0, "02071"), l("Vigorous", 7.3, "02070"), l("100–149 W", 7.5, "02072"),
        l("150–199 W", 11.0, "02073"), l("200 W and above", 14.0, "02074"),
        aliases = listOf("Rowing machine", "Ergometer rowing", "Erg"), alsoIn = listOf("Cardio machines"))
    a.act("Rowing (On Water)", paddle, l("Leisure", 3.5, "18070"), l("6.4–9.5 km/h, moderate", 5.8, "18050"), l("Crew / sculling, competition", 12.0, "18080"), aliases = listOf("Sculling", "Crew rowing"))
    a.act("Kayaking", paddle, l("Moderate", 5.0, "18100"), l("Over 9.7 km/h, vigorous", 12.5, "18060"), l("Competition", 13.5, "18104"))
    a.act("Canoeing", paddle, l("3.2–6.3 km/h, light", 2.8, "18040"), l("Camping trip", 4.0, "18020"), l("6.4–9.5 km/h, moderate", 5.8, "18050"))
    a.act("Stand-Up Paddleboarding", paddle, l("General", 6.5, "18224"), l("20–29 strokes/min", 3.8, "18226"), l("40–49 strokes/min", 9.8, "18228"), aliases = listOf("SUP", "Paddleboarding"))
    a.act("Surfing", paddle, l("Body or board, general", 3.0, "18220 (est.)"), l("Paddling", 6.8, "18221"), l("Competitive", 5.0, "18222 (est.)"))

    val rope = "Jump rope"
    a.act("Jump Rope", rope,
        l("Slow, under 100 skips/min", 8.3, "15552"), l("Moderate, 100–120 skips/min", 11.8, "15551"),
        l("Fast, 120–160 skips/min", 12.3, "15550"),
        aliases = listOf("Skipping rope", "Rope skipping", "Jumping rope"), alsoIn = listOf("Aerobics & HIIT"))
    a.act("Double-Unders", rope, l("Fast, 120–160 skips/min", 12.3, "closest: 15550"))

    val machines = "Cardio machines"
    a.act("Elliptical Trainer", machines, l("Moderate", 5.0, "02048"), l("Vigorous", 9.0, "02049"), aliases = listOf("Elliptical", "Cross-trainer"))
    a.act("Stair Climber", machines, l("Stair treadmill ergometer", 9.3, "02065"), aliases = listOf("Stair machine", "StairMaster", "Step mill"))
    a.act("Curved Treadmill Running", machines, l("6.4–7.9 km/h", 6.5, "12408"), l("8.0–9.5 km/h", 11.0, "12410"), l("12.9–14.3 km/h", 14.0, "12414"), alsoIn = listOf("Running"))
    a.act("Arm Ergometer", machines, l("Upper-body ergometer", 4.3, "02119"), aliases = listOf("Arm bike", "UBE"))

    val hiit = "Aerobics & HIIT"
    a.act("Aerobics", hiit, l("Low impact, moderate", 4.8, "02005"), l("General", 7.3, "02000"), l("High impact, vigorous", 8.0, "02006"), aliases = listOf("Aerobic dance", "Aerobics class"))
    a.act("Step Aerobics", hiit, l("10 cm step", 5.5, "02001"), l("15–20 cm step", 7.3, "02002"), l("25–30 cm step", 9.0, "02003"))
    a.act("Bench Step Class", hiit, l("General", 7.8, "02004"))
    a.act("Weighted Aerobic Dance", hiit, l("With 4.5–7 kg weights", 10.0, "02007"))
    a.act("HIIT", hiit, l("Bodyweight circuit", 6.0, "02032"), l("Vigorous calisthenics", 7.5, "02020"), aliases = listOf("High-intensity interval training", "Tabata"))
    a.act("Circuit Training", hiit, l("Light", 3.5, "02034"), l("Moderate", 5.0, "02035"), l("Resistance supersets", 5.8, "02055"), l("Vigorous, with kettlebells", 7.5, "02040"))
    a.act("CrossFit", hiit, l("Moderate circuit", 5.0, "closest: 02035"), l("Vigorous circuit", 7.5, "closest: 02040"), aliases = listOf("Functional fitness WOD"))
    a.act("Calisthenics Circuit", hiit, l("Light (crunches, planks)", 2.8, "02024"), l("Moderate (push-ups, lunges)", 3.8, "02022"), l("Vigorous (jumping jacks, burpees)", 7.5, "02020"), alsoIn = listOf("Calisthenics"))
    a.act("Burpees", hiit, l("Vigorous calisthenics", 7.5, "02020"), alsoIn = listOf("Full body"))
    a.act("Jumping Jacks", hiit, l("Vigorous calisthenics", 7.5, "02020"), aliases = listOf("Star jumps"))
    a.act("Battle Ropes", hiit, l("Vigorous circuit", 7.5, "closest: 02040"), aliases = listOf("Battle rope waves"), alsoIn = listOf("Full body"))
    a.act("Sled Push", hiit, l("Vigorous circuit", 7.5, "closest: 02040"), aliases = listOf("Prowler push"), alsoIn = listOf("Full body"))
    a.act("Sled Pull", hiit, l("Vigorous circuit", 7.5, "closest: 02040"), aliases = listOf("Sled drag"), alsoIn = listOf("Full body"))
    a.act("Kettlebell Swing Intervals", hiit, l("Continuous swings", 9.8, "02058"), alsoIn = listOf("Full body"))
    a.act("Bodyweight Resistance Circuit", hiit, l("General", 3.0, "02056"), l("High intensity", 6.5, "02057"), alsoIn = listOf("Calisthenics"))
    a.act("Dance Fitness", hiit, l("Low impact", 4.8, "closest: 02005"), l("High impact", 8.0, "closest: 02006"), aliases = listOf("Zumba-style class", "Cardio dance"))

    val yoga = "Yoga & Pilates"
    a.act("Yoga", yoga, l("General", 2.3, "02175"), l("Hatha", 2.3, "02150"), l("Vinyasa", 2.7, "02185"), l("Hot yoga", 3.0, "02155"), l("Power yoga", 4.0, "02160 (est.)"), l("Hatha, high intensity", 8.0, "02153"))
    a.act("Sun Salutations", yoga, l("Surya Namaskar", 3.5, "02180"))
    a.act("Pilates", yoga, l("Traditional mat", 1.8, "02103"), l("General", 2.8, "02105"))

    val mob = "Mobility & stretching"
    a.act("Stretching / Mobility", mob, l("Light calisthenics / stretching", 2.8, "closest: 02024"), aliases = listOf("Stretching", "Mobility work", "Foam rolling"))

    val team = "Team sports"
    a.act("Basketball", team, l("Shooting baskets", 5.0, "15070"), l("General play", 7.5, "15055"), l("Game", 8.0, "15040"), l("Drills", 9.3, "15072"))
    a.act("Soccer", team, l("Walking football", 3.5, "15615"), l("Casual", 7.0, "15610"), l("Competitive", 9.5, "15605"), aliases = listOf("Football (soccer)", "Football"))
    a.act("Volleyball", team, l("Recreational", 3.0, "15720"), l("Competitive, gym", 6.0, "15711"), l("Beach", 8.0, "15725 (est.)"))
    a.act("Ice Hockey", team, l("General", 8.0, "15360 (est.)"), l("Competitive", 10.0, "15362 (est.)"), aliases = listOf("Hockey"))
    a.act("Field Hockey", team, l("General", 7.8, "15350"))
    a.act("American Football", team, l("Touch / flag, light", 4.0, "15232 (est.)"), l("Touch / flag", 8.0, "15230"), l("Competitive", 8.0, "15210"), aliases = listOf("Flag football", "Gridiron"))
    a.act("Baseball / Softball", team, l("Practice", 4.0, "15625"), l("General", 5.0, "15620"), l("Pitching", 6.0, "15640 (est.)"), aliases = listOf("Baseball", "Softball"))
    a.act("Cricket", team, l("Batting, bowling, fielding", 4.8, "15150"))
    a.act("Rugby", team, l("Touch, non-competitive", 6.3, "15562"), l("Union, competitive", 8.3, "15560"))
    a.act("Handball", team, l("Team", 8.0, "15330 (est.)"), l("General", 12.0, "15320"))
    a.act("Lacrosse", team, l("General", 8.0, "15460 (est.)"))
    a.act("Ultimate Frisbee", team, l("Ultimate", 8.0, "15250 (est.)"))

    val racquet = "Racquet sports"
    a.act("Tennis", racquet, l("Doubles", 4.5, "15685"), l("General, moderate", 6.8, "15675"), l("Singles", 8.0, "15690"))
    a.act("Badminton", racquet, l("Social", 5.5, "15030"), l("Competitive", 7.0, "15020"), l("Match play", 9.0, "15025"))
    a.act("Squash", racquet, l("General", 7.3, "15652"), l("Competitive", 12.0, "15650"))
    a.act("Racquetball", racquet, l("General", 7.0, "15530"), l("Competitive", 10.0, "15520 (est.)"))
    a.act("Table Tennis", racquet, l("General", 4.0, "15660"), aliases = listOf("Ping pong"))
    a.act("Pickleball", racquet, l("Recreational doubles", 4.5, "closest: 15685"), l("Competitive", 6.8, "closest: 15675"))

    val combat = "Combat sports"
    a.act("Boxing Heavy Bag", combat, l("Punching bag, ~120 bpm", 8.5, "15115"), aliases = listOf("Punching bag", "Heavy bag"))
    a.act("Boxing Sparring", combat, l("Sparring", 7.8, "15120"))
    a.act("Boxing (In Ring)", combat, l("General", 12.3, "15100"))
    a.act("Shadow Boxing", combat, l("Moderate calisthenics pace", 3.8, "closest: 02022"), l("Vigorous", 7.5, "closest: 02020"))
    a.act("Kickboxing", combat, l("General", 7.3, "15457"), aliases = listOf("Muay Thai"))
    a.act("Martial Arts", combat, l("Slower pace, novice", 5.3, "15425"), l("Moderate pace", 10.3, "15430"), aliases = listOf("Karate", "Kung fu", "Jiu-jitsu"))
    a.act("Judo", combat, l("General", 11.3, "15433"))
    a.act("Taekwondo", combat, l("Combat simulation", 14.3, "15432"))
    a.act("Wrestling", combat, l("Competitive", 6.0, "15730 (est.)"))

    val winter = "Winter sports"
    a.act("Downhill Skiing", winter, l("Light", 4.3, "19150"), l("Moderate", 6.3, "19160"), l("Vigorous", 8.0, "19170"), aliases = listOf("Alpine skiing"))
    a.act("Snowboarding", winter, l("Light", 4.3, "19150"), l("Moderate", 6.3, "19160"), l("Mountain, recreational", 7.5, "19201"))
    a.act("Cross-Country Skiing", winter, l("Slow, ski walking", 6.8, "19080"), l("6.4–7.9 km/h, moderate", 8.5, "19090"), l("8.0–12.7 km/h, vigorous", 11.3, "19100"), l("Skating technique", 13.3, "19135"), aliases = listOf("Nordic skiing"))
    a.act("Skating", winter, l("Ice, under 14.5 km/h", 5.5, "19020"), l("Ice, general", 7.0, "19030"), l("Ice, fast", 9.0, "19040"), aliases = listOf("Ice skating"))
    a.act("Snowshoeing", winter, l("Moderate", 5.3, "19190"), l("Vigorous", 10.0, "19192"))
    a.act("Sledding / Tobogganing", winter, l("General", 7.0, "19180"), aliases = listOf("Sledding"))

    val outdoor = "Outdoor & adventure"
    a.act("Rock Climbing", outdoor, l("Low–moderate difficulty", 5.8, "15537"), l("High difficulty", 7.3, "15535"), l("General", 8.0, "15533"), aliases = listOf("Bouldering", "Indoor climbing", "Climbing"))
    a.act("Rappelling", outdoor, l("General", 5.0, "15540 (est.)"))
    a.act("Skateboarding", outdoor, l("General", 5.0, "15580 (est.)"), l("Vigorous", 6.0, "15582 (est.)"))
    a.act("Golf", outdoor, l("Riding a cart", 3.5, "15290"), l("Walking, carrying clubs", 4.3, "15265"), l("General", 4.5, "15255"), alsoIn = listOf("Team sports"))
    a.act("Bowling", outdoor, l("General", 3.0, "15090"), l("Indoor alley", 3.8, "15092"))
    a.act("Gymnastics", outdoor, l("General", 3.8, "15300"))

    val dance = "Dance"
    a.act("Ballroom Dancing", dance, l("Slow (waltz, foxtrot)", 3.0, "03040"), l("Fast", 5.5, "03030"), l("Recreational (cha-cha, swing)", 6.0, "03042"), l("Competitive", 11.3, "03038"))
    a.act("Salsa Dancing", dance, l("Partner salsa", 4.8, "03090"), l("Following a video", 6.3, "03091"))
    a.act("Ballet / Modern / Jazz", dance, l("Class or rehearsal", 5.0, "03010"), l("Barre and floor work", 6.3, "03011"), l("Vigorous performance", 6.8, "03012"), aliases = listOf("Ballet", "Jazz dance"))
    a.act("Line / Folk Dancing", dance, l("Folk, moderate", 5.0, "03033"), l("Country line", 5.5, "03093"), l("Vigorous (disco, polka, Irish step)", 9.8, "03031"), aliases = listOf("Line dancing"))
    a.act("Tap Dancing", dance, l("General", 4.8, "03014"))
    a.act("Contemporary Dance", dance, l("General", 3.8, "03070"), l("Nightclub", 4.3, "03072"))

    val home = "Household"
    a.act("Vacuuming", home, l("Moderate", 3.0, "05043"))
    a.act("Sweeping", home, l("Slow", 2.3, "05011"), l("General", 3.3, "05010"), l("Fast", 3.8, "05012"))
    a.act("Mopping", home, l("Light", 2.5, "05023"), l("Moderate", 3.5, "05021"))
    a.act("Heavy Cleaning", home, l("Washing car, garage", 3.5, "05020 (est.)"), aliases = listOf("Cleaning"))
    a.act("Laundry", home, l("Light", 2.3, "05090"), l("Moderate", 4.0, "05092"))
    a.act("Washing Dishes", home, l("Standing", 2.0, "05041"))
    a.act("Cooking", home, l("Light", 2.0, "05050"), l("Moderate", 3.5, "05049"))
    a.act("Carrying Groceries", home, l("Level ground", 3.5, "05054"), l("Upstairs", 5.3, "05056"))
    a.act("Moving Furniture / Boxes", home, l("Light loads", 5.0, "05121"), l("Carrying boxes", 5.8, "05120"), l("Upstairs", 9.0, "05150 (est.)"), aliases = listOf("Moving house"))
    a.act("Playing with Children", home, l("Light, standing", 2.8, "05171 (est.)"), l("Moderate, walking/running", 3.5, "05175"), l("Vigorous", 5.8, "05180"))
    a.act("Carrying a Child", home, l("Under 7 kg", 2.5, "05182"), l("7 kg or more", 3.0, "05181"))

    val yard = "Yard & garden"
    a.act("Gardening", yard, l("General, light", 2.0, "08066"), l("General, moderate", 3.8, "08245"))
    a.act("Mowing the Lawn", yard, l("Riding mower", 2.5, "08100"), l("Power mower, light–moderate", 4.5, "08125"), l("Walk-behind power mower", 5.0, "08120"), l("Hand mower, vigorous", 6.0, "08110"))
    a.act("Raking", yard, l("Lawn or leaves", 4.0, "08160"))
    a.act("Digging", yard, l("Light–moderate", 3.5, "08045"), l("General", 5.0, "08050"), l("Vigorous", 7.3, "08052"))
    a.act("Weeding", yard, l("Light–moderate", 3.8, "08239"), l("Moderate", 4.5, "08240"), l("With hoe", 5.0, "08241"))
    a.act("Planting", yard, l("Seedlings, light", 2.6, "08135"), l("Shrubs, stooping", 4.3, "08140"), l("Trees", 4.5, "08150 (est.)"))
    a.act("Shovelling Snow", yard, l("Moderate", 5.3, "19252"), l("General", 6.0, "08200"), l("Vigorous", 7.5, "19254"), aliases = listOf("Shoveling snow", "Snow shovelling"), alsoIn = listOf("Winter sports"))
    a.act("Snow Blower", yard, l("Walking behind", 2.5, "19260"))
    a.act("Chopping Wood", yard, l("Moderate", 4.5, "08019"), l("Vigorous", 6.5, "08020"), aliases = listOf("Splitting wood"))
    a.act("Carrying / Stacking Wood", yard, l("Light–moderate", 4.1, "08009"), l("Moderate", 5.5, "08010"))
    a.act("Wheelbarrow Work", yard, l("General", 4.8, "08255"), l("Heavy loads", 6.0, "08256"))
    a.act("Trimming Hedges", yard, l("Power tools", 3.3, "08215"), l("Manual cutter", 3.8, "08210"))
    a.act("Yard Work", yard, l("Light", 2.3, "08260"), l("Moderate", 4.0, "08261"), l("Vigorous", 6.0, "08262"))

    a.act("Custom activity", "Custom", l("Moderate (default)", 4.0, "estimate"), about = "Generic placeholder kept for older logs. Create a named custom activity for better estimates.")
    return a
}
