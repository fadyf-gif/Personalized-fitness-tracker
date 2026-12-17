package com.fady.fitness.game

import android.content.Context
import com.fady.fitness.game.logic.GameSave
import com.google.gson.Gson
import java.io.File

/**
 * Game data lives in its own file, separate from profiles, workouts and food logs. Nothing here is
 * read by, or written to, the fitness tracker's real records.
 */
object GameStore {
    private val gson = Gson()
    private fun file(context: Context) = File(context.filesDir, "journey-to-fitness.json")

    fun load(context: Context): GameSave = runCatching {
        val f = file(context)
        if (!f.exists()) GameSave() else gson.fromJson(f.readText(), GameSave::class.java) ?: GameSave()
    }.getOrDefault(GameSave())

    fun save(context: Context, s: GameSave) {
        runCatching {
            val f = file(context)
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(gson.toJson(s))
            if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
        }
    }
}
