package com.fady.fitness.game

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlin.random.Random

/** One entry of game/music/tracks.json: a licence-verified, locally bundled track. */
data class MusicTrack(
    val id: String = "", val title: String = "", val artist: String = "", val role: String = "gameplay",
    val file: String = "", val source: String = "", val license: String = "", val licenseUrl: String = "",
    val contentIdRegistered: Boolean = false, val aiGenerated: Boolean = false, val verified: String = "", val note: String? = null
)

/**
 * Offline audio for Journey to Fitness.
 *  - Music: gapless looping (two chained MediaPlayers via setNextMediaPlayer), gameplay playlist that rotates per run,
 *    a separate finish-line celebration track, and smooth volume crossfades between them.
 *  - Sound effects: SoundPool with variations and pitch for healthy pickups, streak tiers and playful treat sounds.
 *  - Separate music / effects volumes, mute, and pause/resume tied to the activity lifecycle.
 * Only files that exist in assets are used; missing licensed tracks fall back to the built-in generated loops.
 */
class GameAudio(private val context: Context) {
    // ------------------------------------------------------------------ settings
    var muted = false
        set(v) { field = v; applyVolumes() }
    var musicOn = true
        set(v) { field = v; applyVolumes() }
    var musicVolume = 0.7f
        set(v) { field = v.coerceIn(0f, 1f); applyVolumes() }
    var sfxVolume = 0.9f
        set(v) { field = v.coerceIn(0f, 1f) }

    // ------------------------------------------------------------------ tracks
    val tracks: List<MusicTrack> = runCatching {
        val json = context.assets.open("game/music/tracks.json").bufferedReader().use { it.readText() }
        Gson().fromJson<List<MusicTrack>>(json, object : TypeToken<List<MusicTrack>>() {}.type)
    }.getOrDefault(emptyList()).filter { assetExists("game/${it.file}") }

    private val gameplayFiles: List<String> =
        tracks.filter { it.role == "gameplay" }.map { "game/${it.file}" }.ifEmpty { listOf("game/sounds/music.ogg") }
    private val celebrationFile: String =
        tracks.firstOrNull { it.role == "celebration" }?.let { "game/${it.file}" } ?: "game/sounds/celebration.ogg"
    private var playlistIndex = Random.nextInt(gameplayFiles.size)
    val usingLicensedMusic get() = tracks.isNotEmpty()

    private fun assetExists(path: String) = runCatching { context.assets.openFd(path).close(); true }.getOrDefault(false)

