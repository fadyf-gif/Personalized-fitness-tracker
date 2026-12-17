package com.fady.fitness.game

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool

/** Sound effects (SoundPool) and looping music (MediaPlayer), all from bundled assets. */
class GameAudio(private val context: Context) {
    private val pool = SoundPool.Builder().setMaxStreams(6)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .build()
    private val ids = HashMap<String, Int>()
    private var music: MediaPlayer? = null
    var muted = false
        set(v) { field = v; updateMusicVolume() }
    var musicOn = true
        set(v) { field = v; updateMusicVolume() }

    init {
        for (n in listOf("collect_healthy", "collect_unhealthy", "swipe", "jump", "combo", "finish")) {
            runCatching { context.assets.openFd("game/sounds/$n.ogg").use { ids[n] = pool.load(it, 1) } }
        }
    }

    fun play(name: String, volume: Float = 0.9f) {
        if (muted) return
        ids[name]?.let { pool.play(it, volume, volume, 1, 0, 1f) }
    }

    fun startMusic() {
        if (music == null) {
            music = runCatching {
                MediaPlayer().apply {
                    context.assets.openFd("game/sounds/music.ogg").use { setDataSource(it.fileDescriptor, it.startOffset, it.length) }
                    isLooping = true
                    prepare()
                }
            }.getOrNull()
        }
        updateMusicVolume()
        music?.let { if (!it.isPlaying) it.start() }
    }

    fun pauseMusic() { runCatching { music?.takeIf { it.isPlaying }?.pause() } }

    private fun updateMusicVolume() {
        val v = if (muted || !musicOn) 0f else 0.35f
        runCatching { music?.setVolume(v, v) }
    }

    fun release() {
        runCatching { music?.release() }
        music = null
        pool.release()
    }
}
