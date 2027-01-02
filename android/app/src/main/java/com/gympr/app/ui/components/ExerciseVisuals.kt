package com.gympr.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.KeyboardDoubleArrowUp
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// ---------------------------------------------------------------------------
// Exercises
// ---------------------------------------------------------------------------

data class ExerciseVisual(val icon: ImageVector, val color: Color, val cue: String)

/** Short label shown next to a value, e.g. "32 reps" or "105 kg". */
fun unitLabel(unit: String): String = when (unit) {
    "WEIGHT_KG" -> "kg"
    "TIME_SECONDS" -> "sec"
    else -> "reps"
}

/**
 * Picks an icon, an accent colour and a short "how to do it right" cue for an
 * exercise by looking at its name. Matching by keyword means new exercises added
 * on the backend still get a sensible default without any app update.
 */
fun exerciseVisual(name: String): ExerciseVisual {
    val n = name.lowercase()
    return when {
        "push" in n -> ExerciseVisual(
            Icons.Filled.AccessibilityNew, Color(0xFF7CC4FF),
            "Hands just wider than your shoulders, body in one straight line. Chest to about a fist from the floor, full lockout at the top."
        )
        "pull" in n -> ExerciseVisual(
            Icons.Filled.KeyboardDoubleArrowUp, Color(0xFFB69CFF),
            "Start from a dead hang. Pull until your chin clears the bar, no kipping, and lower all the way down."
        )
        "dead" in n -> ExerciseVisual(
            Icons.Filled.FitnessCenter, Color(0xFFFF8A5B),
            "Bar over mid-foot, flat back, push the floor away. Lock hips and knees together at the top."
        )
        "bench" in n -> ExerciseVisual(
            Icons.Filled.FitnessCenter, Color(0xFFFFC857),
            "Shoulder blades pinned back, feet planted. Touch the chest, press to full lockout."
        )
        "squat" in n -> ExerciseVisual(
            Icons.Filled.FitnessCenter, Color(0xFFFF8A5B),
            "Knees track over toes, hips below parallel, chest up."
        )
        "cindy" in n -> ExerciseVisual(
            Icons.Filled.LocalFireDepartment, Color(0xFFFF6B6B),
            "20 minutes: 5 pullups, 10 pushups, 15 squats, repeat. Count completed rounds plus extra reps."
        )
        "run" in n || "cardio" in n -> ExerciseVisual(
            Icons.Filled.DirectionsRun, Color(0xFF5BE3A5),
            "Hold a pace you can repeat. Log the distance or time you finished."
        )
        else -> ExerciseVisual(
            Icons.Filled.Bolt, Color(0xFFC9F246),
            "Record your best clean rep with controlled form."
        )
    }
}

/** "Pushups (1 min)" -> "pushups_1_min" — the drawable file name an exercise photo would use. */
private fun slug(name: String): String =
    name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')

/**
 * Square badge for an exercise.
 *
 * To use real photos or illustrations: drop an image named after the exercise
 * into app/src/main/res/drawable/, prefixed with `ex_` — e.g. `ex_deadlift.png`,
 * `ex_pullups.png`, `ex_pushups_1_min.png`. It is picked up automatically (looked
 * up by name at runtime, so a missing file never breaks the build) and the icon
 * is the fallback.
 */
@Composable
fun ExerciseIconBadge(name: String, size: Dp = 40.dp, modifier: Modifier = Modifier) {
    val visual = exerciseVisual(name)
    val context = LocalContext.current
    val imageRes = remember(name) {
        context.resources.getIdentifier("ex_" + slug(name), "drawable", context.packageName)
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(com.gympr.app.ui.theme.SurfaceCard),
        contentAlignment = Alignment.Center
    ) {
        if (imageRes != 0) {
            Image(
                painter = painterResource(imageRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(visual.icon, contentDescription = null, tint = com.gympr.app.ui.theme.TextSecondary, modifier = Modifier.size(size * 0.55f))
        }
    }
}

// ---------------------------------------------------------------------------
// Achievements
// ---------------------------------------------------------------------------

/** Maps the icon key sent by the backend to a Material icon. */
fun achievementIcon(key: String): ImageVector = when (key) {
    "flag" -> Icons.Filled.Flag
    "trophy" -> Icons.Filled.EmojiEvents
    "medal" -> Icons.Filled.MilitaryTech
    "trending" -> Icons.Filled.TrendingUp
    "fire" -> Icons.Filled.LocalFireDepartment
    "pushup" -> Icons.Filled.AccessibilityNew
    "pullup" -> Icons.Filled.KeyboardDoubleArrowUp
    "barbell" -> Icons.Filled.FitnessCenter
    "podium" -> Icons.Filled.Leaderboard
    "crown" -> Icons.Filled.WorkspacePremium
    "versus" -> Icons.Filled.CompareArrows
    else -> Icons.Filled.Star
}

fun achievementColor(category: String): Color = when (category) {
    "PR" -> Color(0xFFC9F246)
    "STREAK" -> Color(0xFFFF8A5B)
    "BADGE" -> Color(0xFF7CC4FF)
    "RANK" -> Color(0xFFFFC857)
    else -> Color(0xFFC9F246)
}

fun categoryTitle(category: String): String = when (category) {
    "PR" -> "PR milestones"
    "STREAK" -> "Streaks"
    "BADGE" -> "Exercise badges"
    "RANK" -> "Gym rank"
    else -> category
}
