package com.gympr.app.ui.screens.train

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gympr.app.data.LocalStore
import com.gympr.app.data.Reminder
import com.gympr.app.data.WorkoutEntry
import com.gympr.app.reminders.ReminderScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

data class TrainUiState(
    val workouts: List<WorkoutEntry> = emptyList(),
    val reminders: List<Reminder> = emptyList()
)

/**
 * The Train tab: a daily workout log and reminders/timers. All of it lives on
 * the phone (LocalStore) — no backend involved.
 */
class TrainViewModel(
    private val store: LocalStore,
    private val appContext: Context
) : ViewModel() {

    val uiState: StateFlow<TrainUiState> =
        combine(store.workouts, store.reminders) { workouts, reminders -> TrainUiState(workouts, reminders) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TrainUiState())

    fun addWorkout(exerciseName: String, sets: Int, reps: Int, weightKg: Double) {
        viewModelScope.launch {
            store.addWorkout(
                WorkoutEntry(
                    id = UUID.randomUUID().toString(),
                    date = LocalDate.now().toString(),
                    exerciseName = exerciseName,
                    sets = sets,
                    reps = reps,
                    weightKg = weightKg,
                    loggedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun deleteWorkout(id: String) {
        viewModelScope.launch { store.deleteWorkout(id) }
    }

    /** Saves the reminder and (re)sets or cancels its alarm to match. */
    fun saveReminder(reminder: Reminder) {
        viewModelScope.launch {
            store.upsertReminder(reminder)
            if (reminder.enabled) ReminderScheduler.schedule(appContext, reminder, store.accountId)
            else ReminderScheduler.cancel(appContext, reminder)
        }
    }

    fun newReminderId(): String = UUID.randomUUID().toString()

    fun deleteReminder(reminder: Reminder) {
        viewModelScope.launch {
            ReminderScheduler.cancel(appContext, reminder)
            store.deleteReminder(reminder.id)
        }
    }
}
