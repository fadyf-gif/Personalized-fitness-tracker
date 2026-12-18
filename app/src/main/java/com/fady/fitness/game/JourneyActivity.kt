package com.fady.fitness.game

import android.os.Bundle
import android.view.Choreographer
import android.view.SurfaceView
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.fady.fitness.desktop.AccentCyan
import com.fady.fitness.desktop.AvatarImage
import com.fady.fitness.desktop.GlowButton
import com.fady.fitness.desktop.InkWhite
import com.fady.fitness.desktop.MutedText
import com.fady.fitness.desktop.SelectChip
import com.fady.fitness.game.logic.Celebration
import com.fady.fitness.game.logic.GameEvent
import com.fady.fitness.game.logic.GameResult
import com.fady.fitness.game.logic.GameSave
import com.fady.fitness.game.logic.ItemHeight
import com.fady.fitness.game.logic.RunState
import com.fady.fitness.game.logic.Tuning
import com.fady.fitness.game.logic.celebrationFor
import com.fady.fitness.game.logic.physiqueLabel
import com.fady.fitness.game.logic.stageOf
import kotlin.math.abs
import kotlin.math.roundToInt

private val HealthyGreen = Color(0xFF4CE38A)
private val TreatPink = Color(0xFFFF7FB0)
private val Gold = Color(0xFFFFC94A)
private val Panel = Color(0xCC0B1630)

enum class GameScreen { LOADING, INTRO, RUNNING, PAUSED, RESULTS }

private data class FloatMsg(val id: Long, val text: String, val color: Color, val born: Long)

/**
 * Journey to Fitness. A separate activity keeps the 3D renderer's lifecycle isolated from the fitness
 * tracker; it reads and writes only its own save file.
 */
class JourneyActivity : ComponentActivity(), Choreographer.FrameCallback {
    private var renderer: GameRenderer? = null
    private lateinit var audio: GameAudio
    private var run: RunState? = null
    private var lastNanos = 0L
    private var looping = false
    private var finishedAt = 0L
    private var demo: String? = null
    private var demoLength: Float = Tuning.TRACK_LENGTH
    private var demoStart = 0L
    private var demoTimeScale = 1

    // UI state
    private var screen by mutableStateOf(GameScreen.LOADING)
    private var save by mutableStateOf(GameSave())
    private var avatarKey by mutableStateOf("avatar_male_01")
    private var hud by mutableStateOf(Hud())
    private var result by mutableStateOf<GameResult?>(null)
    private val messages = mutableStateListOf<FloatMsg>()
    private var msgId = 0L
    private var lastHud = 0L