    // ------------------------------------------------------------------ gapless looping
    private inner class Loop(val path: String) {
        private var current: MediaPlayer? = create()
        private var next: MediaPlayer? = null
        var gain = 0f
            set(v) { field = v; setVol() }
        init { chain() }

        private fun create(): MediaPlayer? = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                context.assets.openFd(path).use { setDataSource(it.fileDescriptor, it.startOffset, it.length) }
                prepare()
            }
        }.getOrNull()

        /** Queue a second player so the track restarts with no gap when the first one completes. */
        private fun chain() {
            val cur = current ?: return
            next = create()?.also { n -> runCatching { cur.setNextMediaPlayer(n) } }
            cur.setOnCompletionListener { done ->
                done.release()
                current = next
                setVol()
                chain()
            }
            setVol()
        }

        private fun setVol() {
            val v = effectiveMusic() * gain
            runCatching { current?.setVolume(v, v) }
            runCatching { next?.setVolume(v, v) }
        }
        fun refresh() = setVol()
        fun play() { runCatching { current?.takeIf { !it.isPlaying }?.start() } }
        fun pause() { runCatching { current?.takeIf { it.isPlaying }?.pause() } }
        fun release() { runCatching { current?.release() }; runCatching { next?.release() }; current = null; next = null }
    }

    private var gameplay: Loop? = null
    private var celebration: Loop? = null
    private var paused = false
    private val handler = Handler(Looper.getMainLooper())

    private fun effectiveMusic() = if (muted || !musicOn) 0f else musicVolume

    private fun applyVolumes() { gameplay?.refresh(); celebration?.refresh() }

    /** Fades a loop's gain to [target] over [ms]; releases it when faded out if [releaseAtEnd]. */
    private fun fade(loop: Loop, target: Float, ms: Long, releaseAtEnd: Boolean = false) {
        val start = loop.gain
        val t0 = System.currentTimeMillis()
        val tick = object : Runnable {
            override fun run() {
                val k = ((System.currentTimeMillis() - t0).toFloat() / ms).coerceIn(0f, 1f)
                val e = k * k * (3f - 2f * k)
                loop.gain = start + (target - start) * e
                if (k < 1f) handler.postDelayed(this, 30)
                else if (releaseAtEnd) { loop.release(); if (loop === celebration) celebration = null; if (loop === gameplay) gameplay = null }
            }
        }
        handler.post(tick)
    }

    // ------------------------------------------------------------------ music API
    /** Intro / menu: gameplay music at a softer level. */
    fun menuMusic() = startGameplay(level = 0.55f, newTrack = false)

    /** Gameplay loop. A new run rotates to the next licensed track. */
    fun startGameplay(level: Float = 1f, newTrack: Boolean = true) {
        celebration?.let { fade(it, 0f, 700, releaseAtEnd = true) }
        if (newTrack && gameplay != null && gameplayFiles.size > 1) {
            gameplay?.let { fade(it, 0f, 600, releaseAtEnd = true) }
            gameplay = null
            playlistIndex = (playlistIndex + 1) % gameplayFiles.size
        }
        val g = gameplay ?: Loop(gameplayFiles[playlistIndex]).also { gameplay = it }
        if (!paused) g.play()
        fade(g, level, 800)
    }

    /** Finish line: stinger, then crossfade gameplay -> celebration soundtrack. */
    fun startCelebration() {
        play("finish", 1f)
        gameplay?.let { fade(it, 0f, 1200, releaseAtEnd = true) }
        val c = celebration ?: Loop(celebrationFile).also { celebration = it }
        handler.postDelayed({ if (!paused) c.play(); fade(c, 1f, 1400) }, 650)
    }

    fun pauseAll() {
        paused = true
        gameplay?.pause(); celebration?.pause()
        pool.autoPause()
    }

    fun resumeAll() {
        paused = false
        gameplay?.play(); celebration?.play()
        pool.autoResume()
    }

    /** Pause menu: music ducks rather than stopping abruptly. */
    fun duck(on: Boolean) { gameplay?.let { fade(it, if (on) 0.25f else 1f, 350) } }

    // ------------------------------------------------------------------ sound effects
    private val pool = SoundPool.Builder().setMaxStreams(8)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .build()
    private val ids = HashMap<String, Int>()

    init {
        for (n in listOf("collect_healthy", "collect_healthy_2", "collect_unhealthy", "unhealthy_boing", "unhealthy_squish", "unhealthy_honk",
            "streak_1", "streak_2", "streak_3", "swipe", "jump", "slide", "combo", "finish")) {
            runCatching { context.assets.openFd("game/sounds/$n.ogg").use { ids[n] = pool.load(it, 1) } }
        }
    }

    fun play(name: String, volume: Float = 0.9f, rate: Float = 1f) {
        if (muted) return
        val v = (volume * sfxVolume).coerceIn(0f, 1f)
        if (v <= 0f) return
        ids[name]?.let { pool.play(it, v, v, 1, 0, rate.coerceIn(0.5f, 2f)) }
    }

    private var healthyFlip = false

    /** Healthy pickup: alternates two chimes; pitch climbs gently with the streak so runs feel like they build. */
    fun healthyPickup(streak: Int) {
        healthyFlip = !healthyFlip
        play(if (healthyFlip) "collect_healthy" else "collect_healthy_2", 0.85f, 1f + 0.035f * (streak % 8))
        when {
            streak > 0 && streak % 9 == 0 -> play("streak_3", 0.8f)
            streak > 0 && streak % 6 == 0 -> play("streak_2", 0.75f)
            streak == 3 -> play("streak_1", 0.7f)
        }
    }

    private val treatSounds = listOf("unhealthy_boing", "unhealthy_squish", "unhealthy_honk", "collect_unhealthy")
    private var lastTreat = -1

    /** Unhealthy pickup: a playful cartoon sound, never the same one twice in a row. */
    fun treatPickup() {
        var i = Random.nextInt(treatSounds.size)
        if (i == lastTreat) i = (i + 1) % treatSounds.size
        lastTreat = i
        play(treatSounds[i], 0.85f, 0.95f + Random.nextFloat() * 0.1f)
    }

    fun release() {
        handler.removeCallbacksAndMessages(null)
        gameplay?.release(); celebration?.release()
        gameplay = null; celebration = null
        pool.release()
    }
}
