package com.gympr.app.ui.screens.train

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessAlarm
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.gympr.app.data.Reminder
import com.gympr.app.data.WorkoutEntry
import com.gympr.app.navigation.Routes
import com.gympr.app.ui.components.EmptyNote
import com.gympr.app.ui.components.ExerciseIconBadge
import com.gympr.app.ui.components.GymprBottomNav
import com.gympr.app.ui.components.GymprButton
import com.gympr.app.ui.components.GymprCard
import com.gympr.app.ui.components.GymprTextField
import com.gympr.app.ui.components.Pill
import com.gympr.app.ui.components.SectionLabel
import com.gympr.app.ui.theme.AccentLime
import com.gympr.app.ui.theme.Background
import com.gympr.app.ui.theme.BorderSubtle
import com.gympr.app.ui.theme.TextPrimary
import com.gympr.app.ui.theme.TextSecondary
import java.time.LocalDate
import java.util.Calendar

/** Exercises offered in the workout log picker. Names containing the usual keywords get matching icons. */
private val LOG_EXERCISES = listOf(
    "Pushups", "Pullups", "Squat", "Deadlift", "Bench Press", "Overhead Press",
    "Barbell Row", "Lunges", "Dips", "Plank"
)

@Composable
fun TrainScreen(viewModel: TrainViewModel, onNavigate: (String) -> Unit, reminders: Boolean = false) {
    val state by viewModel.uiState.collectAsState()
    var section by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(if (reminders) 1 else 0) } // 0 = workout log, 1 = reminders

    Scaffold(
        containerColor = Background,
        bottomBar = { GymprBottomNav(currentRoute = Routes.TRAIN, onNavigate = onNavigate) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(Background)
                .padding(padding)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { Spacer(Modifier.height(8.dp)) }
            item { Text("Train", style = MaterialTheme.typography.headlineMedium, color = TextPrimary) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Workout log", section == 0, { section = 0 })
                    Pill("Reminders", section == 1, { section = 1 })
                }
            }
            if (section == 0) workoutItems(state.workouts, viewModel) else reminderItems(state.reminders, viewModel)
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

// ---------------------------------------------------------------------------
// Workout log
// ---------------------------------------------------------------------------

private fun LazyListScope.workoutItems(workouts: List<WorkoutEntry>, viewModel: TrainViewModel) {
    val today = LocalDate.now().toString()
    val todays = workouts.filter { it.date == today }

    item {
        GymprCard {
            SectionLabel("Today")
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Stat("${todays.sumOf { it.sets }}", "sets")
                Stat("${todays.sumOf { it.totalReps }}", "reps")
                Stat(formatKg(todays.sumOf { it.volumeKg }), "kg lifted")
            }
        }
    }

    item { AddWorkoutForm(onAdd = viewModel::addWorkout) }

    val byDay = workouts.sortedByDescending { it.loggedAt }.groupBy { it.date }.entries.take(7)
    if (byDay.isEmpty()) {
        item { EmptyNote("Nothing logged yet. Add your first exercise above.") }
    }
    byDay.forEach { (date, entries) ->
        item {
            GymprCard {
                SectionLabel(if (date == today) "Today" else date)
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    entries.forEach { entry ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ExerciseIconBadge(name = entry.exerciseName, size = 36.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.exerciseName, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                val load = if (entry.weightKg > 0) " @ ${formatKg(entry.weightKg)} kg" else ""
                                Text("${entry.sets} × ${entry.reps}$load", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            IconButton(onClick = { viewModel.deleteWorkout(entry.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = AccentLime)
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}

@Composable
private fun AddWorkoutForm(onAdd: (String, Int, Int, Double) -> Unit) {
    var exercise by remember { mutableStateOf(LOG_EXERCISES.first()) }
    var sets by remember { mutableStateOf("3") }
    var reps by remember { mutableStateOf("10") }
    var weight by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    GymprCard {
        SectionLabel("Log an exercise")
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LOG_EXERCISES.forEach { name -> Pill(name, exercise == name, { exercise = name }) }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GymprTextField(sets, { sets = it }, "Sets", Modifier.weight(1f), KeyboardType.Number)
            GymprTextField(reps, { reps = it }, "Reps", Modifier.weight(1f), KeyboardType.Number)
            GymprTextField(weight, { weight = it }, "Weight", Modifier.weight(1f), KeyboardType.Decimal, suffix = "kg")
        }
        Text("Leave weight empty for bodyweight exercises.", style = MaterialTheme.typography.bodySmall, color = TextSecondary, modifier = Modifier.padding(top = 4.dp))
        error?.let { Text(it, color = AccentLime, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp)) }
        Spacer(Modifier.height(10.dp))
        GymprButton(
            "Add to today",
            onClick = {
                val s = sets.toIntOrNull()
                val r = reps.toIntOrNull()
                val w = if (weight.isBlank()) 0.0 else weight.toDoubleOrNull()
                if (s == null || s <= 0 || r == null || r <= 0 || w == null || w < 0) {
                    error = "Enter sets and reps as whole numbers, and a valid weight"
                } else {
                    error = null
                    onAdd(exercise, s, r, w)
                    weight = ""
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

// ---------------------------------------------------------------------------
// Reminders & timers
// ---------------------------------------------------------------------------

private fun LazyListScope.reminderItems(reminders: List<Reminder>, viewModel: TrainViewModel) {
    item { AddReminderForm(viewModel) }

    if (reminders.isEmpty()) {
        item { EmptyNote("No reminders yet. Add one above — gym time, water, meals, anything.") }
    }
    reminders.sortedWith(compareBy({ it.intervalMinutes > 0 }, { it.hour }, { it.minute })).forEach { reminder ->
        item {
            GymprCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(reminderIcon(reminder.type), contentDescription = null, tint = AccentLime, modifier = Modifier.size(28.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(reminder.label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        Text(describeSchedule(reminder), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Switch(
                        checked = reminder.enabled,
                        onCheckedChange = { viewModel.saveReminder(reminder.copy(enabled = it)) },
                        colors = SwitchDefaults.colors(checkedTrackColor = AccentLime, checkedThumbColor = Background, uncheckedTrackColor = BorderSubtle)
                    )
                    IconButton(onClick = { viewModel.deleteReminder(reminder) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = TextSecondary)
                    }
                }
            }
        }
    }
}

private fun reminderIcon(type: String): ImageVector = when (type) {
    "GYM" -> Icons.Filled.FitnessCenter
    "WATER" -> Icons.Filled.WaterDrop
    "FOOD" -> Icons.Filled.Restaurant
    else -> Icons.Filled.AccessAlarm
}

private val DAY_LABELS = listOf("S" to Calendar.SUNDAY, "M" to Calendar.MONDAY, "T" to Calendar.TUESDAY, "W" to Calendar.WEDNESDAY, "T" to Calendar.THURSDAY, "F" to Calendar.FRIDAY, "S" to Calendar.SATURDAY)
private val DAY_NAMES = mapOf(
    Calendar.SUNDAY to "Sun", Calendar.MONDAY to "Mon", Calendar.TUESDAY to "Tue", Calendar.WEDNESDAY to "Wed",
    Calendar.THURSDAY to "Thu", Calendar.FRIDAY to "Fri", Calendar.SATURDAY to "Sat"
)

private fun describeSchedule(r: Reminder): String {
    if (r.intervalMinutes > 0) {
        val every = if (r.intervalMinutes % 60 == 0) "${r.intervalMinutes / 60} h" else "${r.intervalMinutes} min"
        return "Every $every, 7:00 to 22:00"
    }
    val time = "%02d:%02d".format(r.hour, r.minute)
    val days = if (r.days.isEmpty() || r.days.size == 7) "Every day" else r.days.sorted().joinToString(" ") { DAY_NAMES[it].orEmpty() }
    return "$days · $time"
}

@Composable
private fun AddReminderForm(viewModel: TrainViewModel) {
    val context = LocalContext.current
    var type by remember { mutableStateOf("GYM") }
    var label by remember { mutableStateOf("Gym time") }
    var repeating by remember { mutableStateOf(false) }
    var hour by remember { mutableStateOf("18") }
    var minute by remember { mutableStateOf("00") }
    var interval by remember { mutableStateOf("90") }
    var days by remember { mutableStateOf(setOf<Int>()) }
    var error by remember { mutableStateOf<String?>(null) }

    // Android 13+ needs the user's OK before any notification can show.
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun pickType(newType: String, defaultLabel: String, isRepeating: Boolean) {
        type = newType
        label = defaultLabel
        repeating = isRepeating
    }

    GymprCard {
        SectionLabel("New reminder")
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Gym", type == "GYM", { pickType("GYM", "Gym time", false) })
            Pill("Water", type == "WATER", { pickType("WATER", "Drink water", true) })
            Pill("Meal", type == "FOOD", { pickType("FOOD", "Meal time", false) })
            Pill("Custom", type == "CUSTOM", { pickType("CUSTOM", "", false) })
        }
        Spacer(Modifier.height(10.dp))
        GymprTextField(label, { label = it }, "Label", Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("At a time", !repeating, { repeating = false })
            Pill("Every few minutes", repeating, { repeating = true })
        }
        Spacer(Modifier.height(10.dp))
        if (repeating) {
            GymprTextField(interval, { interval = it }, "Repeat every", Modifier.fillMaxWidth(), KeyboardType.Number, suffix = "min")
            Text("Repeats between 7:00 and 22:00.", style = MaterialTheme.typography.bodySmall, color = TextSecondary, modifier = Modifier.padding(top = 4.dp))
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GymprTextField(hour, { hour = it }, "Hour (0-23)", Modifier.weight(1f), KeyboardType.Number)
                GymprTextField(minute, { minute = it }, "Minute", Modifier.weight(1f), KeyboardType.Number)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DAY_LABELS.forEach { (text, day) ->
                    Pill(text, day in days, { days = if (day in days) days - day else days + day })
                }
            }
            Text("No days selected means every day.", style = MaterialTheme.typography.bodySmall, color = TextSecondary, modifier = Modifier.padding(top = 4.dp))
        }
        error?.let { Text(it, color = AccentLime, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp)) }
        Spacer(Modifier.height(12.dp))
        GymprButton(
            "Save reminder",
            onClick = {
                val h = hour.toIntOrNull()
                val m = minute.toIntOrNull()
                val every = interval.toIntOrNull()
                when {
                    label.isBlank() -> error = "Give the reminder a label"
                    repeating && (every == null || every < 15) -> error = "Repeat at least every 15 minutes"
                    !repeating && (h == null || h !in 0..23 || m == null || m !in 0..59) -> error = "Enter a valid time"
                    else -> {
                        error = null
                        if (Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        viewModel.saveReminder(
                            Reminder(
                                id = viewModel.newReminderId(),
                                type = type,
                                label = label.trim(),
                                hour = h ?: 18,
                                minute = m ?: 0,
                                days = if (repeating) emptyList() else days.sorted(),
                                intervalMinutes = if (repeating) (every ?: 0) else 0,
                                enabled = true
                            )
                        )
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun formatKg(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else "%.1f".format(value)