    data class Hud(
        val distance: Int = 0, val progress: Float = 0f, val score: Int = 0, val healthy: Int = 0, val unhealthy: Int = 0,
        val athletic: Float = 0f, val fat: Float = 0f, val streak: Int = 0
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        GameRenderer.initNative()
        audio = GameAudio(this)
        save = GameStore.load(this)
        demo = intent.getStringExtra("demo")
        demoTimeScale = intent.getIntExtra("timescale", 1).coerceIn(1, 12)
        demoLength = intent.getFloatExtra("length", if (demo != null) 520f else Tuning.TRACK_LENGTH)
        val requested = intent.getStringExtra("avatar")
        avatarKey = when {
            demo != null && requested != null -> requested
            save.selectedAvatar != null -> save.selectedAvatar!!
            requested != null -> requested
            else -> "avatar_male_01"
        }
        audio.muted = save.muted == true || demo != null
        audio.musicOn = save.musicOn != false
        audio.musicVolume = save.musicVolume ?: 0.7f
        audio.sfxVolume = save.sfxVolume ?: 0.9f
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when (screen) {
                    GameScreen.RUNNING -> pause()
                    GameScreen.PAUSED, GameScreen.RESULTS -> toIntro()
                    else -> finish()
                }
            }
        })
        setContent { MaterialTheme { JourneyUi() } }
    }

    // ------------------------------------------------------------- lifecycle
    override fun onResume() {
        super.onResume()
        startLoop()
        // Resume where we were; a paused run stays paused (music ducked) until the player taps Resume.
        audio.resumeAll()
    }

    override fun onPause() {
        super.onPause()
        if (screen == GameScreen.RUNNING) pause()
        stopLoop()
        audio.pauseAll()
    }

    override fun onDestroy() {
        stopLoop()
        renderer?.destroy(); renderer = null
        audio.release()
        super.onDestroy()
    }

    private fun startLoop() { if (!looping) { looping = true; lastNanos = 0L; renderer?.resetFrameClock(); Choreographer.getInstance().postFrameCallback(this) } }
    private fun stopLoop() { looping = false; Choreographer.getInstance().removeFrameCallback(this) }

    private fun initRenderer(sv: SurfaceView) {
        if (renderer != null) return
        val q = if (save.quality == "Low") GraphicsQuality.LOW else GraphicsQuality.HIGH
        // "backend" extra exists for automated emulator testing only; normal launches use the default.
        val backend = if (intent.getStringExtra("backend") == "vulkan") com.google.android.filament.Engine.Backend.VULKAN
            else com.google.android.filament.Engine.Backend.DEFAULT
        renderer = GameRenderer(this, sv, q, backend).also {
            it.setAvatar(GameAssets.avatar(this, avatarKey))
            it.showIntro()
        }
        screen = GameScreen.INTRO
        if (demo != null) demoStart = System.nanoTime()
        audio.menuMusic()
    }

    // ------------------------------------------------------------- game flow
    private fun startRun() {
        val look = GameAssets.avatar(this, avatarKey)
        run = RunState(look.female, look.build, System.nanoTime(), length = demoLength)
        result = null; messages.clear(); finishedAt = 0L
        renderer?.setAvatar(look); renderer?.startRun()
        save = save.copy(selectedAvatar = avatarKey); GameStore.save(this, save)
        screen = GameScreen.RUNNING
        audio.startGameplay()
    }

    private fun pause() { if (screen == GameScreen.RUNNING) { screen = GameScreen.PAUSED; audio.duck(true) } }
    private fun resume() { if (screen == GameScreen.PAUSED) { screen = GameScreen.RUNNING; lastNanos = 0L; audio.duck(false) } }
    private fun toIntro() {
        run = null; result = null; messages.clear()
        renderer?.setAvatar(GameAssets.avatar(this, avatarKey)); renderer?.showIntro()
        screen = GameScreen.INTRO
        audio.menuMusic()
    }

    private fun selectAvatar(key: String) {
        avatarKey = key
        renderer?.setAvatar(GameAssets.avatar(this, key))
        save = save.copy(selectedAvatar = key); GameStore.save(this, save)
    }

    private fun updateSettings(s: GameSave) {
        save = s; GameStore.save(this, s)
        audio.muted = s.muted == true; audio.musicOn = s.musicOn != false
        audio.musicVolume = s.musicVolume ?: 0.7f; audio.sfxVolume = s.sfxVolume ?: 0.9f
        renderer?.applyQuality(if (s.quality == "Low") GraphicsQuality.LOW else GraphicsQuality.HIGH)
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!looping) return
        Choreographer.getInstance().postFrameCallback(this)
        val r = renderer ?: return
        val dt = if (lastNanos == 0L) 1f / 60f else ((frameTimeNanos - lastNanos) / 1e9f).coerceIn(0f, 0.05f)
        lastNanos = frameTimeNanos
        val state = run
        if (demo != null && screen == GameScreen.INTRO && System.nanoTime() - demoStart > 4_000_000_000L) startRun()
        if (state != null && screen == GameScreen.RUNNING) {
            // Automated emulator tests only: several fixed simulation steps per frame, because software GPUs render slowly.
            val steps = if (demo != null) demoTimeScale else 1
            repeat(steps) {
                if (!state.finished) {
                    if (demo != null) demoSteer(state)
                    state.update(if (steps > 1) 1f / 30f else dt)
                    drainEvents(state)
                }
            }
            if (state.finished && finishedAt == 0L) {
                finishedAt = frameTimeNanos
                val res = state.result(avatarKey)
                result = res
                save = save.withResult(res); GameStore.save(this, save)
                r.celebrate(celebrationFor(state.female, state.fat, state.athletic))
                audio.startCelebration()
            }
            // The celebration dance plays full-screen first (longer in automated tests so it can be photographed).
            val danceNanos = if (demo != null) 20_000_000_000L else 2_400_000_000L
            if (finishedAt != 0L && frameTimeNanos - finishedAt > danceNanos) screen = GameScreen.RESULTS
        }
        if (demo != null && screen == GameScreen.RESULTS && frameTimeNanos - finishedAt > 60_000_000_000L) startRun()
        r.frame(frameTimeNanos, state, screen == GameScreen.PAUSED)
        if (state != null && frameTimeNanos - lastHud > 66_000_000L) {
            lastHud = frameTimeNanos
            hud = Hud(state.distance.roundToInt(), state.progress, state.liveScore, state.healthy, state.unhealthy, state.athletic, state.fat, state.streak)
            val now = System.currentTimeMillis()
            messages.removeAll { now - it.born > 1300 }
        }
    }

    private fun drainEvents(s: RunState) {
        while (s.events.isNotEmpty()) {
            when (val e = s.events.removeFirst()) {
                is GameEvent.Collected -> {
                    renderer?.triggerCollect(e.food.healthy, e.lane, s.distance + 0.5f, Tuning.GROUND_ITEM_Y + s.y)
                    if (e.food.healthy) { audio.healthyPickup(e.streak); say("+ Athletic Progress", HealthyGreen) }
                    else { audio.treatPickup(); say("Physique Changed", TreatPink) }
                }
                is GameEvent.Combo -> { audio.play("combo"); say("Combo x${e.streak}! +${e.bonus}", Gold) }
                is GameEvent.Jump -> audio.play("jump", 0.6f)
                is GameEvent.LaneChange -> audio.play("swipe", 0.45f)
                is GameEvent.Slide -> audio.play("slide", 0.55f)
                else -> Unit
            }
        }
    }

    private fun say(text: String, color: Color) {
        if (messages.size >= 3) messages.removeAt(0)
        messages += FloatMsg(msgId++, text, color, System.currentTimeMillis())
    }

    /** Scripted player used only by the automated emulator test (intent extra "demo"). */
    private fun demoSteer(s: RunState) {
        val wantHealthy = demo != "unhealthy"
        val rowZ = s.spawns.firstOrNull { it.z > s.distance - Tuning.PICK_RADIUS_Z - 0.1f }?.z ?: return
        val row = s.spawns.filter { it.z == rowZ }
        val want = if (demo == "mixed") row.firstOrNull { (it.id % 3 == 0) != it.food.healthy } ?: row.firstOrNull() else row.firstOrNull { it.food.healthy == wantHealthy }
        val laneTo = want?.lane ?: listOf(s.lane, 0, -1, 1).first { l -> row.none { it.lane == l } }
        if (laneTo < s.lane) s.swipeLeft() else if (laneTo > s.lane) s.swipeRight()
        val timeTo = (rowZ - s.distance) / s.speed
        if (want?.height == ItemHeight.HIGH && !s.airborne && timeTo < Tuning.JUMP_TIME * 0.5f) s.swipeUp()
    }

    // ------------------------------------------------------------------- UI
    @Composable
    private fun JourneyUi() {
        Box(Modifier.fillMaxSize().background(Color(0xFF07132D))) {
            AndroidView(factory = { ctx -> SurfaceView(ctx).also { sv -> sv.post { initRenderer(sv) } } }, modifier = Modifier.fillMaxSize())
            when (screen) {
                GameScreen.LOADING -> Loading()
                GameScreen.INTRO -> Intro()
                GameScreen.RUNNING -> Gameplay()
                GameScreen.PAUSED -> { Gameplay(); PauseMenu() }
                GameScreen.RESULTS -> Results()
            }
        }
    }

    @Composable private fun Loading() {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("JOURNEY TO FITNESS", color = InkWhite, fontSize = 28.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.height(12.dp))
                Text("Loading 3D world…", color = MutedText)
            }
        }
    }

    @Composable private fun Title() {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text("JOURNEY", color = InkWhite, fontSize = 38.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
            Text("TO FITNESS", color = AccentCyan, fontSize = 24.sp, fontWeight = FontWeight.Black, letterSpacing = 6.sp)
        }
    }

    @Composable private fun Intro() {
        val look = GameAssets.avatar(this, avatarKey)
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("‹ Fitness tracker", color = AccentCyan, fontSize = 13.sp, modifier = Modifier.clickable { finish() }.padding(6.dp))
                Spacer(Modifier.weight(1f))
                Text("Best ${save.bestScore ?: 0}", color = Gold, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
            Title()
            Spacer(Modifier.weight(1f))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Panel).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(look.label.uppercase(), color = InkWhite, fontWeight = FontWeight.Black, fontSize = 18.sp)
                        Text(if (look.female) "Signature move: catwalk" else "Signature move: power jog", color = MutedText, fontSize = 11.sp)
                    }
                    save.lastResult?.let { lr ->
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Last run ${lr.score}", color = InkWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("${lr.healthy} healthy · ${lr.unhealthy} treats", color = MutedText, fontSize = 11.sp)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GameAssets.avatars(this@JourneyActivity).forEach { a ->
                        val sel = a.key == avatarKey
                        Box(
                            Modifier.size(64.dp).clip(RoundedCornerShape(16.dp))
                                .border(if (sel) 3.dp else 1.dp, if (sel) AccentCyan else Color(0x55FFFFFF), RoundedCornerShape(16.dp))
                                .clickable { selectAvatar(a.key) }
                        ) { AvatarImage(a.key, Modifier.fillMaxSize(), ContentScale.Crop) }
                    }
                }
                Text(
                    "Swipe ← → to change lanes, ↑ to jump for floating food, ↓ to slide. Grab healthy food (green rings) to get fitter; " +
                        "treats (orange rings) change your shape in silly ways. Just a game — nothing here touches your real fitness records.",
                    color = MutedText, fontSize = 11.sp
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SelectChip(if (save.muted == true) "Sound off" else "Sound on", save.muted != true) { updateSettings(save.copy(muted = save.muted != true)) }
                    SelectChip(if (save.musicOn == false) "Music off" else "Music on", save.musicOn != false) { updateSettings(save.copy(musicOn = save.musicOn == false)) }
                    SelectChip("Graphics: ${save.quality ?: "High"}", true) { updateSettings(save.copy(quality = if (save.quality == "Low") "High" else "Low")) }
                    SelectChip(if (save.showControls != false) "Buttons on" else "Buttons off", save.showControls != false) { updateSettings(save.copy(showControls = save.showControls == false)) }
                }
                AudioSliders()
                if (audio.usingLicensedMusic) Text(
                    "Music: " + audio.tracks.joinToString(" · ") { "${it.title} by ${it.artist}" } + " (Pixabay Content License)",
                    color = MutedText, fontSize = 9.sp, lineHeight = 11.sp
                )
                GlowButton("START RUN", Modifier.fillMaxWidth()) { startRun() }
            }
        }
    }

    @Composable private fun Gameplay() {
        val h = hud
        var acc = Offset.Zero
        var fired = false
        Box(
            Modifier.fillMaxSize().pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { acc = Offset.Zero; fired = false },
                    onDragEnd = { fired = false },
                    onDrag = { change, drag ->
                        change.consume()
                        if (fired || screen != GameScreen.RUNNING) return@detectDragGestures
                        acc += drag
                        val th = 36.dp.toPx()
                        val s = run ?: return@detectDragGestures
                        if (abs(acc.x) > th && abs(acc.x) > abs(acc.y)) { if (acc.x < 0) s.swipeLeft() else s.swipeRight(); fired = true }
                        else if (abs(acc.y) > th) { if (acc.y < 0) s.swipeUp() else s.swipeDown(); fired = true }
                    }
                )
            }
        ) {
            // top HUD
            Column(Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HudPill("${h.distance} m", InkWhite)
                    Spacer(Modifier.width(6.dp))
                    HudPill("🍏 ${h.healthy}", HealthyGreen)
                    Spacer(Modifier.width(6.dp))
                    HudPill("🍩 ${h.unhealthy}", TreatPink)
                    Spacer(Modifier.weight(1f))
                    HudPill("${h.score}", Gold)
                    Spacer(Modifier.width(6.dp))
                    RoundIcon(if (save.muted == true) "🔇" else "🔊") { updateSettings(save.copy(muted = save.muted != true)) }
                    Spacer(Modifier.width(6.dp))
                    RoundIcon("❚❚") { pause() }
                }
                ProgressTrack(h.progress)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Meter("Athletic", h.athletic, HealthyGreen, Modifier.weight(1f))
                    Meter(if (GameAssets.avatar(this@JourneyActivity, avatarKey).female) "Curves" else "Belly", h.fat, TreatPink, Modifier.weight(1f))
                }
                if (h.streak >= 2) Text("Healthy streak ×${h.streak}", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            // floating feedback
            Column(Modifier.align(Alignment.Center).padding(bottom = 140.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                messages.forEach { m ->
                    AnimatedVisibility(true, enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut()) {
                        Text(m.text, color = m.color, fontSize = 22.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0x66000000)).padding(horizontal = 12.dp, vertical = 4.dp))
                    }
                }
            }
            // accessible on-screen controls
            if (save.showControls != false && screen == GameScreen.RUNNING) {
                Row(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    listOf("◀" to { run?.swipeLeft() }, "▲" to { run?.swipeUp() }, "▼" to { run?.swipeDown() }, "▶" to { run?.swipeRight() }).forEach { (label, act) ->
                        Box(Modifier.size(58.dp).clip(CircleShape).background(Color(0x55102040)).border(1.dp, Color(0x66FFFFFF), CircleShape).clickable { act() },
                            contentAlignment = Alignment.Center) { Text(label, color = InkWhite, fontSize = 20.sp) }
                    }
                }
            }
        }
    }

    @Composable private fun HudPill(text: String, color: Color) {
        Text(text, color = color, fontWeight = FontWeight.Black, fontSize = 15.sp,
            modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Panel).padding(horizontal = 10.dp, vertical = 6.dp))
    }

    @Composable private fun RoundIcon(text: String, onClick: () -> Unit) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(Panel).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
            Text(text, color = InkWhite, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }

    @Composable private fun ProgressTrack(p: Float) {
        val a by animateFloatAsState(p, label = "progress")
        Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(Color(0x55000000))) {
            Box(Modifier.fillMaxWidth(a).height(10.dp).clip(RoundedCornerShape(5.dp)).background(Brush.horizontalGradient(listOf(AccentCyan, Gold))))
        }
    }

    @Composable private fun Meter(label: String, v: Float, color: Color, modifier: Modifier) {
        Column(modifier.clip(RoundedCornerShape(10.dp)).background(Panel).padding(horizontal = 8.dp, vertical = 5.dp)) {
            Row { Text(label, color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold); Spacer(Modifier.weight(1f)); Text(if (stageOf(v) <= 5) "Lv ${stageOf(v)}/5" else "Lv ${stageOf(v)} \u2605", color = if (stageOf(v) > 5) Gold else InkWhite, fontSize = 10.sp) }
            Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color(0x33FFFFFF))) {
                Box(Modifier.fillMaxWidth(v.coerceIn(0f, 1f)).height(6.dp).background(color))
            }
        }
    }

    /** Separate music and sound-effect volumes; applied live, saved when the finger lifts. */
    @Composable private fun AudioSliders() {
        var music by remember { mutableFloatStateOf(save.musicVolume ?: 0.7f) }
        var sfx by remember { mutableFloatStateOf(save.sfxVolume ?: 0.9f) }
        val colors = SliderDefaults.colors(thumbColor = AccentCyan, activeTrackColor = AccentCyan, inactiveTrackColor = Color(0x33FFFFFF))
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Music", color = InkWhite, fontSize = 11.sp, modifier = Modifier.width(54.dp))
                Slider(music, { music = it; audio.musicVolume = it }, Modifier.weight(1f).height(28.dp), colors = colors,
                    onValueChangeFinished = { updateSettings(save.copy(musicVolume = music)) })
                Text("${(music * 100).roundToInt()}%", color = MutedText, fontSize = 10.sp, modifier = Modifier.width(34.dp), textAlign = TextAlign.End)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Effects", color = InkWhite, fontSize = 11.sp, modifier = Modifier.width(54.dp))
                Slider(sfx, { sfx = it; audio.sfxVolume = it }, Modifier.weight(1f).height(28.dp), colors = colors,
                    onValueChangeFinished = { updateSettings(save.copy(sfxVolume = sfx)); audio.play("collect_healthy") })
                Text("${(sfx * 100).roundToInt()}%", color = MutedText, fontSize = 10.sp, modifier = Modifier.width(34.dp), textAlign = TextAlign.End)
            }
        }
    }

    @Composable private fun PauseMenu() {
        Box(Modifier.fillMaxSize().background(Color(0x99000000)), contentAlignment = Alignment.Center) {
            Column(Modifier.width(280.dp).clip(RoundedCornerShape(22.dp)).background(Panel).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text("PAUSED", color = InkWhite, fontSize = 24.sp, fontWeight = FontWeight.Black)
                GlowButton("Resume", Modifier.fillMaxWidth()) { resume() }
                AudioSliders()
                GlowButton("Restart run", Modifier.fillMaxWidth(), primary = false) { startRun() }
                GlowButton("Change character", Modifier.fillMaxWidth(), primary = false) { toIntro() }
                GlowButton("Back to fitness tracker", Modifier.fillMaxWidth(), primary = false) { finish() }
            }
        }
    }

    @Composable private fun Results() {
        val r = result ?: return
        val look = GameAssets.avatar(this, avatarKey)
        val funny = r.celebration == Celebration.FUNNY_MALE.name || r.celebration == Celebration.FUNNY_FEMALE.name
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("FINISH!", color = Gold, fontSize = 34.sp, fontWeight = FontWeight.Black)
                Text(if (funny) "Time for a victory dance… cartoon style!" else "Champion moves!", color = InkWhite, fontSize = 13.sp)
            }
            Spacer(Modifier.weight(1f))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Panel).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(54.dp).clip(RoundedCornerShape(14.dp))) { AvatarImage(look.key, Modifier.fillMaxSize(), ContentScale.Crop) }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(r.physique, color = InkWhite, fontWeight = FontWeight.Black, fontSize = 17.sp)
                        Text("Athletic level ${r.athleticStage} · ${if (look.female) "Curves" else "Belly"} level ${r.fatStage}", color = MutedText, fontSize = 11.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${r.score}", color = Gold, fontSize = 26.sp, fontWeight = FontWeight.Black)
                        Text(if (r.score >= (save.bestScore ?: 0)) "New best!" else "Best ${save.bestScore}", color = MutedText, fontSize = 11.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Stat("Healthy", "${r.healthy}", HealthyGreen, Modifier.weight(1f))
                    Stat("Treats", "${r.unhealthy}", TreatPink, Modifier.weight(1f))
                    Stat("Distance", "${r.distance} m", InkWhite, Modifier.weight(1f))
                    Stat("Best streak", "${r.bestStreak}", Gold, Modifier.weight(1f))
                }
                GlowButton("Replay", Modifier.fillMaxWidth()) { startRun() }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlowButton("Characters", Modifier.weight(1f), primary = false) { toIntro() }
                    GlowButton("Fitness tracker", Modifier.weight(1f), primary = false) { finish() }
                }
            }
        }
    }

    @Composable private fun Stat(label: String, value: String, color: Color, modifier: Modifier) {
        Column(modifier.clip(RoundedCornerShape(12.dp)).background(Color(0x22FFFFFF)).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, color = color, fontWeight = FontWeight.Black, fontSize = 16.sp)
            Text(label, color = MutedText, fontSize = 10.sp)
        }
    }

    @Suppress("unused") private fun label(r: RunState) = physiqueLabel(r.athletic, r.fat, r.female)
}
