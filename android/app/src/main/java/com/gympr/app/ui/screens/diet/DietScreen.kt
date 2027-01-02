package com.gympr.app.ui.screens.diet

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gympr.app.R
import com.gympr.app.data.DietProfile
import com.gympr.app.data.FoodEntry
import com.gympr.app.navigation.Routes
import com.gympr.app.ui.components.*
import com.gympr.app.ui.theme.*

private data class QuickFood(val name: String, val calories: Int, val protein: Double, val carbs: Double, val fat: Double)

// Rough values per serving, only to save typing — edit them before adding if yours differ.
private val QUICK_FOODS = listOf(
    QuickFood("Roti (1)", 100, 3.0, 18.0, 1.5),
    QuickFood("Rice (1 cup)", 200, 4.0, 45.0, 0.5),
    QuickFood("Dal (1 bowl)", 150, 9.0, 22.0, 3.0),
    QuickFood("Paneer (100 g)", 265, 18.0, 3.5, 20.0),
    QuickFood("Egg (1)", 75, 6.5, 0.5, 5.0),
    QuickFood("Chicken breast (100 g)", 165, 31.0, 0.0, 3.6),
    QuickFood("Curd (1 bowl)", 100, 6.0, 8.0, 5.0),
    QuickFood("Oats (40 g)", 150, 5.0, 27.0, 3.0),
    QuickFood("Milk (1 glass)", 150, 8.0, 12.0, 8.0),
    QuickFood("Banana (1)", 105, 1.3, 27.0, 0.4),
    QuickFood("Peanuts (30 g)", 170, 7.0, 5.0, 14.0),
    QuickFood("Whey (1 scoop)", 120, 24.0, 3.0, 1.5)
)

private val MEALS = listOf("BREAKFAST" to "Breakfast", "LUNCH" to "Lunch", "DINNER" to "Dinner", "SNACK" to "Snack")

