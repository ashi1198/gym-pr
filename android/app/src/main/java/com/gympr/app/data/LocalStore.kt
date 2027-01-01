package com.gympr.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private val Context.localDataStore by preferencesDataStore(name = "gympr_local")

/** One exercise logged in a normal training session (not a PR). */
@Serializable
data class WorkoutEntry(
    val id: String,
    val date: String, // yyyy-MM-dd
    val exerciseName: String,
    val sets: Int,
    val reps: Int,
    val weightKg: Double, // 0 = bodyweight
    val loggedAt: Long
) {
    val volumeKg: Double get() = sets * reps * weightKg
    val totalReps: Int get() = sets * reps
}

/**
 * A saved reminder. Two kinds:
 *  - at a time:  hour/minute (+ optional weekdays), e.g. "Gym 18:00 Mon-Fri"
 *  - repeating:  intervalMinutes > 0, e.g. "Water every 90 minutes" (7:00-22:00)
 *
 * `days` uses java.util.Calendar numbering (Sunday = 1 ... Saturday = 7);
 * an empty list means every day.
 */
@Serializable
data class Reminder(
    val id: String,
    val type: String, // GYM | WATER | FOOD | CUSTOM
    val label: String,
    val hour: Int = 18,
    val minute: Int = 0,
    val days: List<Int> = emptyList(),
    val intervalMinutes: Int = 0,
    val enabled: Boolean = true
)

/** What the calorie/macro targets are calculated from. sex = "M"/"F"; activity = SEDENTARY/LIGHT/MODERATE/VERY; goal = LOSE/MAINTAIN/GAIN. */
@Serializable
data class DietProfile(
    val sex: String = "M",
    val age: Int = 25,
    val heightCm: Int = 170,
    val weightKg: Double = 70.0,
    val activity: String = "MODERATE",
    val goal: String = "MAINTAIN"
)

/** One thing eaten. meal = BREAKFAST / LUNCH / DINNER / SNACK. */
@Serializable
data class FoodEntry(
    val id: String,
    val date: String, // yyyy-MM-dd
    val meal: String,
    val name: String,
    val calories: Int,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val loggedAt: Long
)

/** Glasses of water drunk on one day. */
@Serializable
data class WaterDay(val date: String, val glasses: Int)

/**
 * On-phone storage for the workout log and reminders — nothing here touches
 * the backend. Each list is stored as one JSON string inside DataStore.
 */
class LocalStore(private val context: Context, val accountId: String) {
    init { require(accountId.isNotBlank()) }

    private fun accountKey(name: String) = stringPreferencesKey("account/$accountId/$name")

    private val json = Json { ignoreUnknownKeys = true }
    private val workoutSerializer = ListSerializer(WorkoutEntry.serializer())
    private val reminderSerializer = ListSerializer(Reminder.serializer())
    private val foodSerializer = ListSerializer(FoodEntry.serializer())
    private val waterSerializer = ListSerializer(WaterDay.serializer())

    private val workoutKey = accountKey("workout_entries")
    private val reminderKey = accountKey("reminders")
    private val profileKey = accountKey("diet_profile")
    private val foodKey = accountKey("food_entries")
    private val waterKey = accountKey("water_days")

    private fun decodeWorkouts(raw: String?): List<WorkoutEntry> =
        raw?.let { runCatching { json.decodeFromString(workoutSerializer, it) }.getOrNull() }.orEmpty()

    private fun decodeReminders(raw: String?): List<Reminder> =
        raw?.let { runCatching { json.decodeFromString(reminderSerializer, it) }.getOrNull() }.orEmpty()

    private fun decodeFoods(raw: String?): List<FoodEntry> =
        raw?.let { runCatching { json.decodeFromString(foodSerializer, it) }.getOrNull() }.orEmpty()

    private fun decodeWater(raw: String?): List<WaterDay> =
        raw?.let { runCatching { json.decodeFromString(waterSerializer, it) }.getOrNull() }.orEmpty()

    val workouts: Flow<List<WorkoutEntry>> =
        context.localDataStore.data.map { decodeWorkouts(it[workoutKey]) }

    val reminders: Flow<List<Reminder>> =
        context.localDataStore.data.map { decodeReminders(it[reminderKey]) }

    // ---- Diet ----

    val dietProfile: Flow<DietProfile?> = context.localDataStore.data.map { prefs ->
        prefs[profileKey]?.let { runCatching { json.decodeFromString(DietProfile.serializer(), it) }.getOrNull() }
    }

    val foods: Flow<List<FoodEntry>> = context.localDataStore.data.map { decodeFoods(it[foodKey]) }

    val water: Flow<List<WaterDay>> = context.localDataStore.data.map { decodeWater(it[waterKey]) }

    suspend fun saveDietProfile(profile: DietProfile) {
        context.localDataStore.edit { prefs ->
            prefs[profileKey] = json.encodeToString(DietProfile.serializer(), profile)
        }
    }

    suspend fun addFood(entry: FoodEntry) {
        context.localDataStore.edit { prefs ->
            val updated = (decodeFoods(prefs[foodKey]) + entry).takeLast(MAX_FOOD_ENTRIES)
            prefs[foodKey] = json.encodeToString(foodSerializer, updated)
        }
    }

    suspend fun deleteFood(id: String) {
        context.localDataStore.edit { prefs ->
            val updated = decodeFoods(prefs[foodKey]).filterNot { it.id == id }
            prefs[foodKey] = json.encodeToString(foodSerializer, updated)
        }
    }

    suspend fun setWater(date: String, glasses: Int) {
        context.localDataStore.edit { prefs ->
            val others = decodeWater(prefs[waterKey]).filterNot { it.date == date }
            val updated = (others + WaterDay(date, glasses.coerceAtLeast(0))).takeLast(60)
            prefs[waterKey] = json.encodeToString(waterSerializer, updated)
        }
    }

    suspend fun addWorkout(entry: WorkoutEntry) {
        context.localDataStore.edit { prefs ->
            val updated = (decodeWorkouts(prefs[workoutKey]) + entry).takeLast(MAX_WORKOUT_ENTRIES)
            prefs[workoutKey] = json.encodeToString(workoutSerializer, updated)
        }
    }

    suspend fun deleteWorkout(id: String) {
        context.localDataStore.edit { prefs ->
            val updated = decodeWorkouts(prefs[workoutKey]).filterNot { it.id == id }
            prefs[workoutKey] = json.encodeToString(workoutSerializer, updated)
        }
    }

    /** Adds the reminder, or replaces the one with the same id. */
    suspend fun upsertReminder(reminder: Reminder) {
        context.localDataStore.edit { prefs ->
            val current = decodeReminders(prefs[reminderKey])
            val updated = if (current.any { it.id == reminder.id }) {
                current.map { if (it.id == reminder.id) reminder else it }
            } else {
                current + reminder
            }
            prefs[reminderKey] = json.encodeToString(reminderSerializer, updated)
        }
    }

    suspend fun deleteReminder(id: String) {
        context.localDataStore.edit { prefs ->
            val updated = decodeReminders(prefs[reminderKey]).filterNot { it.id == id }
            prefs[reminderKey] = json.encodeToString(reminderSerializer, updated)
        }
    }

    private companion object {
        const val MAX_WORKOUT_ENTRIES = 500
        const val MAX_FOOD_ENTRIES = 1000
    }
}
