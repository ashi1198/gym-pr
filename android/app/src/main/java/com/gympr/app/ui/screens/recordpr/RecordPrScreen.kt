package com.gympr.app.ui.screens.recordpr

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.gympr.app.network.ExerciseDto
import com.gympr.app.ui.components.*
import com.gympr.app.ui.theme.*
import java.io.File

@Composable
fun RecordPrScreen(
    viewModel: RecordPrViewModel,
    onSaved: () -> Unit,
    onBack: () -> Unit,
    onFindGym: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .safeDrawingPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = Gutter, vertical = 12.dp)
    ) {
        BackAction(onBack)
        PageTitle("New PR")
        Spacer(Modifier.height(4.dp))

        when {
            state.isLoading -> CircularProgressIndicator(color = AccentLime, modifier = Modifier.padding(top = 24.dp))

            state.saved != null -> SavedCard(saved = state.saved!!, onDone = onSaved)

            state.exercises.isEmpty() -> GymprCard {
                Text(
                    state.errorMessage ?: "There are no exercises available yet.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            else -> RecordForm(state = state, viewModel = viewModel, onFindGym = onFindGym)
        }
    }
}

@Composable
private fun RecordForm(state: RecordPrUiState, viewModel: RecordPrViewModel, onFindGym: () -> Unit) {
    if (state.gymName != null) {
        Text(
            text = "Counts on ${state.gymName}'s leaderboard and the all-gyms board",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
    } else {
        Text(
            text = "Counts on the all-gyms leaderboard and your progress. Join a gym to compete on its leaderboard too.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        TextButton(onClick = onFindGym) { Text("Find a gym", color = AccentLime) }
    }
    Spacer(Modifier.height(16.dp))

    SectionLabel("Choose an exercise")
    Spacer(Modifier.height(8.dp))
    Choice("Exercise", state.exercises.map { it.name }, state.exercises.indexOfFirst {
        it.id == state.selectedExercise?.id
    }) { viewModel.selectExercise(state.exercises[it]) }

    state.selectedExercise?.let { exercise ->
        Spacer(Modifier.height(16.dp))
        Disclosure("Technique · " + exercise.name) { HowToCard(exercise = exercise) }
    }

    Spacer(Modifier.height(16.dp))
    SectionLabel("Your result")
    Spacer(Modifier.height(8.dp))
    val unit = unitLabel(state.selectedExercise?.unit ?: "REPS")
    GymprTextField(
        value = state.resultValue,
        onValueChange = viewModel::onResultChange,
        label = "Result",
        keyboardType = KeyboardType.Decimal,
        suffix = unit,
        modifier = Modifier.fillMaxWidth()
    )
    state.currentBest?.let { best ->
        Spacer(Modifier.height(6.dp))
        Text(
            "Your current best: ${formatNumber(best)} $unit — beat it to set a new PR",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
    }

    state.errorMessage?.let {
        Spacer(Modifier.height(8.dp))
        Text(it, color = AccentLime, style = MaterialTheme.typography.bodySmall)
    }

    Spacer(Modifier.height(16.dp))
    Text("Optional MP4, up to 60 seconds and 16 MB. " +
        if (state.gymId == null) "Solo proof stays private." else "Your gym owner can review attached proof.",
        style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    Spacer(Modifier.height(12.dp))
    VideoProof(
        file = state.videoFile,
        onRecorded = viewModel::onVideoRecorded,
        onRemove = viewModel::clearVideo,
        onError = viewModel::showError
    )
    Spacer(Modifier.height(8.dp))
    GymprButton(
        text = if (state.isSaving) "Saving..." else "Save PR",
        onClick = viewModel::savePr,
        enabled = !state.isSaving,
        modifier = Modifier.fillMaxWidth()
    )
}

/** Reference card: the exercise icon (or your own photo, see ExerciseVisuals.kt) plus form cues. */
@Composable
private fun HowToCard(exercise: ExerciseDto) {
    GymprCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ExerciseIconBadge(name = exercise.name, size = 56.dp)
            Column {
                SectionLabel("How to do it right")
                Text(exercise.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(exerciseVisual(exercise.name).cue, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}

@Composable
private fun SavedCard(saved: SavedPr, onDone: () -> Unit) {
    GymprCard(background = AccentLimeMuted) {
        SectionLabel("New personal best")
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ExerciseIconBadge(name = saved.exerciseName, size = 48.dp)
            Column {
                Text(saved.exerciseName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(
                    "${formatNumber(saved.value)} ${unitLabel(saved.unit)}",
                    style = MaterialTheme.typography.headlineMedium,
                    color = AccentLime
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        val previous = saved.previousBest
        Text(
            text = if (previous != null) "Up ${formatNumber(saved.value - previous)} ${unitLabel(saved.unit)} from ${formatNumber(previous)}" else "Your first record on this exercise — nice start.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary
        )
        Spacer(Modifier.height(4.dp))
        Text("+50 league points. Check the Progress tab for new achievements.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Spacer(Modifier.height(16.dp))
        GymprButton("Done", onClick = onDone, modifier = Modifier.fillMaxWidth())
    }
}

/**
 * Optional proof video, recorded with the phone's own camera app. The app hands the camera
 * app a private file to write to through FileProvider.
 * The video is uploaded when the PR is saved.
 */
@Composable
private fun VideoProof(
    file: File?,
    onRecorded: (File) -> Unit,
    onRemove: () -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    var pendingFile by remember { mutableStateOf<File?>(null) }

    val recorder = rememberLauncherForActivityResult(ActivityResultContracts.CaptureVideo()) { recorded ->
        val target = pendingFile
        if (recorded && target != null && target.exists() && target.length() > 0) onRecorded(target) else target?.delete()
        pendingFile = null
    }

    fun startRecording() {
        val dir = File(context.cacheDir, "videos").apply { mkdirs() }
        val target = File(dir, "pr-${System.currentTimeMillis()}.mp4")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", target)
        pendingFile = target
        runCatching { recorder.launch(uri) }.onFailure {
            pendingFile = null
            onError("No camera app found on this device")
        }
    }

    val record = rememberCameraAction(onError, ::startRecording)
    if (file == null) {
        GymprButton("Record proof video (optional)", onClick = record, secondary = true, modifier = Modifier.fillMaxWidth())
    } else {
        GymprCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Proof video attached", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Text("%.1f MB, uploads when you save".format(file.length() / 1_048_576.0), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                Row {
                    TextButton(onClick = record) { Text("Retake", color = AccentLime) }
                    TextButton(onClick = onRemove) { Text("Remove", color = TextSecondary) }
                }
            }
        }
    }
}