@Composable
fun DietScreen(viewModel: DietViewModel, onNavigate: (String) -> Unit) {
    val state by viewModel.uiState.collectAsState()
    var selectedFood by remember { mutableStateOf<QuickFood?>(null) }
    var log by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Background,
        bottomBar = { GymprBottomNav(currentRoute = Routes.DIET, onNavigate = onNavigate) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(Background)
                .padding(padding)
                .padding(horizontal = Gutter),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { Masthead("Diet", onNavigate, subtitle = "Fuel your training.") }
            item { Segments(listOf("Targets", "Food log"), if (log) 1 else 0, Ivory) { selectedFood = null; log = it == 1 } }

            if (log) {
                item { AddFoodForm(selectedFood, onAdd = viewModel::addFood) }
                item { MealsCard(foods = state.todaysFoods, onDelete = viewModel::deleteFood) }
            } else {
                if (editingProfile) {
                    item { ProfileForm(initial = state.profile ?: DietProfile(), onSave = {
                        viewModel.saveProfile(it)
                        editingProfile = false
                    }) }
                    item { GymprButton("Cancel", onClick = { editingProfile = false }, secondary = true) }
                } else {
                    item { TodayCard(state = state, onEdit = { editingProfile = true }) }
                }
                item { WaterCard(glasses = state.waterGlasses, onChange = viewModel::changeWater) }
                item {
                    GymprCard(background = Ivory, modifier = Modifier.clickable(role = Role.Button) { log = true }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Food log", Modifier.weight(1f), style = type(19, 500), color = Ink)
                            Text("${state.calories} kcal  ›", color = Ink, style = type(15, 500))
                        }
                        val names = state.todaysFoods.map { it.name }
                        Text(if (names.isEmpty()) "Add your first food today" else names.joinToString(limit = 3),
                            color = Graphite, style = type(14))
                        Spacer(Modifier.height(12.dp))
                        FoodShortcuts { selectedFood = it; log = true }
                    }
                }
            }

            item {
                Text(
                    "Targets are estimates from the Mifflin-St Jeor formula, not medical advice. " +
                        "Quick-add values are rough averages.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

// ---------------------------------------------------------------------------
// Today's totals vs targets
// ---------------------------------------------------------------------------

@Composable
private fun TodayCard(state: DietUiState, onEdit: () -> Unit) {
    val targets = state.targets
    if (targets == null) {
        GymprCard {
            Text("Today", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            Metric("${state.calories} kcal", "Food logged", Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
            Text("Set up your profile to see daily calorie and macro targets.",
                style = type(14), color = TextSecondary)
            Spacer(Modifier.height(10.dp))
            GymprButton("Set daily targets", onClick = onEdit, modifier = Modifier.fillMaxWidth())
        }
        return
    }
    GymprCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.weight(1f).heightIn(min = 124.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(progress = { (state.calories.toFloat() / targets.calories).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f), color = AccentLime,
                    trackColor = BorderSubtle, strokeWidth = 6.dp)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${state.calories}", style = type(22, 500))
                    Text("/ ${targets.calories} kcal", color = TextSecondary, style = type(12))
                }
            }
            Column(Modifier.weight(1.4f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                MacroRow("Protein", state.proteinG, targets.proteinG, AccentLime)
                MacroRow("Carbs", state.carbsG, targets.carbsG, AccentLime)
                MacroRow("Fat", state.fatG, targets.fatG, AccentLime)
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            val left = targets.calories - state.calories
            Text(if (left >= 0) "$left kcal left" else "${-left} kcal over",
                Modifier.weight(1f), style = type(14), color = TextSecondary)
            GymprButton("Edit profile", onClick = onEdit, secondary = true)
        }
    }
}

@Composable
private fun MacroRow(label: String, eaten: Double, target: Int, color: Color) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
            Text("${eaten.toInt()} / $target g", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Spacer(Modifier.height(4.dp))
        Bar(progress = if (target > 0) (eaten / target).toFloat() else 0f, color = color)
    }
}

@Composable
private fun Bar(progress: Float, color: Color) {
    LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
        color = color,
        trackColor = BorderSubtle
    )
}

// ---------------------------------------------------------------------------
// Profile -> targets
// ---------------------------------------------------------------------------

@Composable
private fun ProfileForm(initial: DietProfile, onSave: (DietProfile) -> Unit) {
    var sex by remember { mutableStateOf(initial.sex) }
    var age by remember { mutableStateOf(initial.age.toString()) }
    var height by remember { mutableStateOf(initial.heightCm.toString()) }
    var weight by remember { mutableStateOf(initial.weightKg.toString().removeSuffix(".0")) }
    var activity by remember { mutableStateOf(initial.activity) }
    var goal by remember { mutableStateOf(initial.goal) }
    var error by remember { mutableStateOf<String?>(null) }

    GymprCard {
        SectionLabel("Your details")
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Male", sex == "M", { sex = "M" })
            Pill("Female", sex == "F", { sex = "F" })
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GymprTextField(age, { age = it }, "Age", Modifier.weight(1f), KeyboardType.Number)
            GymprTextField(height, { height = it }, "Height", Modifier.weight(1f), KeyboardType.Number, suffix = "cm")
            GymprTextField(weight, { weight = it }, "Weight", Modifier.weight(1f), KeyboardType.Decimal, suffix = "kg")
        }
        Spacer(Modifier.height(10.dp))
        SectionLabel("How active are you?")
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Mostly sitting", activity == "SEDENTARY", { activity = "SEDENTARY" })
            Pill("Light", activity == "LIGHT", { activity = "LIGHT" })
            Pill("Moderate", activity == "MODERATE", { activity = "MODERATE" })
            Pill("Very active", activity == "VERY", { activity = "VERY" })
        }
        Spacer(Modifier.height(10.dp))
        SectionLabel("Goal")
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Lose fat", goal == "LOSE", { goal = "LOSE" })
            Pill("Maintain", goal == "MAINTAIN", { goal = "MAINTAIN" })
            Pill("Build muscle", goal == "GAIN", { goal = "GAIN" })
        }
        error?.let {
            Text(it, color = AccentLime, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
        }
        Spacer(Modifier.height(12.dp))
        GymprButton(
            "Calculate my targets",
            onClick = {
                val a = age.toIntOrNull()
                val h = height.toIntOrNull()
                val w = weight.toDoubleOrNull()
                if (a == null || a !in 14..90 || h == null || h !in 120..230 || w == null || w < 30 || w > 250) {
                    error = "Check your details (age 14-90, height 120-230 cm, weight 30-250 kg)"
                } else {
                    error = null
                    onSave(DietProfile(sex, a, h, w, activity, goal))
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

// ---------------------------------------------------------------------------
// Water
// ---------------------------------------------------------------------------

@Composable
private fun WaterCard(glasses: Int, onChange: (Int) -> Unit) {
    GymprCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.WaterDrop, null, tint = TextPrimary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                SectionLabel("Water")
                Text("$glasses / $WATER_GOAL_GLASSES glasses", style = type(14), color = TextSecondary)
            }
            IconButton(onClick = { onChange(-1) }, enabled = glasses > 0,
                modifier = Modifier.background(BorderSubtle, CircleShape)) {
                Icon(Icons.Outlined.Remove, "Remove a glass")
            }
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = { onChange(1) }, modifier = Modifier.background(BorderSubtle, CircleShape)) {
                Icon(Icons.Outlined.Add, "Add a glass")
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(WATER_GOAL_GLASSES) { index ->
                Box(Modifier.weight(1f).height(6.dp).background(
                    if (index < glasses) AccentLime else BorderSubtle, CircleShape))
            }
        }
        Text("Set a repeating water reminder in Train.", style = type(13), color = TextSecondary,
            modifier = Modifier.padding(top = 12.dp))
    }
}

// ---------------------------------------------------------------------------
// Food log
// ---------------------------------------------------------------------------

@Composable
private fun AddFoodForm(initial: QuickFood?, onAdd: (String, String, Int, Double, Double, Double) -> Unit) {
    var meal by remember { mutableStateOf("LUNCH") }
    var name by remember { mutableStateOf("") }
    var calories by remember { mutableStateOf("") }
    var protein by remember { mutableStateOf("") }
    var carbs by remember { mutableStateOf("") }
    var fat by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    androidx.compose.runtime.LaunchedEffect(initial) {
        initial?.let {
            name = it.name
            calories = it.calories.toString()
            protein = it.protein.toString()
            carbs = it.carbs.toString()
            fat = it.fat.toString()
        }
    }
    Column {
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MEALS.forEach { (key, label) -> Pill(label, meal == key, { meal = key }) }
        }
        Spacer(Modifier.height(10.dp))
        Text("Quick add (tap to fill, then edit if needed)", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QUICK_FOODS.forEach { food ->
                Pill(food.name, selected = false, onClick = {
                    name = food.name
                    calories = food.calories.toString()
                    protein = food.protein.toString()
                    carbs = food.carbs.toString()
                    fat = food.fat.toString()
                })
            }
        }
        Spacer(Modifier.height(10.dp))
        GymprTextField(name, { name = it }, "What did you eat?", Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GymprTextField(calories, { calories = it }, "kcal", Modifier.weight(1f), KeyboardType.Number)
            GymprTextField(protein, { protein = it }, "Protein", Modifier.weight(1f), KeyboardType.Decimal, suffix = "g")
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GymprTextField(carbs, { carbs = it }, "Carbs", Modifier.weight(1f), KeyboardType.Decimal, suffix = "g")
            GymprTextField(fat, { fat = it }, "Fat", Modifier.weight(1f), KeyboardType.Decimal, suffix = "g")
        }
        error?.let {
            Text(it, color = AccentLime, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(10.dp))
        GymprButton(
            "Add to today",
            onClick = {
                val kcal = calories.toIntOrNull()
                if (name.isBlank() || kcal == null || kcal < 0) {
                    error = "Enter what you ate and its calories"
                } else {
                    error = null
                    onAdd(
                        meal, name.trim(), kcal,
                        protein.toDoubleOrNull() ?: 0.0,
                        carbs.toDoubleOrNull() ?: 0.0,
                        fat.toDoubleOrNull() ?: 0.0
                    )
                    name = ""; calories = ""; protein = ""; carbs = ""; fat = ""
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun MealsCard(foods: List<FoodEntry>, onDelete: (String) -> Unit) {
    GymprCard {
        SectionLabel("Eaten today")
        Spacer(Modifier.height(8.dp))
        if (foods.isEmpty()) {
            EmptyNote("Nothing logged yet.")
            return@GymprCard
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MEALS.forEach { (key, label) ->
                val items = foods.filter { it.meal == key }
                if (items.isNotEmpty()) {
                    Column {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = AccentLime)
                        items.forEach { food ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(food.name, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                    Text(
                                        "${food.calories} kcal · P ${food.proteinG.toInt()} C ${food.carbsG.toInt()} F ${food.fatG.toInt()}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                                IconButton(onClick = { onDelete(food.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = TextSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FoodShortcuts(choose: (QuickFood) -> Unit) {
    Row(Modifier.fillMaxWidth()) {
        for ((label, image) in listOf("Banana" to R.drawable.banana, "Egg" to R.drawable.egg,
            "Oats" to R.drawable.oats, "Whey" to R.drawable.whey)) {
            val food = QUICK_FOODS.first { it.name.startsWith(label) }
            Column(Modifier.weight(1f).clickable(role = Role.Button, onClickLabel = "Fill food form") {
                choose(food)
            }.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painterResource(image), null, Modifier.size(44.dp, 37.dp))
                Text(label, color = Ink, style = type(13, 500))
                Text("${food.calories} kcal", color = Graphite, style = type(12))
            }
        }
    }
}
