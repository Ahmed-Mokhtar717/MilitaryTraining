package com.example.militarytraining

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class ExerciseOverride(val sets: Int, val reps: String, val restSeconds: Int)

data class SessionRecord(
    val exerciseName: String,
    val setsDone: Int,
    val completedAt: Long
)

class WorkoutDb(context: Context) : SQLiteOpenHelper(context, "military_training.db", null, 2) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE completed (exercise_id TEXT PRIMARY KEY, completed_at INTEGER NOT NULL, sets_done INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE settings (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
        db.execSQL("CREATE TABLE exercise_overrides (exercise_id TEXT PRIMARY KEY, sets INTEGER NOT NULL, reps TEXT NOT NULL, rest_seconds INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE sessions (id INTEGER PRIMARY KEY AUTOINCREMENT, exercise_id TEXT NOT NULL, exercise_name TEXT NOT NULL, sets_done INTEGER NOT NULL, completed_at INTEGER NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("CREATE TABLE IF NOT EXISTS exercise_overrides (exercise_id TEXT PRIMARY KEY, sets INTEGER NOT NULL, reps TEXT NOT NULL, rest_seconds INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS sessions (id INTEGER PRIMARY KEY AUTOINCREMENT, exercise_id TEXT NOT NULL, exercise_name TEXT NOT NULL, sets_done INTEGER NOT NULL, completed_at INTEGER NOT NULL)")
        }
    }

    fun markCompleted(exercise: Exercise, sets: Int) {
        val now = System.currentTimeMillis()
        val values = ContentValues().apply {
            put("exercise_id", exercise.id); put("completed_at", now); put("sets_done", sets)
        }
        writableDatabase.insertWithOnConflict("completed", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        val session = ContentValues().apply {
            put("exercise_id", exercise.id); put("exercise_name", exercise.name)
            put("sets_done", sets); put("completed_at", now)
        }
        writableDatabase.insert("sessions", null, session)
    }

    fun isCompleted(exerciseId: String): Boolean =
        readableDatabase.rawQuery("SELECT 1 FROM completed WHERE exercise_id=?", arrayOf(exerciseId)).use { it.moveToFirst() }

    fun completedCount(): Int =
        readableDatabase.rawQuery("SELECT COUNT(*) FROM completed", null).use { if (it.moveToFirst()) it.getInt(0) else 0 }

    fun completedSets(): Int =
        readableDatabase.rawQuery("SELECT COALESCE(SUM(sets_done),0) FROM completed", null).use { if (it.moveToFirst()) it.getInt(0) else 0 }

    fun sessionHistory(limit: Int = 30): List<SessionRecord> {
        val result = mutableListOf<SessionRecord>()
        readableDatabase.rawQuery(
            "SELECT exercise_name, sets_done, completed_at FROM sessions ORDER BY completed_at DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) result += SessionRecord(c.getString(0), c.getInt(1), c.getLong(2))
        }
        return result
    }

    fun saveOverride(id: String, sets: Int, reps: String, rest: Int) {
        val v = ContentValues().apply {
            put("exercise_id", id); put("sets", sets.coerceIn(1, 20))
            put("reps", reps.take(80)); put("rest_seconds", rest.coerceIn(0, 900))
        }
        writableDatabase.insertWithOnConflict("exercise_overrides", null, v, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getOverride(id: String): ExerciseOverride? =
        readableDatabase.rawQuery(
            "SELECT sets,reps,rest_seconds FROM exercise_overrides WHERE exercise_id=?", arrayOf(id)
        ).use { if (it.moveToFirst()) ExerciseOverride(it.getInt(0), it.getString(1), it.getInt(2)) else null }

    fun clearOverrides() { writableDatabase.delete("exercise_overrides", null, null) }
    fun saveSetting(key: String, value: String) {
        val v = ContentValues().apply { put("key", key); put("value", value) }
        writableDatabase.insertWithOnConflict("settings", null, v, SQLiteDatabase.CONFLICT_REPLACE)
    }
    fun getSetting(key: String, fallback: String): String =
        readableDatabase.rawQuery("SELECT value FROM settings WHERE key=?", arrayOf(key)).use {
            if (it.moveToFirst()) it.getString(0) else fallback
        }
    fun resetProgress() {
        writableDatabase.delete("completed", null, null)
        writableDatabase.delete("sessions", null, null)
    }
}
